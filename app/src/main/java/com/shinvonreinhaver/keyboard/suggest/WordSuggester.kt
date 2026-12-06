package com.shinvonreinhaver.keyboard.suggest

/** Saran kata sederhana: kata yang dipelajari (diurutkan frekuensi) lalu kamus bawaan. */
class WordSuggester(private val seed: List<String>) {

    fun suggest(prefix: String, learned: Map<String, Int>, max: Int = 3): List<String> {
        val p = prefix.lowercase()
        val out = LinkedHashSet<String>()
        if (p.isEmpty()) {
            learned.entries.sortedByDescending { it.value }.take(max).forEach { out += it.key }
            for (w in seed) { if (out.size >= max) break; out += w }
            return out.take(max)
        }
        learned.entries
            .filter { it.key.startsWith(p) && it.key != p }
            .sortedByDescending { it.value }
            .forEach { out += it.key }
        for (w in seed) {
            if (out.size >= max) break
            if (w.startsWith(p) && w != p) out += w
        }
        return out.take(max).map { matchCase(prefix, it) }
    }

    companion object {
        fun matchCase(prefix: String, word: String): String = when {
            prefix.length > 1 && prefix.all { it.isUpperCase() } -> word.uppercase()
            prefix.isNotEmpty() && prefix.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
    }
}
