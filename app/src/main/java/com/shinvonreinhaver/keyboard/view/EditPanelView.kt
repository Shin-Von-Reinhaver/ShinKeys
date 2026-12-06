package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/** Panel "Pengeditan teks": panah kursor, Pilih, Pilih semua, Salin, Tempel, awal/akhir baris, hapus. */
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
    private lateinit var btnSelectAll: TextView
    private lateinit var btnPaste: TextView

    init {
        orientation = VERTICAL
        val t = host.theme
        val pad = context.dpi(4f)
        setPadding(pad, pad, pad, pad)

        // judul
        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val back = TextView(context).apply {
            text = "\u2190"; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(18f).toFloat())
            setOnClickListener { host.close() }
        }
        header.addView(back, LayoutParams(context.dpi(36f), context.dpi(36f)))
        header.addView(TextView(context).apply {
            text = "Pengeditan teks"; textSize = 16f; setTextColor(t.text)
            setPadding(context.dpi(12f), 0, 0, 0)
        })
        addView(header, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(40f)))

        // baris atas (3 bagian tinggi)
        val top = LinearLayout(context).apply { orientation = HORIZONTAL }
        top.addView(cell("\u25C0", true) { host.move(KeyEvent.KEYCODE_DPAD_LEFT, selecting) },
            LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        val mid = LinearLayout(context).apply { orientation = VERTICAL }
        mid.addView(cell("\u25B2", true) { host.move(KeyEvent.KEYCODE_DPAD_UP, selecting) }, vlp())
        btnSelect = cell("Pilih", false) {
            selecting = !selecting
        }
        mid.addView(btnSelect, vlp())
        mid.addView(cell("\u25BC", true) { host.move(KeyEvent.KEYCODE_DPAD_DOWN, selecting) }, vlp())
        top.addView(mid, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        top.addView(cell("\u25B6", true) { host.move(KeyEvent.KEYCODE_DPAD_RIGHT, selecting) },
            LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        val right = LinearLayout(context).apply { orientation = VERTICAL }
        btnSelectAll = cell("Pilih semua", false) { host.selectAll() }
        right.addView(btnSelectAll, vlp())
        btnCopy = cell("Salin", false) { host.copy() }
        right.addView(btnCopy, vlp())
        btnCut = cell("Potong", false) { host.cut() }
        right.addView(btnCut, vlp())
        btnPaste = cell("Tempel", false) { host.paste() }
        right.addView(btnPaste, vlp())
        top.addView(right, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        addView(top, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f))

        // baris bawah
        val bottom = LinearLayout(context).apply { orientation = HORIZONTAL }
        bottom.addView(cell("\u21E4", true) { host.move(KeyEvent.KEYCODE_MOVE_HOME, selecting) },
            LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.5f))
        bottom.addView(cell("\u21E5", true) { host.move(KeyEvent.KEYCODE_MOVE_END, selecting) },
            LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.5f))
        bottom.addView(cell("\u232B", true) { host.backspace() },
            LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        refresh()
    }

    private fun vlp() = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)

    private fun cell(label: String, repeatable: Boolean, action: () -> Unit): TextView {
        val t = host.theme
        val m = context.dpi(3f)
        return TextView(context).apply {
            text = label
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(t.text)
            background = roundedBg(t.key, context.dpi(10f).toFloat())
            val lp = LayoutParams(0, 0, 1f)
            lp.setMargins(m, m, m, m)
            layoutParams = lp
            if (repeatable) {
                setOnTouchListener(RepeatTouchListener {
                    action(); postRefresh()
                })
            } else {
                setOnClickListener { if (isEnabled) { action(); postRefresh() } }
            }
        }
    }

    private fun postRefresh() {
        postDelayed({ refresh() }, 120)
    }

    /** Tombol yang belum bisa dipakai tampil redup, seperti di Gboard. */
    fun refresh() {
        val t = host.theme
        btnSelect.background = roundedBg(if (selecting) t.accent else t.key, context.dpi(10f).toFloat())
        btnSelect.setTextColor(if (selecting) Themes.onColor(t.accent) else t.text)
        val sel = host.hasSelection()
        setEnabledLook(btnCopy, sel)
        setEnabledLook(btnCut, sel)
        setEnabledLook(btnPaste, host.hasClip())
    }

    private fun setEnabledLook(v: TextView, enabled: Boolean) {
        v.isEnabled = enabled
        v.alpha = if (enabled) 1f else 0.45f
    }
}
