package com.shinvonreinhaver.keyboard.suggest

/**
 * Prediksi emoji dari kata yang sedang diketik ("Prediksi emoji" di SwiftKey/FUTO).
 * Datanya di aset teks `emoji_keywords.txt`: baris "kata1,kata2<TAB>emoji emoji" (Indonesia dan Inggris).
 */
class EmojiSuggest private constructor(private val map: Map<String, List<String>>) {

    /** Emoji untuk kata [word] yang sudah lengkap (tidak peka huruf besar/kecil); kosong bila tidak ada. */
    fun suggest(word: String, limit: Int = 1): List<String> =
        map[word.lowercase()]?.take(limit) ?: emptyList()

    val size: Int get() = map.size

    companion object {
        fun parse(lines: Sequence<String>): EmojiSuggest {
            val m = HashMap<String, List<String>>()
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val p = line.split('\t')
                if (p.size != 2) continue
                val emojis = p[1].trim().split(' ').filter { it.isNotEmpty() }
                if (emojis.isEmpty()) continue
                for (w in p[0].split(',')) {
                    val k = w.trim().lowercase()
                    if (k.length >= 2) m.putIfAbsent(k, emojis)
                }
            }
            return EmojiSuggest(m)
        }

        val EMPTY = EmojiSuggest(emptyMap())
    }
}
