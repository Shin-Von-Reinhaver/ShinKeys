package com.shinvonreinhaver.keyboard.view

import android.content.Context
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.KeyboardStyle
import com.shinvonreinhaver.keyboard.layout.Layer
import com.shinvonreinhaver.keyboard.layout.Layout
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.theme.KbTheme

/**
 * Satu-satunya tempat yang mengubah [Prefs] menjadi gaya, tata letak, dan ukuran keyboard.
 * Dipakai bersama oleh layanan keyboard dan pratinjau di layar pengaturan, jadi keduanya selalu sinkron.
 */
object KeyboardSetup {

    fun style(context: Context, prefs: Prefs, theme: KbTheme) = KeyboardStyle(
        theme = theme,
        split = prefs.effectiveSplit(context),
        splitGapPct = prefs.splitGap,
        showHints = prefs.hints,
        keyAlphaPct = prefs.keyAlpha,
        longPressMs = prefs.longPressMs,
        cornerPct = prefs.keyCorner,
        gapHDp = prefs.keyGapH.toFloat(),
        gapVDp = prefs.keyGapV.toFloat(),
        lip = prefs.keyLip,
        popup = prefs.keyPopup,
        fontScale = prefs.fontScale / 100f
    )

    fun layout(prefs: Prefs, layer: Layer, kind: FieldKind, enterIcon: Icon): Layout = when (layer) {
        Layer.LETTERS -> Layouts.letters(kind, prefs.numberRow, enterIcon, prefs.letterLayout)
        Layer.SYMBOLS1 -> Layouts.symbols1(kind, enterIcon)
        Layer.SYMBOLS2 -> Layouts.symbols2(kind, enterIcon)
    }

    fun rows(prefs: Prefs): Int = if (prefs.numberRow) 5 else 4

    /** Tinggi area tombol dalam dp sesuai pengaturan dan tinggi layar saat ini. */
    fun gridHeightDp(context: Context, prefs: Prefs): Float {
        val dm = context.resources.displayMetrics
        val rows = rows(prefs)
        val keyDp = KeyboardMetrics.keyDp(prefs.keyHeight, rows, dm.heightPixels / dm.density)
        return KeyboardMetrics.gridHeightDp(keyDp, rows)
    }

    fun spaceLabel(prefs: Prefs) = if (prefs.lang == "id") "Indonesia" else "English"
}
