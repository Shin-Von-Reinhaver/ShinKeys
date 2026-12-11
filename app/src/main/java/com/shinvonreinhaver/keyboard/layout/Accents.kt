package com.shinvonreinhaver.keyboard.layout

/**
 * Pilihan karakter saat sebuah tombol ditahan (seperti "Karakter beraksen" di SwiftKey/Gboard):
 * simbol kecil tombol (bila ada) dan huruf beraksen. Murni (tanpa Android) supaya bisa dites.
 */
object Accents {
    private val letters: Map<Char, String> = mapOf(
        'a' to "àáâäæãåā", 'c' to "çćč", 'd' to "ð", 'e' to "èéêëēėę", 'g' to "ğ",
        'i' to "ìíîïīį", 'l' to "ł", 'n' to "ñń", 'o' to "òóôöõøœō", 's' to "śšß",
        'u' to "ùúûüū", 'y' to "ýÿ", 'z' to "źżž"
    )

    /** Tanda baca alternatif untuk tombol titik dan koma ("titik cepat"). */
    private val periodAlternates = listOf("!", "?", ",", ";", ":", "-", "\u2026")
    private val commaAlternates = listOf("'", "\"", ";", ":", "-")

    fun lettersFor(c: Char): List<String> = letters[c.lowercaseChar()]?.map { it.toString() } ?: emptyList()

    /**
     * Daftar pilihan untuk [label]. Urutan: simbol kecil ([hint], bila [showHint]) lebih dulu karena itulah
     * yang selama ini diketik saat tombol ditahan, lalu huruf beraksen / tanda baca. Daftar dengan satu isi
     * berarti tidak ada popup: simbolnya langsung diketik seperti sebelumnya.
     */
    fun options(
        label: String, hint: String?, showHint: Boolean,
        accents: Boolean, quickPeriod: Boolean, shifted: Boolean
    ): List<String> {
        val out = ArrayList<String>()
        if (showHint && hint != null) out += hint
        if (label.length == 1) {
            val c = label[0]
            if (accents && c.isLetter()) out += lettersFor(c).map { if (shifted) it.uppercase() else it }
            if (quickPeriod && c == '.') out += periodAlternates
            if (quickPeriod && c == ',') out += commaAlternates
        }
        return out.distinct()
    }
}
