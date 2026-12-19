package com.shinvonreinhaver.keyboard.theme

object ColorAlpha {
    /** Kalikan alfa [color] dengan [pct] persen (0..100); warna RGB tidak berubah. */
    fun scale(color: Int, pct: Int): Int {
        val alpha = ((color ushr 24) * pct.coerceIn(0, 100) + 50) / 100
        return (color and 0x00FFFFFF) or (alpha shl 24)
    }
}
