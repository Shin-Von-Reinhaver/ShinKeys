package com.shinvonreinhaver.keyboard.layout

import com.shinvonreinhaver.keyboard.view.Icon

enum class KeyType { CHAR, SHIFT, BACKSPACE, ENTER, SPACE, SYMBOLS, SYMBOLS2, LETTERS, GLOBE, EMOJI, ARROW_LEFT, ARROW_RIGHT, ARROW_UP, ARROW_DOWN }

/**
 * Satu tombol.
 * [hint]   simbol kecil di pojok kanan atas; ditahan = langsung mengetik simbol itu.
 * [icon]   bila ada, tombol digambar dengan ikon custom (bukan teks/emoji).
 * [mirror] khusus mode split: tombol terakhir belah kiri juga muncul sebagai tombol pertama belah kanan
 *          (contoh: huruf g dan v muncul di kedua sisi).
 */
data class Key(
    val label: String,
    val type: KeyType = KeyType.CHAR,
    val hint: String? = null,
    val weight: Float = 1f,
    val mirror: Boolean = false,
    val special: Boolean = false,
    val icon: Icon? = null
)

/** [indent] hanya dipakai mode normal; [splitAfter] = jumlah tombol di belah kiri (mode split). */
data class Row(val keys: List<Key>, val indent: Float = 0f, val splitAfter: Int = keys.size / 2, val height: Float = 1f)

class Layout(val rows: List<Row>) {
    /** Sidik jari susunan tombol: sama berarti susunan tombol tidak berubah (hanya gaya yang berubah). */
    val signature: String by lazy {
        rows.joinToString("|") { r -> r.height.toString() + ">" + r.keys.joinToString(",") { "${it.type}:${it.label}:${it.icon}" } }
    }
}
