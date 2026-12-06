package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.theme.KbTheme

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
    private val perRow = 8

    init {
        orientation = VERTICAL
        val t = host.theme

        val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val abc = TextView(context).apply {
            text = "ABC"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(10f).toFloat())
            setOnClickListener { host.close() }
        }
        bar.addView(abc, LayoutParams(context.dpi(52f), context.dpi(34f)).apply { setMargins(context.dpi(4f), 0, context.dpi(4f), 0) })

        val tabs = LinearLayout(context)
        tabs.addView(tab("\uD83D\uDD58") { showList(host.recentEmoji()) })
        for ((icon, items) in EmojiData.categories) tabs.addView(tab(icon) { showList(items) })
        val tabScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(tabs) }
        bar.addView(tabScroll, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val del = TextView(context).apply {
            text = "\u232B"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(t.text)
            background = roundedBg(t.keySpecial, context.dpi(10f).toFloat())
            setOnTouchListener(RepeatTouchListener { host.backspace() })
        }
        bar.addView(del, LayoutParams(context.dpi(52f), context.dpi(34f)).apply { setMargins(context.dpi(4f), 0, context.dpi(4f), 0) })

        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(42f)))
        scroll.addView(body)
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val recent = host.recentEmoji()
        showList(if (recent.isNotEmpty()) recent else EmojiData.categories[0].second)
    }

    private fun tab(icon: String, onTap: () -> Unit) = TextView(context).apply {
        text = icon; textSize = 20f; gravity = Gravity.CENTER
        setPadding(context.dpi(10f), 0, context.dpi(10f), 0)
        setOnClickListener { onTap() }
    }

    private fun showList(items: List<String>) {
        body.removeAllViews()
        scroll.scrollTo(0, 0)
        if (items.isEmpty()) {
            body.addView(TextView(context).apply {
                text = "Belum ada emoji terbaru"; setTextColor(host.theme.hint); setPadding(context.dpi(12f), context.dpi(12f), 0, 0)
            })
            return
        }
        items.chunked(perRow).forEach { chunk ->
            val row = LinearLayout(context)
            for (e in chunk) {
                row.addView(TextView(context).apply {
                    text = e; textSize = 24f; gravity = Gravity.CENTER
                    setOnClickListener { host.commitEmoji(e) }
                }, LayoutParams(0, context.dpi(44f), 1f))
            }
            repeat(perRow - chunk.size) { row.addView(TextView(context), LayoutParams(0, context.dpi(44f), 1f)) }
            body.addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }
}
