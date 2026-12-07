package com.shinvonreinhaver.keyboard.suggest

import com.shinvonreinhaver.keyboard.lexicon.BigramModel
import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import kotlin.math.ln

/**
 * Saran kata: pelengkap awalan dan prediksi kata berikutnya.
 * Skor = zipf (frekuensi unigram) + bonus bigram (kata sebelumnya) + bonus kata yang dipelajari pengguna.
 * Kata yang dipelajari dapat mengungguli kata kamus yang jarang, tetapi tidak otomatis mengalahkan kata yang
 * jauh lebih umum.
 */
class WordSuggester(private val lexicon: Lexicon, private val bigrams: BigramModel? = null) {

    constructor(seed: List<String>) : this(Lexicon.fromRanked(seed))

    private class Scored(val word: String, val score: Double)

    /**
     * @param prefix awalan yang sedang diketik (boleh kosong untuk prediksi kata berikutnya)
     * @param learned kata yang dipelajari dari ketikan pengguna (huruf kecil -> jumlah)
     * @param prev kata sebelumnya, "<s>" untuk awal kalimat, null bila tidak ada konteks
     */
    fun suggest(prefix: String, learned: Map<String, Int>, max: Int = 3, prev: String? = null): List<String> {
        val p = prefix.lowercase()
        val top = ArrayList<Scored>(max + 1)
        val seen = HashSet<String>()

        fun offer(w: String, base: Double) {
            if (w == p) return
            val lc = learned[w] ?: 0
            val score = base + (bigrams?.bonus(prev, w) ?: 0.0) + learnedBonus(lc)
            if (top.size == max && score <= top.last().score) return
            var i = top.size
            while (i > 0 && top[i - 1].score < score) i--
            top.add(i, Scored(w, score))
            if (top.size > max) top.removeAt(top.size - 1)
        }

        if (p.isEmpty()) {
            // prediksi kata berikutnya: penerus bigram, kata yang dipelajari, lalu kata paling umum
            if (prev != null) bigrams?.successors(prev, 10)?.forEach { (w, _) -> if (seen.add(w)) offer(w, lexicon.zipf(w).takeIf { it > 0 } ?: DEFAULT_ZIPF) }
            for ((w, _) in learned.entries.sortedByDescending { it.value }.take(10)) if (seen.add(w)) offer(w, lexicon.zipf(w).takeIf { it > 0 } ?: DEFAULT_ZIPF)
            for (w in lexicon.topWords(30)) if (seen.add(w)) offer(w, lexicon.zipf(w))
        } else {
            for (i in lexicon.prefixRange(p)) {
                val w = lexicon.word(i)
                seen.add(w)
                offer(w, lexicon.zipfAt(i))
            }
            for (w in learned.keys) if (w.startsWith(p) && seen.add(w)) offer(w, DEFAULT_ZIPF)
        }
        return top.map { if (p.isEmpty()) it.word else matchCase(prefix, it.word) }
    }

    private fun learnedBonus(count: Int): Double = if (count <= 0) 0.0 else 1.6 + 0.6 * ln(count.toDouble())

    companion object {
        /** Zipf dasar untuk kata yang dipelajari tetapi tidak ada di kamus. */
        const val DEFAULT_ZIPF = 3.0

        fun matchCase(prefix: String, word: String): String = when {
            prefix.length > 1 && prefix.all { it.isUpperCase() } -> word.uppercase()
            prefix.isNotEmpty() && prefix.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
    }
}
