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
