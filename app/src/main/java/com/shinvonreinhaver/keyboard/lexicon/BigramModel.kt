package com.shinvonreinhaver.keyboard.lexicon

import kotlin.math.ln

/**
 * Model bigram sederhana: jumlah kemunculan pasangan (kata sebelumnya, kata). "<s>" = awal kalimat.
 * Data dibaca dari aset (hitungan dari korpus UD), bukan dari ketikan pengguna.
 */
class BigramModel(rows: Iterable<Triple<String, String, Int>>) {
    private val next = HashMap<String, MutableMap<String, Int>>()

    init {
        for ((a, b, n) in rows) next.getOrPut(a) { HashMap() }[b] = n
    }

    fun count(prev: String, word: String): Int = next[prev]?.get(word) ?: 0

    /** Penerus paling sering dari [prev], urut menurun. */
    fun successors(prev: String, limit: Int = 8): List<Pair<String, Int>> =
        next[prev]?.entries?.sortedByDescending { it.value }?.take(limit)?.map { it.key to it.value }.orEmpty()

    /** Bonus skor (skala zipf) bila pasangan pernah terlihat; 0 bila belum. */
    fun bonus(prev: String?, word: String): Double {
        if (prev == null) return 0.0
        val c = count(prev, word)
        return if (c > 0) 1.0 + 0.7 * ln(c.toDouble()) else 0.0
    }

    val pairCount: Int get() = next.values.sumOf { it.size }

    companion object {
        fun fromLines(lines: Sequence<String>): BigramModel = BigramModel(
            lines.mapNotNull { raw ->
                val p = raw.trim().split(' ')
                if (p.size != 3) return@mapNotNull null
                val n = p[2].toIntOrNull() ?: return@mapNotNull null
                Triple(p[0], p[1], n)
            }.asIterable()
        )
    }
}
