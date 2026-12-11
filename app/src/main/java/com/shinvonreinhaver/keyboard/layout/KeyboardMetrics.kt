package com.shinvonreinhaver.keyboard.layout

/** Hitungan ukuran keyboard yang murni (tanpa Android), supaya bisa dites. */
object KeyboardMetrics {
    const val TOOLBAR_DP = 40f
    const val SUGGEST_DP = 40f
    const val GRID_PAD_DP = 8f
    const val MIN_KEY_DP = 32f
    const val MAX_SCREEN_FRACTION = 0.56f

    const val KEY_HEIGHT_MIN = 36
    const val KEY_HEIGHT_MAX = 80
    const val WIDTH_MIN = 60
    const val WIDTH_MAX = 100

    const val ALIGN_LEFT = 0
    const val ALIGN_CENTER = 1
    const val ALIGN_RIGHT = 2

    const val CHROME_DP = TOOLBAR_DP + SUGGEST_DP

    /**
     * Tinggi satu baris tombol (dp): pilihan pengguna, tetapi total keyboard dibatasi sekitar 56% tinggi layar
     * (kolom teks tetap terlihat), dan tidak kurang dari [MIN_KEY_DP].
     */
    fun keyDp(preferredDp: Int, rows: Float, screenHeightDp: Float, chromeDp: Float = CHROME_DP): Float {
        val maxKey = (screenHeightDp * MAX_SCREEN_FRACTION - chromeDp - GRID_PAD_DP) / rows
        return minOf(preferredDp.toFloat(), maxKey).coerceAtLeast(MIN_KEY_DP)
    }

    fun keyDp(preferredDp: Int, rows: Int, screenHeightDp: Float): Float = keyDp(preferredDp, rows.toFloat(), screenHeightDp)

    /** [rows] boleh pecahan: baris panah lebih pendek dari baris huruf. */
    fun gridHeightDp(keyDp: Float, rows: Float): Float = rows * keyDp + GRID_PAD_DP

    fun gridHeightDp(keyDp: Float, rows: Int): Float = gridHeightDp(keyDp, rows.toFloat())

    /** Tinggi bar toolbar dan bar saran yang sedang tampil (dp). */
    fun chromeDp(showToolbar: Boolean, showSuggestBar: Boolean): Float =
        (if (showToolbar) TOOLBAR_DP else 0f) + (if (showSuggestBar) SUGGEST_DP else 0f)

    /** Tinggi baris panah relatif terhadap baris huruf. */
    const val ARROW_ROW_FACTOR = 0.55f

    /**
     * Ruang kosong kiri/kanan (piksel) agar keyboard selebar [widthPct]% dari [totalPx],
     * rata kiri / tengah / kanan. Jumlah kiri + kanan selalu = sisa lebar.
     */
    fun horizontalInsets(totalPx: Int, widthPct: Int, align: Int): Pair<Int, Int> {
        val pct = widthPct.coerceIn(WIDTH_MIN, WIDTH_MAX)
        val free = (totalPx - totalPx * pct / 100).coerceAtLeast(0)
        val left = when (align) {
            ALIGN_LEFT -> 0
            ALIGN_RIGHT -> free
            else -> free / 2
        }
        return left to (free - left)
    }

    /** Preset bentuk tombol → kelengkungan sudut (%). */
    const val CORNER_SQUARE = 8
    const val CORNER_ROUNDED = 42
    const val CORNER_CAPSULE = 100

    /** Preset yang cocok dengan [cornerPct] (0 = kotak, 1 = membulat, 2 = kapsul) atau -1 bila nilai kustom. */
    fun cornerPreset(cornerPct: Int): Int = when (cornerPct) {
        CORNER_SQUARE -> 0
        CORNER_ROUNDED -> 1
        CORNER_CAPSULE -> 2
        else -> -1
    }

    fun cornerOfPreset(preset: Int): Int = when (preset) {
        0 -> CORNER_SQUARE
        2 -> CORNER_CAPSULE
        else -> CORNER_ROUNDED
    }
}
