package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/** Panel "Pengeditan teks": panah kursor, Pilih, Pilih semua, Salin, Potong, Tempel, awal/akhir baris, hapus. */
class EditPanelView(context: Context, private val host: Host) : LinearLayout(context) {

    interface Host {
        val theme: KbTheme
        fun move(code: Int, select: Boolean)
        fun backspace()
        fun selectAll()
        fun copy()
        fun cut()
        fun paste()
        fun hasSelection(): Boolean
        fun hasClip(): Boolean
        fun close()
    }

    private var selecting = false
    private lateinit var btnSelect: TextView
    private lateinit var btnCopy: TextView
    private lateinit var btnCut: TextView
    private lateinit var btnPaste: TextView

    init {
        orientation = VERTICAL
        val t = host.theme
        val pad = context.dpi(4f)
        setPadding(pad, 0, pad, pad)

        addView(PanelUi.header(context, t, "Pengeditan teks", { host.close() }), PanelUi.headerLp(context))

        // baris atas: panah kiri | atas/Pilih/bawah | panah kanan | aksi clipboard
        val top = LinearLayout(context).apply { orientation = HORIZONTAL }
        top.addView(arrow(Icon.ARROW_LEFT, "Kursor ke kiri", KeyEvent.KEYCODE_DPAD_LEFT), cellLp(1f))

        val mid = LinearLayout(context).apply { orientation = VERTICAL }
        mid.addView(arrow(Icon.ARROW_UP, "Kursor ke atas", KeyEvent.KEYCODE_DPAD_UP), cellLp(1f, vertical = true))
        btnSelect = PanelUi.button(context, t, "Pilih") { selecting = !selecting; refresh() }
        btnSelect.contentDescription = "Mode memilih teks"
        mid.addView(btnSelect, cellLp(1f, vertical = true))
        mid.addView(arrow(Icon.ARROW_DOWN, "Kursor ke bawah", KeyEvent.KEYCODE_DPAD_DOWN), cellLp(1f, vertical = true))
        top.addView(mid, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        top.addView(arrow(Icon.ARROW_RIGHT, "Kursor ke kanan", KeyEvent.KEYCODE_DPAD_RIGHT), cellLp(1f))

        val right = LinearLayout(context).apply { orientation = VERTICAL }
        right.addView(PanelUi.button(context, t, "Pilih semua") { host.selectAll(); postRefresh() }, cellLp(1f, vertical = true))
        btnCopy = PanelUi.button(context, t, "Salin") { host.copy(); postRefresh() }
        right.addView(btnCopy, cellLp(1f, vertical = true))
        btnCut = PanelUi.button(context, t, "Potong") { host.cut(); postRefresh() }
        right.addView(btnCut, cellLp(1f, vertical = true))
        btnPaste = PanelUi.button(context, t, "Tempel") { host.paste(); postRefresh() }
        right.addView(btnPaste, cellLp(1f, vertical = true))
        top.addView(right, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f))
        addView(top, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3.2f))

        // baris bawah
        val bottom = LinearLayout(context).apply { orientation = HORIZONTAL }
        bottom.addView(arrow(Icon.HOME, "Ke awal baris", KeyEvent.KEYCODE_MOVE_HOME), cellLp(1.5f))
        bottom.addView(arrow(Icon.END, "Ke akhir baris", KeyEvent.KEYCODE_MOVE_END), cellLp(1.5f))
        val del = PanelUi.iconCell(context, t, Icon.BACKSPACE, "Hapus", special = true)
        del.setOnTouchListener(RepeatTouchListener { host.backspace(); postRefresh() })
        bottom.addView(del, cellLp(1f))
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        refresh()
    }

    private fun arrow(icon: Icon, desc: String, code: Int): IconView {
        val v = PanelUi.iconCell(context, host.theme, icon, desc)
        v.setOnTouchListener(RepeatTouchListener { host.move(code, selecting); postRefresh() })
        return v
    }

    private fun cellLp(weight: Float, vertical: Boolean = false): LayoutParams {
        val m = context.dpi(3f)
        val lp = if (vertical) LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, weight)
        else LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
        lp.setMargins(m, m, m, m)
        return lp
    }

    private fun postRefresh() {
        postDelayed({ if (isAttachedToWindow) refresh() }, 120)
    }

    /** Tombol yang belum bisa dipakai tampil redup dan tidak merespons. */
    fun refresh() {
        val t = host.theme
        val acc = selecting
        btnSelect.background = PanelUi.keyBg(context, if (acc) t.accent else t.key, Themes.mix(if (acc) t.accent else t.key, t.accent, 0.5f))
        btnSelect.setTextColor(if (acc) Themes.onColor(t.accent) else t.text)
        val sel = host.hasSelection()
        setEnabledLook(btnCopy, sel)
        setEnabledLook(btnCut, sel)
        setEnabledLook(btnPaste, host.hasClip())
    }

    private fun setEnabledLook(v: View, enabled: Boolean) {
        v.isEnabled = enabled
        v.isClickable = enabled
        v.alpha = if (enabled) 1f else 0.4f
    }
}
