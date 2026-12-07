package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

fun Context.dpi(v: Float): Int = (v * resources.displayMetrics.density).toInt()

fun roundedBg(color: Int, radiusPx: Float): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx
    }

/** Ketuk = jalankan sekali; tahan = ulang cepat (untuk panah kursor dan hapus). */
class RepeatTouchListener(private val action: () -> Unit) : View.OnTouchListener {
    private val handler = Handler(Looper.getMainLooper())
    private var active: Runnable? = null

    override fun onTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.isPressed = true
                action()
                val r = object : Runnable {
                    override fun run() {
                        action()
                        handler.postDelayed(this, 60)
                    }
                }
                active = r
                handler.postDelayed(r, 400)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.isPressed = false
                active?.let { handler.removeCallbacks(it) }
                active = null
            }
        }
        return true
    }
}

/** Ukuran teks sp untuk chrome keyboard; pembesaran font sistem dibatasi 1,3x agar bar dan tombol tidak terpotong. */
fun Context.spCapped(v: Float): Float {
    val dm = resources.displayMetrics
    return v * dm.density * minOf(resources.configuration.fontScale, 1.3f)
}

fun android.widget.TextView.setCappedSp(v: Float) = setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, context.spCapped(v))

/** Warna dengan alfa 0..255. */
fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

/** Warna dengan alfa dalam persen 0..100. */
fun withAlphaPct(color: Int, pct: Int): Int = withAlpha(color, pct.coerceIn(0, 100) * 255 / 100)
