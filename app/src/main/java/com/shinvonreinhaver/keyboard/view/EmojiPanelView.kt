package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Panel emoji. Emoji di sini adalah ISI yang dimasukkan pengguna; seluruh ikon dan tab antarmuka
 * memakai ikon custom atau teks, bukan emoji.
 */
class EmojiPanelView(context: Context, private val host: Host) : LinearLayout(context) {

    interface Host {
        val theme: KbTheme
        fun commitEmoji(emoji: String)
        fun backspace()
        fun recentEmoji(): List<String>
        fun close()
    }

    private val body = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context)
    private val tabViews = ArrayList<View2>()
    private var perRow = 8

    private class View2(val view: TextView, val items: () -> List<String>)

    init {
        orientation = VERTICAL
        val t = host.theme

        val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val abc = PanelUi.button(context, t, "ABC") { host.close() }
        abc.contentDescription = "Kembali ke keyboard huruf"
        bar.addView(abc, LayoutParams(context.dpi(52f), context.dpi(36f)).apply { setMargins(context.dpi(4f), 0, context.dpi(4f), 0) })

        val tabs = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        tabs.addView(iconTab(Icon.CLOCK, "Emoji terbaru") { host.recentEmoji() })
        for ((name, items) in EmojiData.categories) tabs.addView(textTab(name) { items })
        val tabScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(tabs) }
        bar.addView(tabScroll, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val del = PanelUi.iconCell(context, t, Icon.BACKSPACE, "Hapus", special = true)
        del.setOnTouchListener(RepeatTouchListener { host.backspace() })
        bar.addView(del, LayoutParams(context.dpi(52f), context.dpi(36f)).apply { setMargins(context.dpi(4f), 0, context.dpi(4f), 0) })

        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(42f)))
        scroll.addView(body)
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val recent = host.recentEmoji()
        if (recent.isNotEmpty()) select(0) else select(1)
    }

    private fun tabLp() = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, context.dpi(34f)).apply {
        setMargins(context.dpi(2f), 0, context.dpi(2f), 0)
    }

    private fun textTab(name: String, items: () -> List<String>): TextView {
        val v = TextView(context).apply {
            text = name
            setCappedSp(13f)
            gravity = Gravity.CENTER
            setPadding(context.dpi(12f), 0, context.dpi(12f), 0)
            contentDescription = "Kategori $name"
            isClickable = true
        }
        val idx = tabViews.size
        v.setOnClickListener { select(idx) }
        tabViews += View2(v, items)
        v.layoutParams = tabLp()
        return v
    }

    private fun iconTab(icon: Icon, desc: String, items: () -> List<String>): TextView {
        val v = TextView(context).apply {
            gravity = Gravity.CENTER
            setPadding(context.dpi(12f), 0, context.dpi(12f), 0)
            contentDescription = desc
            isClickable = true
            setCompoundDrawablesRelativeWithIntrinsicBounds(IconDrawable(icon, host.theme.text, context.dpi(18f)), null, null, null)
        }
        val idx = tabViews.size
        v.setOnClickListener { select(idx) }
        tabViews += View2(v, items)
        v.layoutParams = tabLp()
        return v
    }

    private fun select(index: Int) {
        val t = host.theme
        tabViews.forEachIndexed { i, tv ->
            val on = i == index
            tv.view.setTextColor(if (on) Themes.onColor(t.accent) else t.text)
            tv.view.background = roundedBg(if (on) t.accent else 0, PanelUi.radius(context))
            // ikon tab terbaru mengikuti warna terpilih
            if (tv.view.text.isNullOrEmpty()) {
                tv.view.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    IconDrawable(Icon.CLOCK, if (on) Themes.onColor(t.accent) else t.text, context.dpi(18f)), null, null, null
                )
            }
        }
        showList(tabViews[index].items())
    }

    private fun showList(items: List<String>) {
        body.removeAllViews()
        scroll.scrollTo(0, 0)
        if (items.isEmpty()) {
            body.addView(TextView(context).apply {
                text = "Belum ada emoji terbaru"
                setTextColor(host.theme.hint)
                setPadding(context.dpi(12f), context.dpi(12f), 0, 0)
            })
            return
        }
        val width = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        perRow = (width / 42f).toInt().coerceIn(6, 12)   // menyesuaikan lebar layar/orientasi
        items.chunked(perRow).forEach { chunk ->
            val row = LinearLayout(context)
            for (e in chunk) {
                row.addView(TextView(context).apply {
                    text = e
                    textSize = 24f
                    gravity = Gravity.CENTER
                    contentDescription = e
                    background = PanelUi.transparentPressBg(context, host.theme)
                    isClickable = true
                    setOnClickListener { host.commitEmoji(e) }
                }, LayoutParams(0, context.dpi(44f), 1f))
            }
            repeat(perRow - chunk.size) { row.addView(TextView(context), LayoutParams(0, context.dpi(44f), 1f)) }
            body.addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }
}
