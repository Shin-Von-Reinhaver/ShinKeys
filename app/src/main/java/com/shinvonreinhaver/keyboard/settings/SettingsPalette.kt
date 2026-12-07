package com.shinvonreinhaver.keyboard.settings

import com.shinvonreinhaver.keyboard.theme.Themes

/** Warna halaman pengaturan untuk mode terang dan gelap (mengikuti pengaturan sistem). Murni, bisa dites. */
class SettingsPalette(
    val bg: Int,
    val card: Int,
    val text: Int,
    val text2: Int,
    val accent: Int,
    val divider: Int,
    val danger: Int
) {
    val onAccent: Int get() = Themes.onColor(accent)

    companion object {
        val LIGHT = SettingsPalette(
            bg = 0xFFF1F3F5.toInt(), card = 0xFFFFFFFF.toInt(), text = 0xFF1F2327.toInt(), text2 = 0xFF555B61.toInt(),
            accent = 0xFF1859C7.toInt(), divider = 0xFFE1E5E9.toInt(), danger = 0xFFB3261E.toInt()
        )
        val DARK = SettingsPalette(
            bg = 0xFF101214.toInt(), card = 0xFF1C2024.toInt(), text = 0xFFE8EAED.toInt(), text2 = 0xFFA9AFB6.toInt(),
            accent = 0xFF8AB4F8.toInt(), divider = 0xFF2C3136.toInt(), danger = 0xFFF2B8B5.toInt()
        )
        fun forNight(night: Boolean) = if (night) DARK else LIGHT
    }
}
