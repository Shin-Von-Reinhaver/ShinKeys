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
        setPadding(pad, pad, pad, pad)

        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(context).apply {
            text = "\u2190"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(18f).toFloat())
            setOnClickListener { host.close() }
        }, LayoutParams(context.dpi(36f), context.dpi(36f)))

        srcBtn = chip { src = (src + 1) % langs.size; onLangChanged() }
        tgtBtn = chip { tgt = (tgt + 1) % langs.size; onLangChanged() }
        val swap = TextView(context).apply {
            text = "\u21C4"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(t.text)
            setOnClickListener { val x = src; src = tgt; tgt = x; onLangChanged() }
        }
        header.addView(srcBtn, LayoutParams(0, context.dpi(34f), 1f).apply { setMargins(context.dpi(6f), 0, 0, 0) })
        header.addView(swap, LayoutParams(context.dpi(36f), context.dpi(34f)))
        header.addView(tgtBtn, LayoutParams(0, context.dpi(34f), 1f))
        addView(header, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(40f)))

        sourceView = TextView(context).apply {
            textSize = 13f; setTextColor(t.text); alpha = 0.7f
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(context.dpi(8f), 0, context.dpi(8f), 0)
        }
        addView(sourceView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        resultView = TextView(context).apply {
            textSize = 16f; setTextColor(t.text)
            setPadding(context.dpi(8f), context.dpi(4f), context.dpi(8f), context.dpi(4f))
        }
        val scroll = ScrollView(context).apply { addView(resultView) }
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bar = LinearLayout(context)
        goBtn = action("Terjemahkan") { translate() }
        replaceBtn = action("Pakai hasil") { commit() }
        bar.addView(goBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f))
        bar.addView(replaceBtn, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(38f)))

        loadSource()
        refresh()
    }

    private fun chip(onClick: () -> Unit) = TextView(context).apply {
        textSize = 14f; gravity = Gravity.CENTER; setTextColor(host.theme.text)
        background = roundedBg(host.theme.key, context.dpi(10f).toFloat())
        setOnClickListener { onClick() }
    }

    private fun action(label: String, onClick: () -> Unit) = TextView(context).apply {
        text = label; textSize = 14f; gravity = Gravity.CENTER; setTextColor(host.theme.text)
        background = roundedBg(host.theme.key, context.dpi(10f).toFloat())
        val m = context.dpi(3f)
        layoutParams = LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(m, m, m, m) }
        setOnClickListener { onClick() }
    }

    private fun loadSource() {
        val (text, all) = host.translationSource()
        sourceView.text = if (text.isBlank()) "Tidak ada teks. Ketik atau pilih teks dulu, lalu buka panel ini." else text
        replaceAll = all
        result = null
        resultView.text = ""
    }

    private fun onLangChanged() {
        prefs.trSource = langs[src].code
        prefs.trTarget = langs[tgt].code
        result = null
        resultView.text = ""
        refresh()
    }

    private fun refresh() {
        srcBtn.text = langs[src].name
        tgtBtn.text = langs[tgt].name
        replaceBtn.alpha = if (result != null) 1f else 0.45f
        goBtn.alpha = if (running) 0.45f else 1f
    }

    private fun translate() {
        if (running) return
        loadSource()
        val text = host.translationSource().first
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
        running = true
        resultView.text = "Menyiapkan model bahasa… (pertama kali perlu internet untuk mengunduh model, teks Anda tidak dikirim)"
        refresh()
        tr.downloadModelIfNeeded(DownloadConditions.Builder().build())
            .addOnSuccessListener {
                resultView.text = "Menerjemahkan…"
                tr.translate(text)
                    .addOnSuccessListener { out ->
                        running = false
                        result = out
                        resultView.text = out
                        refresh()
                    }
                    .addOnFailureListener { fail("Terjemahan gagal. Coba lagi.") }
            }
            .addOnFailureListener {
                fail("Model bahasa belum bisa diunduh. Periksa koneksi internet lalu coba lagi.")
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
        host.commitTranslation(out, replaceAll)
        host.close()
    }

    override fun onDetachedFromWindow() {
        translator?.close()
        translator = null
        super.onDetachedFromWindow()
    }
}
