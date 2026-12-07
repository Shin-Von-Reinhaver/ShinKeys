package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.LanguageData
import com.shinvonreinhaver.keyboard.swipe.SwipeKey
import java.io.File
import java.util.Random
import kotlin.math.hypot
import kotlin.math.max

/** Memuat kamus asli dari aset (tanpa internet/Android) dan membuat gesture sintetis untuk tes swipe. */
object TestData {
    private fun assetFile(name: String): File =
        listOf("src/main/assets/$name", "app/src/main/assets/$name").map(::File).first { it.exists() }

    private val cache = HashMap<String, LanguageData>()

    fun lang(lang: String): LanguageData = cache.getOrPut(lang) {
        LanguageData.fromLines(
            lang,
            assetFile("lexicon_$lang.txt").readLines().asSequence(),
            assetFile("bigram_$lang.txt").readLines().asSequence()
        )
    }

    fun assetLines(name: String): List<String> = assetFile(name).readLines()

    // ---------- geometri keyboard (piksel) ----------

    private val rows = listOf("qwertyuiop" to 0.0f, "asdfghjkl" to 0.5f, "zxcvbnm" to 1.5f)

    /** QWERTY biasa: tombol [w] x [h] piksel. */
    fun qwerty(w: Float = 36f, h: Float = 50f): List<SwipeKey> {
        val out = ArrayList<SwipeKey>()
        for ((ri, r) in rows.withIndex()) for ((i, c) in r.first.withIndex())
            out += SwipeKey(c, (r.second + i + 0.5f) * w, (ri + 0.5f) * h, w, h)
        return out
    }

    /**
     * Split seperti di aplikasi: dua belah selebar (lebar - celah)/2, masing-masing 5 satuan, tanpa indent;
     * g dan v muncul di kedua belah (mirror). Baris 3: shift 1,5 satuan di kiri dan hapus 1,5 satuan di kanan.
     */
    fun split(totalWidth: Float = 360f, gapPercent: Int = 12, h: Float = 50f): List<SwipeKey> {
        val gap = totalWidth * gapPercent / 100f
        val half = (totalWidth - gap) / 2f
        val out = ArrayList<SwipeKey>()
        fun group(chars: String, weights: List<Float>, startX: Float, row: Int) {
            val unit = half / weights.sum()
            var x = startX
            for ((i, c) in chars.withIndex()) {
                val kw = weights[i] * unit
                if (c != '_') out += SwipeKey(c, x + kw / 2, (row + 0.5f) * h, kw, h)
                x += kw
            }
        }
        val one = List(5) { 1f }
        group("qwert", one, 0f, 0);              group("yuiop", one, half + gap, 0)
        group("asdfg", one, 0f, 1);              group("ghjkl", one, half + gap, 1)
        group("_zxcv", listOf(1.5f, 1f, 1f, 1f, 1f), 0f, 2)
        group("vbnm_", listOf(1f, 1f, 1f, 1f, 1.5f), half + gap, 2)
        return out
    }

    /**
     * Gesture sintetis: garis lurus antar tombol dengan noise Gauss pada tiap titik sudut ([jitter] dalam satuan tombol),
     * sedikit memotong sudut ([cut]) dan noise sentuh kecil. Ini model sederhana, bukan data jari nyata.
     */
    fun gesture(word: String, keys: List<SwipeKey>, rnd: Random, jitter: Float, cut: Float): FloatArray {
        val vs = ArrayList<FloatArray>()
        var last = ' '
        var px = 0f; var py = 0f
        for (ch in word) {
            if (ch == last) continue
            last = ch
            val cands = keys.filter { it.ch == ch }
            val k = if (vs.isEmpty()) cands.first() else cands.minByOrNull { hypot(it.cx - px, it.cy - py) }!!
            px = k.cx; py = k.cy
            vs += floatArrayOf(
                k.cx + (rnd.nextGaussian() * jitter * k.w).toFloat(),
                k.cy + (rnd.nextGaussian() * jitter * k.h).toFloat()
            )
        }
        for (i in 1 until vs.size - 1) {
            val a = vs[i - 1]; val b = vs[i + 1]
            vs[i][0] = vs[i][0] * (1 - cut) + (a[0] + b[0]) / 2 * cut
            vs[i][1] = vs[i][1] * (1 - cut) + (a[1] + b[1]) / 2 * cut
        }
        val pts = ArrayList<Float>()
        for (i in 0 until vs.size - 1) {
            val a = vs[i]; val b = vs[i + 1]
            val len = hypot(b[0] - a[0], b[1] - a[1])
            val steps = max(2, (len / 8f).toInt())
            for (s in 0 until steps) {
                val t = s / steps.toFloat()
                pts += a[0] + (b[0] - a[0]) * t + (rnd.nextGaussian() * 1.5).toFloat()
                pts += a[1] + (b[1] - a[1]) * t + (rnd.nextGaussian() * 1.5).toFloat()
            }
        }
        pts += vs.last()[0]; pts += vs.last()[1]
        return pts.toFloatArray()
    }
}
