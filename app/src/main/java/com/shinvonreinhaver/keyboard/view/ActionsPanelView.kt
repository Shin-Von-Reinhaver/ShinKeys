package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme

/** Panel "Semua aksi" (tombol ... di toolbar): seluruh aksi, termasuk yang disembunyikan dari toolbar. */
class ActionsPanelView(
    context: Context,
    private val host: Host,
    entries: List<Entry>
) : LinearLayout(context) {

    interface Host {
        val theme: KbTheme
        fun close()
    }

    class Entry(val icon: Icon, val label: String, val action: () -> Unit)

    init {
        orientation = VERTICAL
        val t = host.theme
        val pad = context.dpi(4f)
        setPadding(pad, 0, pad, pad)
        addView(PanelUi.header(context, t, "Semua aksi", { host.close() }), PanelUi.headerLp(context))

        val grid = LinearLayout(context).apply { orientation = VERTICAL }
        val perRow = 4
        for (chunk in entries.chunked(perRow)) {
            val line = LinearLayout(context)
            for (e in chunk) {
                val cell = LinearLayout(context).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER
                    isClickable = true
                    isFocusable = true
                    contentDescription = e.label
                    background = PanelUi.keyBg(context, t.key, withAlpha(t.text, 40))
                    setOnClickListener { e.action() }
                }
                cell.addView(IconView(context).apply {
                    icon = e.icon
                    tint = t.text
                    iconDp = 22f
                }, LayoutParams(context.dpi(28f), context.dpi(28f)))
                cell.addView(TextView(context).apply {
                    text = e.label
                    setCappedSp(11f)
                    setTextColor(t.text)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                line.addView(cell, LayoutParams(0, context.dpi(60f), 1f).apply {
                    setMargins(context.dpi(3f), context.dpi(3f), context.dpi(3f), context.dpi(3f))
                })
            }
            repeat(perRow - chunk.size) {
                line.addView(android.view.View(context), LayoutParams(0, 1, 1f).apply {
                    setMargins(context.dpi(3f), 0, context.dpi(3f), 0)
                })
            }
            grid.addView(line)
        }
        addView(ScrollView(context).apply { addView(grid) }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
    }
}
