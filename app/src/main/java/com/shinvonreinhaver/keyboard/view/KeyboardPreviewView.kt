package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.widget.FrameLayout
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.Layer
import com.shinvonreinhaver.keyboard.theme.BackgroundDrawable
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Pratinjau keyboard di layar pengaturan. Memakai [KeyboardSetup] dan [KeyboardView] yang sama dengan
 * keyboard asli, jadi yang terlihat di sini sama dengan yang tampil saat mengetik. Boleh disentuh untuk
 * merasakan bentuk tombol; tidak mengetik apa pun.
 */
class KeyboardPreviewView(context: Context) : FrameLayout(context) {
    private val keyboard = KeyboardView(context)
    private var lastPrefs: Prefs? = null
    private var appliedWidth = -1

    init {
        addView(keyboard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        addOnLayoutChangeListener { _, l, _, r, _, ol, _, or, _ ->
            if (r - l != or - ol) lastPrefs?.let { show(it) }
        }
    }

    /** Gambar ulang sesuai [prefs] saat ini. Dipanggil setiap pengaturan berubah. */
    fun show(prefs: Prefs) {
        lastPrefs = prefs
        val theme = Themes.resolve(prefs, context)
        background = BackgroundDrawable(theme.bg, Themes.loadBackground(context, prefs), prefs.bgDim, theme.bgEnd, prefs.bgOpacity)

        val h = context.dpi(KeyboardSetup.gridHeightDp(context, prefs))
        val lp = layoutParams
        if (lp != null && lp.height != h) {
            lp.height = h
            layoutParams = lp
        }

        val total = if (width > 0) width else context.resources.displayMetrics.widthPixels
        val (left, right) = KeyboardMetrics.horizontalInsets(total, prefs.kbWidthPct, prefs.kbAlign)
        val klp = keyboard.layoutParams as LayoutParams
        if (klp.leftMargin != left || klp.rightMargin != right) {
            klp.setMargins(left, 0, right, 0)
            keyboard.layoutParams = klp
        }
        appliedWidth = total

        keyboard.configure(
            KeyboardSetup.layout(prefs, Layer.LETTERS, FieldKind.NORMAL, Icon.ENTER),
            KeyboardSetup.style(context, prefs, theme),
            true, 0, KeyboardSetup.spaceLabel(prefs)
        )
    }
}
