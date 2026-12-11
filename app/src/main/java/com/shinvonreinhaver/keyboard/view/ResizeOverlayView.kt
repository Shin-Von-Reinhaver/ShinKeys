package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.theme.KbTheme
import kotlin.math.roundToInt

/**
 * Mode "Ubah ukuran" yang tampil di atas keyboard aktif (seperti Gboard): tarik pegangan di atas untuk tinggi,
 * tombol untuk lebar dan posisi kiri/tengah/kanan. Setiap perubahan ditulis ke [Prefs] sehingga keyboard di
 * belakang overlay langsung berubah saat itu juga.
 */
class ResizeOverlayView(
    context: Context,
    private val host: Host,
    private val prefs: Prefs
) : FrameLayout(context) {

    interface Host {
        val theme: KbTheme
        /** Jumlah baris tombol yang sedang tampil (4 atau 5 dengan baris angka). */
        fun gridRows(): Float
        fun close()
    }

    private val density = resources.displayMetrics.density
    private var startRawY = 0f
    private var startKey = 0
    private var subscription: Prefs.Subscription? = null

    private lateinit var widthLabel: TextView
    private val alignButtons = ArrayList<TextView>()

    /** Pegangan tarik: pil di tengah dengan tulisan petunjuk. */
    private inner class Handle : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun onDraw(canvas: Canvas) {
            val t = host.theme
            p.color = t.accent
            val w = 56f * density
            val h = 5f * density
            r.set(width / 2f - w / 2f, 7f * density, width / 2f + w / 2f, 7f * density + h)
            canvas.drawRoundRect(r, h / 2f, h / 2f, p)
            p.color = t.text
            p.textAlign = Paint.Align.CENTER
            p.textSize = 12f * density * minOf(resources.configuration.fontScale, 1.3f)
            canvas.drawText("Tarik ke atas atau bawah untuk tinggi", width / 2f, 7f * density + h + 15f * density, p)
        }
    }

    init {
        isClickable = true                      // menelan sentuhan agar tombol di bawah tidak ikut tertekan
        val t = host.theme
        setBackgroundColor(withAlpha(t.bg, 170))

        val handle = Handle().apply {
            contentDescription = "Pegangan tinggi keyboard. Geser ke atas untuk menambah, ke bawah untuk mengurangi."
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startRawY = e.rawY
                        startKey = prefs.keyHeight
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        // keyboard menempel di bawah layar, jadi tepi atasnya mengikuti jari; hitung dari posisi awal
                        val rows = host.gridRows().coerceAtLeast(1f)
                        val deltaDp = (startRawY - e.rawY) / density
                        val next = (startKey + deltaDp / rows).roundToInt()
                            .coerceIn(KeyboardMetrics.KEY_HEIGHT_MIN, KeyboardMetrics.KEY_HEIGHT_MAX)
                        if (next != prefs.keyHeight) prefs.keyHeight = next
                    }
                }
                true
            }
        }
        addView(handle, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(38f), Gravity.TOP))

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(withAlpha(t.key, 238), context.dpi(14f).toFloat())
            setPadding(context.dpi(8f), context.dpi(6f), context.dpi(8f), context.dpi(6f))
        }
        // baris 1: posisi
        val alignRow = LinearLayout(context)
        listOf("Kiri", "Tengah", "Kanan").forEachIndexed { i, name ->
            val b = PanelUi.button(context, t, name) { prefs.kbAlign = i }
            b.contentDescription = "Posisi keyboard $name"
            alignButtons += b
            alignRow.addView(b, cell(1f))
        }
        card.addView(alignRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(36f)))

        // baris 2: lebar - / + , setel ulang, selesai
        val row2 = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val minus = PanelUi.button(context, t, "\u2212") {}
        minus.contentDescription = "Kurangi lebar"
        minus.setOnTouchListener(RepeatTouchListener { prefs.kbWidthPct = prefs.kbWidthPct - 2 })
        widthLabel = TextView(context).apply {
            setCappedSp(13f)
            gravity = Gravity.CENTER
            setTextColor(t.text)
            maxLines = 1
        }
        val plus = PanelUi.button(context, t, "+") {}
        plus.contentDescription = "Tambah lebar"
        plus.setOnTouchListener(RepeatTouchListener { prefs.kbWidthPct = prefs.kbWidthPct + 2 })
        val reset = PanelUi.button(context, t, "Setel ulang") { prefs.resetSize() }
        reset.contentDescription = "Setel ulang ukuran keyboard"
        val done = PanelUi.button(context, t, "Selesai", primary = true) { host.close() }
        row2.addView(minus, cell(0.8f))
        row2.addView(widthLabel, cell(1.4f))
        row2.addView(plus, cell(0.8f))
        row2.addView(reset, cell(1.5f))
        row2.addView(done, cell(1.3f))
        card.addView(row2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dpi(36f)))

        addView(card, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins(context.dpi(6f), 0, context.dpi(6f), context.dpi(6f))
        })
        refresh()
    }

    private fun cell(weight: Float) = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight).apply {
        setMargins(context.dpi(2f), context.dpi(2f), context.dpi(2f), context.dpi(2f))
    }

    /** Selaraskan label lebar dan penanda posisi dengan nilai pengaturan terkini. */
    private fun refresh() {
        val t = host.theme
        widthLabel.text = "Lebar ${prefs.kbWidthPct}%"
        alignButtons.forEachIndexed { i, b ->
            val on = i == prefs.kbAlign
            val base = if (on) t.accent else t.keySpecial
            b.background = PanelUi.keyBg(context, base, com.shinvonreinhaver.keyboard.theme.Themes.mix(base, t.accent, 0.5f))
            b.setTextColor(if (on) com.shinvonreinhaver.keyboard.theme.Themes.onColor(t.accent) else t.text)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        subscription?.close()
        subscription = prefs.observe { post { if (isAttachedToWindow) refresh() } }
        refresh()
    }

    override fun onDetachedFromWindow() {
        subscription?.close()
        subscription = null
        super.onDetachedFromWindow()
    }
}
