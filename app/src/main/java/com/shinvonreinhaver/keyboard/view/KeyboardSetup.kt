package com.shinvonreinhaver.keyboard.view

import android.content.Context
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.KeyboardStyle
import com.shinvonreinhaver.keyboard.layout.Layer
import com.shinvonreinhaver.keyboard.layout.Layout
import com.shinvonreinhaver.keyboard.layout.LayoutExtras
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
        accents = prefs.accents,
        quickPeriod = prefs.quickPeriod,
        spaceCursor = prefs.spaceCursor,
        swipeDelete = prefs.swipeDelete,
        swipeSensitive = prefs.swipeSensitive,
        fontScale = prefs.fontScale / 100f * (if (prefs.bigText) 1.2f else 1f)
    )

    fun extras(prefs: Prefs) = LayoutExtras(prefs.arrowKeys, prefs.extendedLayout, prefs.emojiKey, prefs.langPlace, prefs.emojiPlace)

    fun layout(prefs: Prefs, layer: Layer, kind: FieldKind, enterIcon: Icon): Layout = when (layer) {
        Layer.LETTERS -> Layouts.letters(kind, prefs.numberRow, enterIcon, prefs.letterLayout, extras(prefs))
        Layer.SYMBOLS1 -> Layouts.symbols1(kind, enterIcon, extras(prefs))
        Layer.SYMBOLS2 -> Layouts.symbols2(kind, enterIcon, extras(prefs))
    }

    /** Jumlah baris efektif (baris panah dihitung lebih pendek). */
    fun rows(prefs: Prefs): Float =
        (if (prefs.numberRow) 5f else 4f) + (if (prefs.arrowKeys) KeyboardMetrics.ARROW_ROW_FACTOR else 0f)

    fun chromeDp(prefs: Prefs): Float = KeyboardMetrics.chromeDp(prefs.showToolbar, prefs.showSuggestBar)

    /** Tinggi area tombol dalam dp sesuai pengaturan dan tinggi layar saat ini. */
    fun gridHeightDp(context: Context, prefs: Prefs): Float {
        val dm = context.resources.displayMetrics
        val rows = rows(prefs)
        val keyDp = KeyboardMetrics.keyDp(prefs.keyHeight, rows, dm.heightPixels / dm.density, chromeDp(prefs))
        return KeyboardMetrics.gridHeightDp(keyDp, rows)
    }

    fun spaceLabel(prefs: Prefs) = if (prefs.lang == "id") "Indonesia" else "English"
}
