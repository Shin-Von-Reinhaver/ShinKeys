package com.shinvonreinhaver.keyboard.lexicon

import java.util.Arrays

/**
 * Kamus kata dengan frekuensi (skala zipf: log10 kemunculan per miliar kata; 7 = sangat umum, 3 = jarang).
 *
 * Disimpan sebagai array kata terurut alfabet + array zipf paralel, sehingga:
 *  - [contains] dan [zipf] memakai pencarian biner (tanpa HashMap besar),
 *  - pencarian awalan ([prefixRange]) adalah satu rentang indeks yang berdekatan (setara trie ringkas),
 *  - [indicesByFirstLetter] memberi daftar kata per huruf awal untuk koreksi otomatis dan swipe.
 * Kamus dibangun sekali per bahasa lalu dibaca saja; tidak ada pemindaian kamus penuh tiap ketukan tombol.
 */
class Lexicon private constructor(
    private val words: Array<String>,
    private val zipfs: DoubleArray
) {
    val size: Int get() = words.size

    private val firstLetter: Array<IntArray>
    private val byFrequency: IntArray

    init {
        val buckets = Array(26) { ArrayList<Int>() }
        for (i in words.indices) {
            val c = words[i][0]
            if (c in 'a'..'z') buckets[c - 'a'] += i
        }
        firstLetter = Array(26) { b -> buckets[b].toIntArray() }
        byFrequency = words.indices.sortedByDescending { zipfs[it] }.toIntArray()
    }

    fun word(i: Int): String = words[i]
    fun zipfAt(i: Int): Double = zipfs[i]

    private fun indexOf(word: String): Int = Arrays.binarySearch(words, word)

    fun contains(word: String): Boolean = indexOf(word) >= 0

    /** Zipf kata, atau 0.0 bila tidak ada di kamus. */
    fun zipf(word: String): Double = indexOf(word).let { if (it >= 0) zipfs[it] else 0.0 }

    /** Rentang indeks semua kata berawalan [prefix] (huruf kecil). Kosong bila tidak ada. */
    fun prefixRange(prefix: String): IntRange {
        if (prefix.isEmpty()) return words.indices
        var lo = Arrays.binarySearch(words, prefix)
        if (lo < 0) lo = -lo - 1
        var hi = lo
        while (hi < words.size && words[hi].startsWith(prefix)) hi++
        return lo until hi
    }

    /** Indeks kata berawalan huruf a..z (urutan alfabet). */
    fun indicesByFirstLetter(c: Char): IntArray = if (c in 'a'..'z') firstLetter[c - 'a'] else IntArray(0)

    /** [n] kata paling sering. */
    fun topWords(n: Int): List<String> = byFrequency.take(n).map { words[it] }

    companion object {
        fun fromEntries(entries: Iterable<Pair<String, Double>>): Lexicon {
            val best = HashMap<String, Double>()
            for ((w, z) in entries) {
                if (w.isEmpty()) continue
                val old = best[w]
                if (old == null || z > old) best[w] = z
            }
            val sorted = best.keys.sorted()
            return Lexicon(sorted.toTypedArray(), DoubleArray(sorted.size) { best[sorted[it]]!! })
        }

        /** Baris "kata<TAB>zipf*10". Baris kosong atau berawalan # diabaikan. */
        fun fromLines(lines: Sequence<String>): Lexicon = fromEntries(
            lines.mapNotNull { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@mapNotNull null
                val p = line.split('\t')
                if (p.size != 2) return@mapNotNull null
                val z = p[1].toIntOrNull() ?: return@mapNotNull null
                p[0].lowercase() to z / 10.0
            }.asIterable()
        )

        /** Untuk tes dan cadangan: urutan daftar = urutan frekuensi (zipf menurun dari 7.0). */
        fun fromRanked(ranked: List<String>): Lexicon =
            fromEntries(ranked.mapIndexed { i, w -> w.lowercase() to (7.0 - i * 0.001) })
    }
}
