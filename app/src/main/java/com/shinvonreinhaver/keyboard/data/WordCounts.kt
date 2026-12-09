package com.shinvonreinhaver.keyboard.data

/** Kata yang dipelajari beserta jumlah pemakaiannya. Murni (tanpa Android) supaya mudah dites. */
class WordCounts(initial: Map<String, Int> = emptyMap()) {
    private val map = HashMap<String, Int>(initial)

    val size: Int get() = map.size

    /** Peta hidup yang dipakai langsung oleh pemberi saran; perubahan di sini langsung terlihat olehnya. */
    fun asMap(): MutableMap<String, Int> = map

    fun learn(word: String, by: Int = 1) {
        map[word] = (map[word] ?: 0) + by
        if (map.size > MAX) map.entries.sortedBy { it.value }.take(PRUNE).forEach { map.remove(it.key) }
    }

    /** Tambah kata secara manual. Mengembalikan false bila kata tidak valid. Kata yang sudah ada dinaikkan peringkatnya. */
    fun add(word: String): Boolean {
        val w = normalize(word) ?: return false
        learn(w, ADDED_WEIGHT)
        return true
    }

    fun remove(word: String): Boolean = map.remove(word) != null

    /** Daftar kata (terbanyak dipakai dulu), opsional disaring dengan [query]. */
    fun list(query: String = "", limit: Int = 200): List<Pair<String, Int>> {
        val q = query.trim().lowercase()
        return map.entries
            .filter { q.isEmpty() || it.key.contains(q) }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(limit)
            .map { it.key to it.value }
    }

    fun serialize(): String = map.entries.joinToString("\n") { "${it.key}\t${it.value}" }

    companion object {
        const val MAX = 4500
        const val PRUNE = 500
        const val ADDED_WEIGHT = 5

        fun parse(raw: String): WordCounts {
            val m = HashMap<String, Int>()
            raw.lines().forEach { line ->
                val p = line.split('\t')
                if (p.size == 2) p[1].toIntOrNull()?.let { m[p[0]] = it }
            }
            return WordCounts(m)
        }

        /** Kata valid: huruf, apostrof, atau tanda hubung; 2..40 karakter. Dikembalikan huruf kecil. */
        fun normalize(word: String): String? {
            val t = word.trim().lowercase()
            if (t.length !in 2..40) return null
            if (!t.all { it.isLetter() || it == '\'' || it == '-' }) return null
            return t
        }
    }
}
