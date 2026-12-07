package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Komponen UI bersama untuk semua panel (edit teks, clipboard, emoji, terjemahan) supaya sudut, jarak,
 * ukuran sentuh, dan warna konsisten dengan keyboard utama.
 */
object PanelUi {
    const val RADIUS_DP = 10f
    const val HEADER_DP = 44f

    fun radius(c: Context) = c.dpi(RADIUS_DP).toFloat()

    /** Latar tombol dengan keadaan normal/ditekan. */
    fun keyBg(c: Context, normal: Int, pressed: Int, rad: Float = radius(c)): StateListDrawable =
        StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), roundedBg(pressed, rad))
            addState(intArrayOf(), roundedBg(normal, rad))
        }

    fun transparentPressBg(c: Context, theme: KbTheme, rad: Float = radius(c)): StateListDrawable =
        StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), roundedBg(withAlpha(theme.text, 30), rad))
            addState(intArrayOf(), ColorDrawable(0))
        }

    /** Tombol teks: [primary] memakai warna aksen. Tinggi sentuh disediakan pemanggil (disarankan >= 40dp). */
    fun button(c: Context, theme: KbTheme, label: String, primary: Boolean = false, onClick: () -> Unit): TextView =
        TextView(c).apply {
            text = label
            setCappedSp(14f)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            val base = if (primary) theme.accent else theme.key
            setTextColor(if (primary) Themes.onColor(theme.accent) else theme.text)
            background = keyBg(c, base, Themes.mix(base, theme.accent, 0.5f))
            setPadding(c.dpi(10f), 0, c.dpi(10f), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    /** Sel ikon pada latar tombol, untuk panah dan aksi kursor. */
    fun iconCell(c: Context, theme: KbTheme, icon: Icon, desc: String, special: Boolean = false): IconView =
        IconView(c).apply {
            this.icon = icon
            tint = theme.text
            pressedColor = 0
            iconDp = 24f
            contentDescription = desc
            val base = if (special) theme.keySpecial else theme.key
            background = keyBg(c, base, Themes.mix(base, theme.accent, 0.5f))
        }

    /** Judul panel: tombol kembali 44dp, judul, dan (opsional) satu aksi di kanan. */
    fun header(c: Context, theme: KbTheme, title: String, onBack: () -> Unit, trailing: View? = null): LinearLayout =
        LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(IconView(c).apply {
                icon = Icon.BACK
                tint = theme.text
                pressedColor = withAlpha(theme.text, 30)
                contentDescription = "Kembali ke keyboard"
                setOnClickListener { onBack() }
            }, LinearLayout.LayoutParams(c.dpi(HEADER_DP), c.dpi(HEADER_DP)))
            addView(TextView(c).apply {
                text = title
                setCappedSp(16f)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(theme.text)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (trailing != null) addView(trailing)
        }

    fun headerLp(c: Context) = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, c.dpi(HEADER_DP))
}
