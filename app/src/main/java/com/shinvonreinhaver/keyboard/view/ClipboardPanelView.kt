package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.data.ClipboardStore
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/** Riwayat clipboard: ketuk = tempel, tahan = sematkan/lepas sematan. Disimpan hanya di perangkat. */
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
        val clear = PanelUi.button(context, t, "Hapus semua") { store.clearUnpinned(); render() }
        clear.contentDescription = "Hapus semua yang tidak disematkan"
        addView(
            PanelUi.header(context, t, "Clipboard", { host.close() }, clear.also {
                it.layoutParams = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, context.dpi(34f)).apply {
                    setMargins(0, 0, context.dpi(8f), 0)
                }
            }),
            PanelUi.headerLp(context)
        )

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
                text = "Belum ada yang disalin.\nTeks yang kamu salin akan muncul di sini."
                setCappedSp(14f)
                gravity = Gravity.CENTER
                setTextColor(t.hint)
                setPadding(context.dpi(16f), context.dpi(24f), context.dpi(16f), 0)
            }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return
        }
        list.addView(TextView(context).apply {
            text = "Ketuk untuk menempel, tahan untuk menyematkan."
            setCappedSp(12f)
            setTextColor(t.hint)
            setPadding(context.dpi(14f), 0, context.dpi(14f), context.dpi(2f))
        })
        for (item in items) {
            val row = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = PanelUi.keyBg(context, t.key, Themes.mix(t.key, t.accent, 0.4f))
                setPadding(context.dpi(12f), context.dpi(10f), context.dpi(12f), context.dpi(10f))
                minimumHeight = context.dpi(44f)
                isClickable = true
                isFocusable = true
                contentDescription = (if (item.pinned) "Tersemat: " else "") + item.text
                setOnClickListener { host.commitClip(item.text) }
                setOnLongClickListener { store.togglePin(item.text); render(); true }
            }
            if (item.pinned) {
                row.addView(ImageView(context).apply {
                    setImageDrawable(IconDrawable(Icon.PIN, t.accent, context.dpi(16f)))
                    importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LayoutParams(context.dpi(16f), context.dpi(16f)).apply { setMargins(0, 0, context.dpi(8f), 0) })
            }
            row.addView(TextView(context).apply {
                text = item.text
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setCappedSp(15f)
                setTextColor(t.text)
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            list.addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(context.dpi(6f), context.dpi(3f), context.dpi(6f), context.dpi(3f))
            })
        }
    }
}
