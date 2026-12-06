package com.shinvonreinhaver.keyboard.suggest

/**
 * Koreksi otomatis konservatif. Sengaja hati-hati agar tidak mengubah kata secara keliru:
 * - hanya kata berisi huruf, panjang minimal [MIN_LEN];
 * - tidak menyentuh kata yang sudah ada di kamus atau yang pernah dipelajari dari ketikan pengguna;
 * - kandidat harus berjarak edit 1 (salah huruf, huruf kurang/lebih, atau dua huruf tertukar),
 *   diawali huruf yang sama, dan HARUS tunggal (jika ada dua kandidat atau lebih, tidak dikoreksi).
 * Karena kamus bawaan masih kecil, koreksi hanya terjadi untuk kata-kata yang ada di kamus tersebut.
 */
class AutoCorrector(seed: List<String>) {

    private val dict: Set<String> = seed.map { it.lowercase() }.toHashSet()
    private val byLen: Map<Int, List<String>> = dict.groupBy { it.length }

    /** Mengembalikan kata pengganti (huruf besar/kecil mengikuti [word]) atau null bila tidak perlu dikoreksi. */
    fun correct(word: String, learned: Map<String, Int>): String? {
        if (word.length < MIN_LEN || !word.all { it.isLetter() }) return null
        val w = word.lowercase()
        if (w in dict || (learned[w] ?: 0) > 0) return null

        var found: String? = null
        for (len in (w.length - 1)..(w.length + 1)) {
            for (c in byLen[len].orEmpty()) {
                if (c[0] != w[0]) continue
                if (distanceIsOne(w, c)) {
                    if (found != null && found != c) return null // ambigu: jangan menebak
                    found = c
                }
            }
        }
        return found?.let { WordSuggester.matchCase(word, it) }
    }

    companion object {
        const val MIN_LEN = 4

        /** True jika a dan b berjarak tepat 1: ganti, sisip/hapus, atau tukar dua huruf bersebelahan. */
        fun distanceIsOne(a: String, b: String): Boolean {
            if (a == b) return false
            val diff = a.length - b.length
            if (diff > 1 || diff < -1) return false
            var i = 0
            while (i < a.length && i < b.length && a[i] == b[i]) i++
            if (diff == 0) {
                if (a.substring(i + 1) == b.substring(i + 1)) return true // ganti 1 huruf
                return i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                    a.substring(i + 2) == b.substring(i + 2) // tukar 2 huruf
            }
            val longer = if (diff > 0) a else b
            val shorter = if (diff > 0) b else a
            return longer.substring(i + 1) == shorter.substring(i)
        }
    }
}
