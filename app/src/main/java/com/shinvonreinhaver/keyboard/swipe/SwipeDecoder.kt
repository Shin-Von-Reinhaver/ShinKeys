package com.shinvonreinhaver.keyboard.swipe

import com.shinvonreinhaver.keyboard.lexicon.BigramModel
import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Mengubah lintasan jari menjadi kata. Cara kerja:
 * 1. Lintasan dan pusat tombol dinormalkan ke "satuan tombol" memakai ukuran tombol aktual (bukan koordinat tetap),
 *    sehingga bekerja pada layout split, landscape, dan ukuran tombol berbeda.
 * 2. Hanya kata yang huruf awal/akhirnya dekat dengan titik awal/akhir lintasan yang dicoba (toleran terhadap
 *    ujung yang kurang akurat). Huruf berulang dilebur (satu kali lewat); jika sebuah huruf punya dua tombol
 *    (g dan v pada split), dipilih yang terdekat dengan huruf sebelumnya.
 * 3. Tiap kandidat dinilai: jarak rata-rata lintasan ideal (garis lurus antar pusat tombol) terhadap lintasan
 *    pengguna setelah keduanya di-resample sama panjang, ditambah penalti bila huruf yang seharusnya dilewati
 *    tidak tersentuh.
 * 4. Peringkat akhir = -bentuk + frekuensi kata + bonus bigram (kata sebelumnya) + bonus kata yang dipelajari.
 * Lintasan hanya dipakai di memori selama decoding dan tidak disimpan.
 */
class SwipeDecoder(private val lexicon: Lexicon, private val bigrams: BigramModel? = null) {

    class Candidate(val word: String, val score: Double, val cost: Double)

    fun decode(
        path: FloatArray,
        keys: List<SwipeKey>,
        prev: String? = null,
        learned: Map<String, Int> = emptyMap(),
        max: Int = 3
    ): List<Candidate> {
        if (path.size < 4) return emptyList()
        val letters = keys.filter { it.ch in 'a'..'z' }
        if (letters.isEmpty()) return emptyList()

        val kw = median(letters.map { it.w })
        val kh = median(letters.map { it.h })
        if (kw <= 0f || kh <= 0f) return emptyList()

        // ke satuan tombol
        val n = path.size / 2
        val p = FloatArray(path.size)
        for (i in 0 until n) { p[2 * i] = path[2 * i] / kw; p[2 * i + 1] = path[2 * i + 1] / kh }
        val byChar = HashMap<Char, MutableList<FloatArray>>()
        for (k in letters) byChar.getOrPut(k.ch) { ArrayList() } += floatArrayOf(k.cx / kw, k.cy / kh)

        val userLen = length(p, n)
        if (userLen < MIN_PATH_UNITS) return emptyList()
        val dense = resample(p, n, DENSE)
        val sx = p[0]; val sy = p[1]; val ex = p[2 * n - 2]; val ey = p[2 * n - 1]

        val startChars = nearChars(byChar, sx, sy)
        val endChars = nearChars(byChar, ex, ey)

        val vx = FloatArray(MAX_WORD); val vy = FloatArray(MAX_WORD)
        val ideal = FloatArray(DENSE * 2)
        val prevRow = FloatArray(DENSE)
        val curRow = FloatArray(DENSE)
        val top = ArrayList<Candidate>(max + 1)

        for (first in startChars) {
            for (idx in lexicon.indicesByFirstLetter(first)) {
                val w = lexicon.word(idx)
                if (w.length < 2 || w.length > MAX_WORD) continue
                if (w[w.length - 1] !in endChars) continue
                val z = lexicon.zipfAt(idx)

                // titik sudut lintasan ideal
                var cnt = 0
                var last = ' '
                var cx = sx; var cy = sy
                var ok = true
                for (ch in w) {
                    if (ch == last) continue
                    val inst = byChar[ch]?.let { nearest(it, cx, cy) }
                    if (inst == null) { ok = false; break }
                    vx[cnt] = inst[0]; vy[cnt] = inst[1]; cnt++
                    cx = inst[0]; cy = inst[1]; last = ch
                }
                if (!ok || cnt < 2) continue

                var idealLen = 0f
                for (i in 1 until cnt) idealLen += hypot(vx[i] - vx[i - 1], vy[i] - vy[i - 1])
                val ratio = (userLen + 1f) / (idealLen + 1f)
                if (ratio < MIN_RATIO || ratio > MAX_RATIO) continue

                // 1) huruf yang harus dilewati + urutannya (murah, menyaring sebagian besar kandidat)
                var penalty = 0f
                var rejected = false
                var lastIdx = -1
                for (v in 0 until cnt) {
                    var best = Float.MAX_VALUE
                    var bi = 0
                    for (j in 0 until DENSE) {
                        val dx = dense[2 * j] - vx[v]; val dy = dense[2 * j + 1] - vy[v]
                        val d = dx * dx + dy * dy
                        if (d < best) { best = d; bi = j }
                    }
                    val d = sqrt(best)
                    if (d > REJECT_MISS) { rejected = true; break }
                    if (d > FREE_MISS) penalty += (d - FREE_MISS) * MISS_WEIGHT
                    if (bi < lastIdx - ORDER_SLACK) penalty += ORDER_PENALTY   // huruf dilewati tidak berurutan
                    if (bi > lastIdx) lastIdx = bi
                }
                if (rejected) continue

                // 2) DTW berpita antara lintasan pengguna dan lintasan ideal: toleran terhadap kecepatan jari
                //    yang tidak rata, tetapi tetap menuntut urutan huruf yang benar.
                resampleInto(vx, vy, cnt, ideal, DENSE)
                val shape = dtw(dense, ideal, prevRow, curRow)
                if (shape > MAX_MEAN_COST) continue

                val cost = shape + penalty
                val lc = learned[w] ?: 0
                val score = -SHAPE_WEIGHT * cost + FREQ_WEIGHT * z +
                    (bigrams?.bonus(prev, w) ?: 0.0) * CONTEXT_WEIGHT +
                    (if (lc > 0) 0.8 + 0.4 * ln(lc.toDouble()) else 0.0)

                if (top.size == max && score <= top.last().score) continue
                var pos = top.size
                while (pos > 0 && top[pos - 1].score < score) pos--
                top.add(pos, Candidate(w, score, cost.toDouble()))
                if (top.size > max) top.removeAt(top.size - 1)
            }
        }
        return top
    }

    // ---------- geometri ----------

    /** DTW dengan pita Sakoe-Chiba; hasil dibagi (2*DENSE) sehingga kira-kira jarak rata-rata per titik. */
    private fun dtw(a: FloatArray, b: FloatArray, prev: FloatArray, cur: FloatArray): Float {
        val inf = Float.MAX_VALUE / 4
        for (j in 0 until DENSE) prev[j] = inf
        for (i in 0 until DENSE) {
            val lo = max(0, i - BAND)
            val hi = min(DENSE - 1, i + BAND)
            for (j in 0 until DENSE) cur[j] = inf
            for (j in lo..hi) {
                val dx = a[2 * i] - b[2 * j]; val dy = a[2 * i + 1] - b[2 * j + 1]
                val d = sqrt(dx * dx + dy * dy)
                val best = if (i == 0 && j == 0) 0f else {
                    var m = inf
                    if (i > 0 && prev[j] < m) m = prev[j]
                    if (j > 0 && cur[j - 1] < m) m = cur[j - 1]
                    if (i > 0 && j > 0 && prev[j - 1] < m) m = prev[j - 1]
                    m
                }
                cur[j] = if (best >= inf) inf else best + d
            }
            for (j in 0 until DENSE) prev[j] = cur[j]
        }
        return prev[DENSE - 1] / (1.5f * DENSE)
    }

    private fun nearChars(byChar: Map<Char, List<FloatArray>>, x: Float, y: Float): Set<Char> {
        val out = HashSet<Char>()
        var bestCh = 'a'
        var bestD = Float.MAX_VALUE
        for ((ch, list) in byChar) {
            for (k in list) {
                val d = hypot(k[0] - x, k[1] - y)
                if (d <= EDGE_RADIUS) out += ch
                if (d < bestD) { bestD = d; bestCh = ch }
            }
        }
        out += bestCh
        return out
    }

    private fun nearest(list: List<FloatArray>, x: Float, y: Float): FloatArray {
        var best = list[0]
        var bd = Float.MAX_VALUE
        for (k in list) {
            val d = hypot(k[0] - x, k[1] - y)
            if (d < bd) { bd = d; best = k }
        }
        return best
    }

    private fun median(v: List<Float>): Float = v.sorted()[v.size / 2]

    companion object {
        const val DENSE = 40
        const val BAND = 14
        const val ORDER_SLACK = 2
        const val ORDER_PENALTY = 0.0f
        const val MAX_WORD = 24
        const val MIN_PATH_UNITS = 0.9f
        const val EDGE_RADIUS = 1.3f
        const val MIN_RATIO = 0.5f
        const val MAX_RATIO = 2.2f
        const val MAX_MEAN_COST = 1.3f
        const val FREE_MISS = 0.75f
        const val REJECT_MISS = 2.4f
        const val MISS_WEIGHT = 0.6f
        const val SHAPE_WEIGHT = 8.0
        const val FREQ_WEIGHT = 0.4
        const val CONTEXT_WEIGHT = 0.5

        fun length(p: FloatArray, n: Int): Float {
            var l = 0f
            for (i in 1 until n) l += hypot(p[2 * i] - p[2 * i - 2], p[2 * i + 1] - p[2 * i - 1])
            return l
        }

        /** Resample lintasan ke [count] titik berjarak sama di sepanjang lintasan. */
        fun resample(p: FloatArray, n: Int, count: Int): FloatArray {
            val out = FloatArray(count * 2)
            resampleInto(p, n, out, count)
            return out
        }

        private fun resampleInto(p: FloatArray, n: Int, out: FloatArray, count: Int) {
            val xs = FloatArray(n) { p[2 * it] }
            val ys = FloatArray(n) { p[2 * it + 1] }
            resampleInto(xs, ys, n, out, count)
        }

        fun resampleInto(xs: FloatArray, ys: FloatArray, n: Int, out: FloatArray, count: Int) {
            var total = 0f
            for (i in 1 until n) total += hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
            if (total <= 1e-6f) {
                for (i in 0 until count) { out[2 * i] = xs[0]; out[2 * i + 1] = ys[0] }
                return
            }
            val step = total / (count - 1)
            var seg = 1
            var segStart = 0f
            var segLen = hypot(xs[1] - xs[0], ys[1] - ys[0])
            for (k in 0 until count) {
                val target = min(k * step, total)
                while (seg < n - 1 && segStart + segLen < target) {
                    segStart += segLen
                    seg++
                    segLen = hypot(xs[seg] - xs[seg - 1], ys[seg] - ys[seg - 1])
                }
                val t = if (segLen <= 1e-6f) 0f else ((target - segStart) / segLen).coerceIn(0f, 1f)
                out[2 * k] = xs[seg - 1] + (xs[seg] - xs[seg - 1]) * t
                out[2 * k + 1] = ys[seg - 1] + (ys[seg] - ys[seg - 1]) * t
            }
        }
    }
}
