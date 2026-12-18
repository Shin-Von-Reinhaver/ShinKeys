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
    private val prefs: Prefs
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

    private val srcBtn: TextView
    private val tgtBtn: TextView
    private val sourceView: TextView
    private val resultView: TextView
    private val goBtn: TextView
    private val replaceBtn: TextView

    private fun indexOf(code: String, fallback: Int) = langs.indexOfFirst { it.code == code }.let { if (it < 0) fallback else it }

    init {
        orientation = VERTICAL
        val t = host.theme
        val pad = context.dpi(4f)
        setPadding(pad, 0, pad, pad)

        addView(PanelUi.header(context, t, "Terjemahan", { host.close() }), PanelUi.headerLp(context))

        // pilihan bahasa: [sumber] <-> [tujuan]
        val langBar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        srcBtn = chip("Bahasa sumber") { src = (src + 1) % langs.size; onLangChanged() }
        tgtBtn = chip("Bahasa tujuan") { tgt = (tgt + 1) % langs.size; onLangChanged() }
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
        val scroll = ScrollView(context).apply { addView(resultView) }
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bar = LinearLayout(context)
        goBtn = PanelUi.button(context, t, "Terjemahkan", primary = true) { translate() }
        replaceBtn = PanelUi.button(context, t, "Pakai hasil") { commit() }
        val m = context.dpi(3f)
        bar.addView(goBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f).apply { setMargins(m, m, m, m) })
        bar.addView(replaceBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(m, m, m, m) })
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

    /** Muat teks sumber dari editor dan kosongkan hasil lama. Mengembalikan teks yang dimuat. */
    private fun loadSource(): String {
        val (text, all) = host.translationSource()
        sourceView.text = if (text.isBlank()) "Tidak ada teks. Ketik atau pilih teks dulu, lalu buka panel ini." else text
        replaceAll = all
        cancelPending()
        result = null
        translatedSource = null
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
