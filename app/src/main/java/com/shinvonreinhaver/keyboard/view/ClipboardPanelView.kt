package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.data.ClipboardStore
import com.shinvonreinhaver.keyboard.theme.KbTheme

/** Riwayat clipboard: ketuk = tempel, tahan = sematkan/lepas sematan. */
class ClipboardPanelView(
    context: Context,
    private val host: Host,
    private val store: ClipboardStore
) : LinearLayout(context) {

    interface Host {
        val theme: KbTheme
        fun commitClip(text: String)
        fun close()
    }

    private val list = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        val t = host.theme
        val header = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(context).apply {
            text = "\u2190"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(18f).toFloat())
            setOnClickListener { host.close() }
        }, LayoutParams(context.dpi(36f), context.dpi(36f)).apply { setMargins(context.dpi(4f), 0, 0, 0) })
        header.addView(TextView(context).apply {
            text = "Clipboard (tahan = sematkan)"; textSize = 15f; setTextColor(t.text)
            setPadding(context.dpi(12f), 0, 0, 0)
        }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(TextView(context).apply {
            text = "Hapus"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(10f).toFloat())
            setOnClickListener { store.clearUnpinned(); render() }
        }, LayoutParams(context.dpi(60f), context.dpi(32f)).apply { setMargins(0, 0, context.dpi(6f), 0) })
        addView(header, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(40f)))

        val scroll = ScrollView(context)
        scroll.addView(list)
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        render()
    }

    private fun render() {
        list.removeAllViews()
        val t = host.theme
        val items = store.items()
        if (items.isEmpty()) {
            list.addView(TextView(context).apply {
                text = "Belum ada yang disalin. Teks yang kamu salin akan muncul di sini."
                setTextColor(t.hint); setPadding(context.dpi(14f), context.dpi(14f), context.dpi(14f), 0)
            })
            return
        }
        for (item in items) {
            list.addView(TextView(context).apply {
                text = (if (item.pinned) "\uD83D\uDCCC " else "") + item.text
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                textSize = 15f
                setTextColor(t.text)
                background = roundedBg(t.key, context.dpi(10f).toFloat())
                setPadding(context.dpi(12f), context.dpi(10f), context.dpi(12f), context.dpi(10f))
                setOnClickListener { host.commitClip(item.text) }
                setOnLongClickListener { store.togglePin(item.text); render(); true }
            }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(context.dpi(6f), context.dpi(3f), context.dpi(6f), context.dpi(3f))
            })
        }
    }
}
