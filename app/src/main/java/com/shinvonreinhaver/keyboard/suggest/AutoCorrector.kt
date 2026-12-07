package com.shinvonreinhaver.keyboard.suggest

import com.shinvonreinhaver.keyboard.lexicon.Lexicon

/**
 * Koreksi otomatis konservatif. Tidak mengganti kata bila:
 * - kata sudah ada di kamus, pernah dipelajari pengguna, atau dikenali sebagai bentuk turunan sah ([isKnownForm]);
 * - kata bukan murni huruf ASCII a-z (aksen/aksara lain tidak disentuh) atau lebih pendek dari [MIN_LEN];
 * - kata berhuruf kapital di tengah kalimat (kemungkinan nama) dan [allowCapitalized] = false;
 * - kandidat tidak tunggal (dua kandidat berbeda atau lebih = ambigu, tidak menebak).
 * Kandidat harus ada di kamus, cukup umum ([minCandidateZipf]), berjarak edit 1 (ganti, sisip/hapus, atau tukar
 * dua huruf bersebelahan) dan berawalan huruf yang sama.
 */
class AutoCorrector(
    private val lexicon: Lexicon,
    private val isKnownForm: (String) -> Boolean = { false },
    private val minCandidateZipf: Double = 0.0
) {
    constructor(seed: List<String>) : this(Lexicon.fromRanked(seed))

    fun correct(word: String, learned: Map<String, Int>, allowCapitalized: Boolean = true): String? {
        // hanya huruf Latin ASCII: kata beraksen/non-Latin (café, señor, Zürich, 日本語) tidak pernah disentuh
        if (word.length < MIN_LEN || !word.all { it in 'a'..'z' || it in 'A'..'Z' }) return null
        val w = word.lowercase()
        if (!allowCapitalized && word.any { it.isUpperCase() }) return null
        if (lexicon.contains(w) || (learned[w] ?: 0) > 0) return null
        if (isKnownForm(w)) return null

        var found: String? = null
        for (i in lexicon.indicesByFirstLetter(w[0])) {
            val c = lexicon.word(i)
            val d = c.length - w.length
            if (d < -1 || d > 1) continue
            if (lexicon.zipfAt(i) < minCandidateZipf) continue
            if (distanceIsOne(w, c)) {
                if (found != null && found != c) return null // ambigu: jangan menebak
                found = c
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
                if (a.substring(i + 1) == b.substring(i + 1)) return true
                return i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                    a.substring(i + 2) == b.substring(i + 2)
            }
            val longer = if (diff > 0) a else b
            val shorter = if (diff > 0) b else a
            return longer.substring(i + 1) == shorter.substring(i)
        }
    }
}
