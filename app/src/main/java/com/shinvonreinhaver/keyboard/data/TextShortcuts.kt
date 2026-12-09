package com.shinvonreinhaver.keyboard.data

/**
 * Pintasan teks (seperti "Pintasan teks" di Gboard): ketik kata singkat lalu spasi, diganti teks panjang
 * (mis. "omw" -> "Otw, sampai sebentar lagi"). Murni (tanpa Android) supaya bisa dites.
 */
class TextShortcuts(entries: Map<String, String> = emptyMap()) {
    private val map = LinkedHashMap<String, String>(entries)

    val size: Int get() = map.size

    /** Teks pengganti untuk [word] (tidak peka huruf besar/kecil), atau null. */
    fun lookup(word: String): String? = map[word.lowercase()]

    fun all(): List<Pair<String, String>> = map.entries.sortedBy { it.key }.map { it.key to it.value }

    /** Simpan pintasan. false bila kunci atau teks tidak valid, atau daftar sudah penuh. */
    fun put(key: String, expansion: String): Boolean {
        val k = normalizeKey(key) ?: return false
        if (expansion.isBlank() || expansion.length > MAX_EXPANSION) return false
        if (!map.containsKey(k) && map.size >= MAX_ENTRIES) return false
        map[k] = expansion
        return true
    }

    fun remove(key: String): Boolean = map.remove(key.lowercase()) != null

    fun serialize(): String = map.entries.joinToString("\n") { it.key + "\t" + escape(it.value) }

    companion object {
        const val MAX_ENTRIES = 200
        const val MAX_EXPANSION = 500

        /** Kunci: huruf dan apostrof saja (sama dengan kata yang dikenali keyboard), 2..20 karakter. */
        fun normalizeKey(key: String): String? {
            val k = key.trim().lowercase()
            if (k.length !in 2..20) return null
            if (!k.all { it.isLetter() || it == '\'' }) return null
            return k
        }

        fun parse(raw: String): TextShortcuts {
            val m = LinkedHashMap<String, String>()
            raw.split('\n').forEach { line ->
                val i = line.indexOf('\t')
                if (i > 0) {
                    val k = normalizeKey(line.substring(0, i))
                    val e = unescape(line.substring(i + 1))
                    if (k != null && e.isNotBlank()) m[k] = e
                }
            }
            return TextShortcuts(m)
        }

        fun escape(s: String): String = buildString {
            for (c in s) when (c) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\t' -> append("\\t")
                '\r' -> {}
                else -> append(c)
            }
        }

        fun unescape(s: String): String = buildString {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    when (s[i + 1]) {
                        'n' -> append('\n')
                        't' -> append('\t')
                        '\\' -> append('\\')
                        else -> { append(c); append(s[i + 1]) }
                    }
                    i += 2
                } else {
                    append(c)
                    i++
                }
            }
        }
    }
}
