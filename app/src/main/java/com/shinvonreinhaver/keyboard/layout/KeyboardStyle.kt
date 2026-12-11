package com.shinvonreinhaver.keyboard.layout

import com.shinvonreinhaver.keyboard.theme.KbTheme

/** Potret (immutable) semua pengaturan yang memengaruhi GAMBAR keyboard; dibuat ulang setiap pengaturan berubah. */
data class KeyboardStyle(
    val theme: KbTheme,
    val split: Boolean,
    val splitGapPct: Int,
    val showHints: Boolean,
    val keyAlphaPct: Int,
    val longPressMs: Int,
    /** Kelengkungan sudut tombol 0..100 (% dari setengah tinggi tombol; 100 = kapsul). */
    val cornerPct: Int,
    val gapHDp: Float,
    val gapVDp: Float,
    val lip: Boolean,
    val popup: Boolean,
    val accents: Boolean,
    val quickPeriod: Boolean,
    val spaceCursor: Boolean,
    val swipeDelete: Boolean,
    val swipeSensitive: Boolean,
    val fontScale: Float
)
