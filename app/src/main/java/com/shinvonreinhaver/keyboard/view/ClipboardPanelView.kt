package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.shinvonreinhaver.keyboard.data.ClipItem
import com.shinvonreinhaver.keyboard.data.ClipboardStore
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Riwayat clipboard: ketuk = tempel; tombol di tiap baris untuk menyematkan, melihat selengkapnya, dan menghapus satu klip.
 * Tahan baris juga menyematkan. "Hapus semua" meminta konfirmasi (ketuk dua kali) dan tidak menghapus klip tersemat.
 * Disimpan hanya di perangkat; teks yang sangat panjang hanya ditampilkan sebagian supaya panel tetap ringan.
 */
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
    private val expanded = HashSet<String>()
    private var confirmClear = false
    private lateinit var clearBtn: TextView

    init {
        orientation = VERTICAL
        val t = host.theme
        clearBtn = PanelUi.button(context, t, CLEAR_LABEL) { onClearTapped() }
        clearBtn.contentDescription = "Hapus semua yang tidak disematkan"
        addView(
            PanelUi.header(context, t, "Clipboard", { host.close() }, clearBtn.also {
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

    private fun onClearTapped() {
        if (!confirmClear) {
            confirmClear = true
            clearBtn.text = CONFIRM_LABEL
            return
        }
        confirmClear = false
        clearBtn.text = CLEAR_LABEL
        store.clearUnpinned()
        render()
    }

    private fun resetConfirm() {
        if (confirmClear) {
            confirmClear = false
            clearBtn.text = CLEAR_LABEL
        }
    }

    private fun render() {
        list.removeAllViews()
        val t = host.theme
        val items = store.items()
        expanded.retainAll(items.map { it.text }.toSet())
        if (items.isEmpty()) {
            list.addView(TextView(context).apply {
                text = "Belum ada yang disalin.\nSalin teks di aplikasi mana pun, lalu muncul di sini. Klip hanya disimpan di perangkat ini."
                setCappedSp(14f)
                gravity = Gravity.CENTER
                setTextColor(t.hint)
                setPadding(context.dpi(16f), context.dpi(24f), context.dpi(16f), 0)
            }, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return
        }
        val pinned = items.filter { it.pinned }
        val recent = items.filter { !it.pinned }
        if (pinned.isNotEmpty()) {
            section("Disematkan")
            pinned.forEach { addRow(it) }
        }
        if (recent.isNotEmpty()) {
            section(if (pinned.isNotEmpty()) "Terbaru" else "Terbaru (ketuk untuk menempel)")
            recent.forEach { addRow(it) }
        }
    }

    private fun section(title: String) {
        list.addView(TextView(context).apply {
            text = title
            setCappedSp(12f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(host.theme.hint)
            setPadding(context.dpi(14f), context.dpi(6f), context.dpi(14f), context.dpi(2f))
        })
    }

    private fun iconButton(icon: Icon, desc: String, tint: Int, onClick: () -> Unit) = IconView(context).apply {
        this.icon = icon
        this.tint = tint
        iconDp = 18f
        pressedColor = withAlpha(host.theme.text, 30)
        contentDescription = desc
        setOnClickListener { resetConfirm(); onClick() }
    }

    private fun addRow(item: ClipItem) {
        val t = host.theme
        val full = item.text
        val isLong = full.length > PREVIEW_CHARS || full.count { it == '\n' } >= 2
        val open = full in expanded
        val shown = full.take(if (open) EXPANDED_CHARS else PREVIEW_CHARS) + if (full.length > (if (open) EXPANDED_CHARS else PREVIEW_CHARS)) "…" else ""
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = PanelUi.keyBg(context, t.key, Themes.mix(t.key, t.accent, 0.4f))
            setPadding(context.dpi(12f), context.dpi(4f), context.dpi(4f), context.dpi(4f))
            minimumHeight = context.dpi(44f)
            isClickable = true
            isFocusable = true
            contentDescription = (if (item.pinned) "Tersemat: " else "") + full.take(PREVIEW_CHARS)
            setOnClickListener { resetConfirm(); host.commitClip(full) }
            setOnLongClickListener { resetConfirm(); store.togglePin(full); render(); true }
        }
        row.addView(TextView(context).apply {
            text = shown
            maxLines = if (open) 10 else 2
            ellipsize = TextUtils.TruncateAt.END
            setCappedSp(15f)
            setTextColor(t.text)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            setPadding(0, context.dpi(6f), context.dpi(6f), context.dpi(6f))
        }, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val size = context.dpi(36f)
        if (isLong) {
            row.addView(iconButton(if (open) Icon.ARROW_UP else Icon.ARROW_DOWN,
                if (open) "Ringkas klip" else "Lihat klip selengkapnya", t.hint) {
                if (open) expanded.remove(full) else expanded.add(full)
                render()
            }, LayoutParams(size, size))
        }
        row.addView(iconButton(Icon.PIN, if (item.pinned) "Lepas sematan" else "Sematkan klip",
            if (item.pinned) t.accent else t.hint) { store.togglePin(full); render() }, LayoutParams(size, size))
        row.addView(iconButton(Icon.CLOSE, "Hapus klip ini", t.hint) { store.remove(full); render() }, LayoutParams(size, size))
        list.addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(context.dpi(6f), context.dpi(3f), context.dpi(6f), context.dpi(3f))
        })
    }

    private companion object {
        const val CLEAR_LABEL = "Hapus semua"
        const val CONFIRM_LABEL = "Yakin hapus?"
        const val PREVIEW_CHARS = 120
        const val EXPANDED_CHARS = 1200
    }
}
