package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Panel terjemahan. Memakai ML Kit Translate yang berjalan di perangkat: teks pengguna TIDAK dikirim
 * ke server. Internet hanya dipakai sekali untuk mengunduh model bahasa (sekitar 30 MB per bahasa).
 * Sumber teks: teks yang dipilih; jika tidak ada yang dipilih, seluruh isi kolom teks.
 */
class TranslatePanelView(
    context: Context,
    private val host: Host,
    private val prefs: Prefs,
    /** Mode strip: tanpa header, dipasang di atas keyboard yang tetap terlihat; teks sumber mengikuti editor saat mengetik. */
    private val compact: Boolean = false
) : LinearLayout(context) {

    interface Host {
        val theme: KbTheme
        /** Pair(teks, true bila teks = seluruh isi kolom karena tidak ada yang dipilih). */
        fun translationSource(): Pair<String, Boolean>
        /** Ganti teks yang dipilih (atau seluruh isi kolom bila [replaceAll]) dengan [text]. */
        fun commitTranslation(text: String, replaceAll: Boolean)
        fun close()
    }

    private class Lang(val code: String, val name: String)

    private val langs = listOf(
        Lang(TranslateLanguage.INDONESIAN, "Indonesia"),
        Lang(TranslateLanguage.ENGLISH, "English"),
        Lang(TranslateLanguage.MALAY, "Melayu"),
        Lang(TranslateLanguage.ARABIC, "Arab"),
        Lang(TranslateLanguage.CHINESE, "Mandarin"),
        Lang(TranslateLanguage.JAPANESE, "Jepang"),
        Lang(TranslateLanguage.KOREAN, "Korea"),
        Lang(TranslateLanguage.SPANISH, "Spanyol"),
        Lang(TranslateLanguage.FRENCH, "Prancis"),
        Lang(TranslateLanguage.GERMAN, "Jerman"),
        Lang(TranslateLanguage.RUSSIAN, "Rusia"),
        Lang(TranslateLanguage.PORTUGUESE, "Portugis"),
        Lang(TranslateLanguage.HINDI, "Hindi"),
        Lang(TranslateLanguage.DUTCH, "Belanda"),
        Lang(TranslateLanguage.TURKISH, "Turki"),
        Lang(TranslateLanguage.THAI, "Thai"),
        Lang(TranslateLanguage.VIETNAMESE, "Vietnam")
    )

    private var src = indexOf(prefs.trSource, 0)
    private var tgt = indexOf(prefs.trTarget, 1)
    private var translator: Translator? = null
    private var translatorKey = ""
    private var result: String? = null
    private var replaceAll = false
    private var running = false
    /** Nomor permintaan terjemahan terbaru; balasan dari permintaan lama (bahasa/teks sudah berganti) diabaikan. */
    private var requestId = 0
    /** Teks sumber yang menghasilkan [result]; dipakai untuk menolak penggantian bila teks di editor sudah berubah. */
    private var translatedSource: String? = null
    /** Teks editor yang sedang ditampilkan sebagai sumber. */
    private var loadedSource: String? = null

    private val srcBtn: TextView
    private val tgtBtn: TextView
    private val sourceView: TextView
    private val resultView: TextView
    private val goBtn: TextView
    private val replaceBtn: TextView
    private val copyBtn: TextView
    private val picker: ScrollView
    private val pickerList: LinearLayout
    private val resultScroll: ScrollView
    private val actionBar: LinearLayout

    private fun indexOf(code: String, fallback: Int) = langs.indexOfFirst { it.code == code }.let { if (it < 0) fallback else it }

    init {
        orientation = VERTICAL
        val t = host.theme
        val pad = context.dpi(4f)
        setPadding(pad, 0, pad, pad)

        if (!compact) addView(PanelUi.header(context, t, "Terjemahan", { host.close() }), PanelUi.headerLp(context))

        // pilihan bahasa: [sumber] <-> [tujuan]
        val langBar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        srcBtn = chip("Pilih bahasa sumber") { showPicker(forSource = true) }
        tgtBtn = chip("Pilih bahasa tujuan") { showPicker(forSource = false) }
        val swap = IconView(context).apply {
            icon = Icon.SWAP
            tint = t.text
            pressedColor = withAlpha(t.text, 30)
            iconDp = 20f
            contentDescription = "Tukar bahasa sumber dan tujuan"
            setOnClickListener { val x = src; src = tgt; tgt = x; onLangChanged() }
        }
        langBar.addView(srcBtn, LayoutParams(0, context.dpi(36f), 1f).apply { setMargins(context.dpi(4f), 0, 0, 0) })
        langBar.addView(swap, LayoutParams(context.dpi(44f), context.dpi(36f)))
        langBar.addView(tgtBtn, LayoutParams(0, context.dpi(36f), 1f).apply { setMargins(0, 0, context.dpi(4f), 0) })
        if (compact) {
            langBar.addView(IconView(context).apply {
                icon = Icon.CLOSE
                tint = t.text
                pressedColor = withAlpha(t.text, 30)
                iconDp = 18f
                contentDescription = "Tutup terjemahan"
                setOnClickListener { host.close() }
            }, LayoutParams(context.dpi(40f), context.dpi(36f)))
        }
        addView(langBar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(40f)))

        sourceView = TextView(context).apply {
            setCappedSp(13f); setTextColor(t.hint)
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(context.dpi(10f), context.dpi(2f), context.dpi(10f), 0)
        }
        addView(sourceView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        resultView = TextView(context).apply {
            setCappedSp(16f); setTextColor(t.text)
            setPadding(context.dpi(10f), context.dpi(6f), context.dpi(10f), context.dpi(6f))
        }
        resultScroll = ScrollView(context).apply { addView(resultView) }
        addView(resultScroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // daftar bahasa (menggantikan isi panel saat memilih bahasa)
        pickerList = LinearLayout(context).apply { orientation = VERTICAL }
        picker = ScrollView(context).apply { addView(pickerList); visibility = GONE }
        addView(picker, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        actionBar = LinearLayout(context)
        val bar = actionBar
        goBtn = PanelUi.button(context, t, "Terjemahkan", primary = true) { translate() }
        replaceBtn = PanelUi.button(context, t, "Pakai hasil") { commit() }
        copyBtn = PanelUi.button(context, t, "Salin") { copyResult() }
        val m = context.dpi(3f)
        bar.addView(goBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f).apply { setMargins(m, m, m, m) })
        bar.addView(replaceBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(m, m, m, m) })
        bar.addView(copyBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f).apply { setMargins(m, m, m, m) })
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(44f)))

        loadSource()
        refresh()
    }

    private fun chip(desc: String, onClick: () -> Unit) = TextView(context).apply {
        setCappedSp(14f)
        gravity = Gravity.CENTER
        maxLines = 1
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(host.theme.text)
        background = PanelUi.keyBg(context, host.theme.keySpecial, Themes.mix(host.theme.keySpecial, host.theme.accent, 0.5f))
        contentDescription = desc
        isClickable = true
        setOnClickListener { onClick() }
    }

    /**
     * Dipanggil layanan saat isi atau kursor editor berubah (mode strip): teks sumber dimuat ulang dan hasil lama dibuang,
     * supaya hasil yang tampil selalu sesuai teks yang sedang ada di editor.
     */
    fun onEditorChanged() {
        if (picker.visibility == VISIBLE) return
        if (host.translationSource().first == loadedSource) return   // tidak ada perubahan teks (mis. hanya kursor): jangan batalkan terjemahan yang berjalan
        loadSource()
        refresh()
    }

    /** Muat teks sumber dari editor dan kosongkan hasil lama. Mengembalikan teks yang dimuat. */
    private fun loadSource(): String {
        val (text, all) = host.translationSource()
        sourceView.text = if (text.isBlank()) "Tidak ada teks. Ketik atau pilih teks dulu, lalu buka panel ini." else text
        replaceAll = all
        cancelPending()
        result = null
        translatedSource = null
        loadedSource = text
        resultView.text = ""
        return text
    }

    /** Batalkan terjemahan yang sedang berjalan: balasannya nanti diabaikan dan tombol Terjemah bisa dipakai lagi. */
    private fun cancelPending() {
        requestId++
        running = false
    }

    private fun onLangChanged() {
        prefs.trSource = langs[src].code
        prefs.trTarget = langs[tgt].code
        cancelPending()
        result = null
        translatedSource = null
        resultView.text = ""
        refresh()
    }

    private fun refresh() {
        srcBtn.text = langs[src].name
        tgtBtn.text = langs[tgt].name
        replaceBtn.alpha = if (result != null) 1f else 0.4f
        replaceBtn.isClickable = result != null
        copyBtn.alpha = if (result != null) 1f else 0.4f
        copyBtn.isClickable = result != null
        goBtn.alpha = if (running) 0.5f else 1f
    }

    private fun translate() {
        val text = loadSource()
        if (text.isBlank()) return
        if (src == tgt) {
            resultView.text = "Bahasa sumber dan tujuan sama."
            return
        }
        val key = langs[src].code + ">" + langs[tgt].code
        if (translator == null || translatorKey != key) {
            translator?.close()
            translator = Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(langs[src].code)
                    .setTargetLanguage(langs[tgt].code)
                    .build()
            )
            translatorKey = key
        }
        val tr = translator ?: return
        val id = ++requestId
        running = true
        resultView.text = "Menyiapkan model bahasa… (pertama kali perlu internet untuk mengunduh model, teks Anda tidak dikirim)"
        refresh()
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                if (id != requestId) return@addOnSuccessListener
                resultView.text = "Menerjemahkan…"
                tr.translate(text)
                    .addOnSuccessListener { out ->
                        if (id != requestId) return@addOnSuccessListener
                        running = false
                        result = out
                        translatedSource = text
                        resultView.text = out
                        refresh()
                    }
                    .addOnFailureListener { if (id == requestId) fail("Terjemahan gagal. Coba lagi.") }
            }
            .addOnFailureListener {
                if (id == requestId) fail("Model bahasa belum bisa diunduh. Periksa koneksi internet lalu coba lagi.")
            }
    }

    /** Tampilkan daftar bahasa (urut abjad); memilih bahasa yang sama dengan sisi lawan menukar keduanya, bukan menduplikasi. */
    private fun showPicker(forSource: Boolean) {
        val t = host.theme
        pickerList.removeAllViews()
        pickerList.addView(TextView(context).apply {
            text = if (forSource) "Bahasa sumber (ketuk untuk memilih)" else "Bahasa tujuan (ketuk untuk memilih)"
            setCappedSp(12f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(t.hint)
            setPadding(context.dpi(12f), context.dpi(6f), context.dpi(12f), context.dpi(4f))
        })
        val current = if (forSource) src else tgt
        for (i in langs.indices.sortedBy { langs[it].name }) {
            pickerList.addView(TextView(context).apply {
                text = langs[i].name + if (i == current) "  \u2713" else ""
                setCappedSp(15f)
                typeface = if (i == current) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
                setTextColor(if (i == current) t.accent else t.text)
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = context.dpi(42f)
                setPadding(context.dpi(14f), 0, context.dpi(14f), 0)
                background = PanelUi.keyBg(context, t.key, Themes.mix(t.key, t.accent, 0.4f))
                isClickable = true
                isFocusable = true
                contentDescription = langs[i].name + if (i == current) ", dipilih" else ""
                setOnClickListener {
                    val other = if (forSource) tgt else src
                    if (i == other) { if (forSource) tgt = current else src = current }
                    if (forSource) src = i else tgt = i
                    hidePicker()
                    onLangChanged()
                }
            }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(context.dpi(6f), context.dpi(2f), context.dpi(6f), context.dpi(2f))
            })
        }
        pickerList.addView(PanelUi.button(context, t, "Batal") { hidePicker() }, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(40f)).apply { setMargins(context.dpi(6f), context.dpi(6f), context.dpi(6f), context.dpi(6f)) })
        sourceView.visibility = GONE
        resultScroll.visibility = GONE
        actionBar.visibility = GONE
        picker.visibility = VISIBLE
        picker.scrollTo(0, 0)
    }

    private fun hidePicker() {
        picker.visibility = GONE
        sourceView.visibility = VISIBLE
        resultScroll.visibility = VISIBLE
        actionBar.visibility = VISIBLE
    }

    private fun copyResult() {
        val out = result ?: return
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager ?: return
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Terjemahan", out))
        android.widget.Toast.makeText(context, "Hasil terjemahan disalin", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun fail(msg: String) {
        running = false
        result = null
        resultView.text = msg
        refresh()
    }

    private fun commit() {
        val out = result ?: return
        // teks di editor berubah sejak diterjemahkan: jangan menimpa teks yang berbeda
        if (host.translationSource().first != translatedSource) {
            cancelPending()
            result = null
            translatedSource = null
            resultView.text = "Teks di editor sudah berubah. Tekan Terjemah lagi."
            refresh()
            return
        }
        host.commitTranslation(out, replaceAll)
        host.close()
    }

    override fun onDetachedFromWindow() {
        cancelPending()
        translator?.close()
        translator = null
        super.onDetachedFromWindow()
    }
}
