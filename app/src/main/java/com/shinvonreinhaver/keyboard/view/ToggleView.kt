package com.shinvonreinhaver.keyboard.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import com.shinvonreinhaver.keyboard.theme.Themes

/**
 * Saklar gaya Material 3: lintasan bulat, kenop 24dp berisi ikon centang (aktif) atau silang (nonaktif).
 * Mengubah [checked] lewat kode langsung menyetel tampilan tanpa memanggil [onToggle];
 * hanya sentuhan pengguna ([toggle]) yang memanggilnya. Semua warna harus opak.
 */
class ToggleView(context: Context) : View(context) {
    private val d = context.resources.displayMetrics.density
    private val painter = IconPainter()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var frac = 0f
    private var state = false
    private var animator: ValueAnimator? = null

    var trackOn: Int = 0xFFAEC6FF.toInt()
    var thumbOn: Int = 0xFF1E2A44.toInt()
    var iconOn: Int = 0xFFAEC6FF.toInt()
    var trackOff: Int = 0xFF2A2A2A.toInt()
    var outlineOff: Int = 0xFFA9AFB6.toInt()
    var thumbOff: Int = 0xFFA9AFB6.toInt()
    var iconOff: Int = 0xFF1C2024.toInt()

    var onToggle: ((Boolean) -> Unit)? = null

    var checked: Boolean
        get() = state
        set(v) {
            state = v
            animator?.cancel()
            frac = if (v) 1f else 0f
            invalidate()
        }

    init {
        isClickable = true
        isFocusable = true
        setOnClickListener { toggle() }
    }

    /** Balik status dengan animasi singkat lalu beri tahu pendengar. */
    fun toggle() {
        if (!isEnabled) return
        state = !state
        animator?.cancel()
        animator = ValueAnimator.ofFloat(frac, if (state) 1f else 0f).apply {
            duration = 150
            addUpdateListener { frac = it.animatedValue as Float; invalidate() }
            start()
        }
        onToggle?.invoke(state)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension((52 * d).toInt(), (32 * d).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        paint.style = Paint.Style.FILL
        paint.color = Themes.mix(trackOff, trackOn, frac)
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, r, r, paint)
        if (frac < 1f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * d
            paint.color = (outlineOff and 0x00FFFFFF) or ((255 * (1f - frac)).toInt() shl 24)
            rect.set(d, d, w - d, h - d)
            canvas.drawRoundRect(rect, r - d, r - d, paint)
        }
        val cx = r + frac * (w - 2f * r)
        paint.style = Paint.Style.FILL
        paint.color = Themes.mix(thumbOff, thumbOn, frac)
        canvas.drawCircle(cx, h / 2f, 12f * d, paint)
        painter.draw(canvas, if (frac >= 0.5f) Icon.CHECK else Icon.CLOSE, cx, h / 2f, 16f * d, Themes.mix(iconOff, iconOn, frac))
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.Switch"
        info.isCheckable = true
        info.isChecked = state
    }
}
