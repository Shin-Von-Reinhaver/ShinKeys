package com.shinvonreinhaver.keyboard.theme

import android.content.Context
import android.os.Build

/** Warna dinamis sistem (Material You, Android 12+). Di versi lebih lama [build] mengembalikan null. */
object DynamicColors {
    val supported: Boolean get() = Build.VERSION.SDK_INT >= 31

    fun build(context: Context, dark: Boolean, name: String): KbTheme? {
        if (!supported) return null
        return try {
            val base = context.getColor(if (dark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_100)
            val accent = context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            Themes.dynamicFrom(name, dark, base, accent)
        } catch (_: Throwable) {
            null
        }
    }
}
