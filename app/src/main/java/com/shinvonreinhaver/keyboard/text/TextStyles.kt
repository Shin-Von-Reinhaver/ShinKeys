package com.shinvonreinhaver.keyboard.text

/**
 * Gaya teks ("WordStyles" di FUTO): huruf dan angka diganti karakter Unicode bergaya (tebal, miring, dll.)
 * yang tampil sama di aplikasi mana pun tanpa format teks kaya. Kode titik dihitung (bukan ditulis literal)
 * supaya source bebas dari karakter khusus. Murni (tanpa Android).
 */
object TextStyles {
    enum class Style(val label: String) {
        NORMAL("Biasa"), BOLD("Tebal"), ITALIC("Miring"), BOLD_ITALIC("Tebal miring"),
        MONO("Monospasi"), CIRCLED("Berlingkar"), FULLWIDTH("Lebar penuh")
    }

    /** Awal blok untuk huruf besar, huruf kecil, dan angka (-1 = tidak ada). */
    private class Block(val upper: Int, val lower: Int, val digit: Int)

    private val blocks = mapOf(
        Style.BOLD to Block(0x1D400, 0x1D41A, 0x1D7CE),
        Style.ITALIC to Block(0x1D434, 0x1D44E, -1),
        Style.BOLD_ITALIC to Block(0x1D468, 0x1D482, -1),
        Style.MONO to Block(0x1D670, 0x1D68A, 0x1D7F6),
        Style.CIRCLED to Block(0x24B6, 0x24D0, -1),
        Style.FULLWIDTH to Block(0xFF21, 0xFF41, 0xFF10)
    )

    private const val ITALIC_SMALL_H = 0x210E      // huruf h miring punya kode tersendiri

    private fun styled(style: Style, cp: Int): Int {
        val b = blocks[style] ?: return cp
        return when (cp) {
            in 'A'.code..'Z'.code -> b.upper + (cp - 'A'.code)
            in 'a'.code..'z'.code -> if (style == Style.ITALIC && cp == 'h'.code) ITALIC_SMALL_H else b.lower + (cp - 'a'.code)
            in '0'.code..'9'.code -> when {
                b.digit >= 0 -> b.digit + (cp - '0'.code)
                style == Style.CIRCLED -> if (cp == '0'.code) 0x24EA else 0x2460 + (cp - '1'.code)
                else -> cp                            // gaya tanpa angka khusus: angka dibiarkan
            }
            else -> cp
        }
    }

    private fun toPlainCp(cp: Int): Int {
        for ((style, b) in blocks) {
            if (style == Style.ITALIC && cp == ITALIC_SMALL_H) return 'h'.code
            if (cp in b.upper until b.upper + 26) return 'A'.code + (cp - b.upper)
            if (cp in b.lower until b.lower + 26) return 'a'.code + (cp - b.lower)
            if (b.digit >= 0 && cp in b.digit until b.digit + 10) return '0'.code + (cp - b.digit)
            if (style == Style.CIRCLED) {
                if (cp == 0x24EA) return '0'.code
                if (cp in 0x2460..0x2468) return '1'.code + (cp - 0x2460)
            }
        }
        return cp
    }

    private fun map(text: String, f: (Int) -> Int): String {
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            sb.appendCodePoint(f(cp))
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    /** Teks polos (kembali ke huruf dan angka biasa). */
    fun plain(text: String): String = map(text, ::toPlainCp)

    fun apply(style: Style, text: String): String = if (style == Style.NORMAL) plain(text) else map(plain(text)) { styled(style, it) }

    /** Gaya yang dipakai [text] (dilihat dari huruf/angka pertama yang bergaya); NORMAL bila polos. */
    fun detect(text: String): Style {
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (toPlainCp(cp) == cp) continue
            for ((style, b) in blocks) {
                if (cp in b.upper until b.upper + 26 || cp in b.lower until b.lower + 26 || (style == Style.ITALIC && cp == ITALIC_SMALL_H)) return style
            }
        }
        return Style.NORMAL
    }

    /** Gaya berikutnya dalam siklus Biasa -> Tebal -> Miring -> ... -> Biasa, beserta hasilnya. */
    fun cycle(text: String): Pair<Style, String> {
        val all = Style.values()
        val next = all[(detect(text).ordinal + 1) % all.size]
        return next to apply(next, text)
    }
}
