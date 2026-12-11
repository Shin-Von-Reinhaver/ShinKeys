package com.shinvonreinhaver.keyboard.layout

/** Deskripsi tombol untuk pembaca layar (TalkBack). Murni (tanpa Android) supaya bisa dites. */
object KeyDescriptions {
    private val symbolNames = mapOf(
        "," to "koma", "." to "titik", "?" to "tanda tanya", "!" to "tanda seru", "@" to "at", "#" to "tagar",
        "$" to "dolar", "_" to "garis bawah", "&" to "dan", "-" to "strip", "+" to "tambah", "(" to "kurung buka",
        ")" to "kurung tutup", "/" to "garis miring", "*" to "bintang", "\"" to "tanda kutip ganda",
        "'" to "tanda kutip tunggal", ":" to "titik dua", ";" to "titik koma", "%" to "persen", "=" to "sama dengan",
        "<" to "kurang dari", ">" to "lebih dari", "\\" to "garis miring terbalik", "~" to "tilde", "|" to "garis tegak",
        "^" to "caret", "[" to "kurung siku buka", "]" to "kurung siku tutup", "{" to "kurung kurawal buka",
        "}" to "kurung kurawal tutup", "`" to "aksen grave"
    )

    /** [shiftState]: 0 mati, 1 aktif untuk satu huruf, 2 kunci huruf kapital. */
    fun describe(key: Key, shiftState: Int, lettersLayer: Boolean): String = when (key.type) {
        KeyType.SHIFT -> when (shiftState) {
            2 -> "Shift, kunci huruf kapital aktif"
            1 -> "Shift, aktif"
            else -> "Shift"
        }
        KeyType.BACKSPACE -> "Hapus"
        KeyType.ENTER -> "Enter"
        KeyType.SPACE -> "Spasi"
        KeyType.SYMBOLS -> "Simbol dan angka"
        KeyType.SYMBOLS2 -> "Simbol lainnya"
        KeyType.LETTERS -> "Huruf"
        KeyType.GLOBE -> "Ganti bahasa"
        KeyType.EMOJI -> "Emoji"
        KeyType.ARROW_LEFT -> "Panah kiri"
        KeyType.ARROW_RIGHT -> "Panah kanan"
        KeyType.ARROW_UP -> "Panah atas"
        KeyType.ARROW_DOWN -> "Panah bawah"
        KeyType.CHAR -> charName(key.label, lettersLayer && shiftState > 0)
    }

    fun charName(label: String, shifted: Boolean): String {
        if (label.length == 1) {
            val c = label[0]
            if (c.isLetter()) return if (shifted) "huruf kapital ${c.uppercaseChar()}" else "huruf $c"
            if (c.isDigit()) return "angka $c"
        }
        return symbolNames[label] ?: label
    }
}
