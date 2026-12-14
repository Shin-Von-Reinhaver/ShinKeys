package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Ikon antarmuka buatan sendiri (garis seragam pada kisi 24x24), digambar dengan Canvas.
 * Tidak memakai emoji maupun glyph font, sehingga tampilannya sama di semua perangkat dan versi Android.
 */
enum class Icon {
    EMOJI, CLIPBOARD, EDIT, TRANSLATE, SPLIT, UNDO, REDO, SETTINGS,
    BACK, CLOSE, SWAP, PIN, CLOCK, CHECK,
    ARROW_LEFT, ARROW_RIGHT, ARROW_UP, ARROW_DOWN, HOME, END,
    SHIFT, CAPS, BACKSPACE, GLOBE, ENTER, SEARCH, SEND, NEXT, RESIZE, INCOGNITO,
    MORE, MIC, SELECT_ALL, COPY, CUT, PASTE, PALETTE, TEXT_STYLE,
    KEYBOARD, SPARKLE, LAYOUT, APPS, SOUND, SHIELD, INFO
}

class IconPainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()

    private var ox = 0f
    private var oy = 0f
    private var s = 1f

    private fun x(v: Float) = ox + v * s
    private fun y(v: Float) = oy + v * s

    private fun stroke() { paint.style = Paint.Style.STROKE }
    private fun fill() { paint.style = Paint.Style.FILL }

    private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float) =
        canvas.drawLine(x(x1), y(y1), x(x2), y(y2), paint)

    /** Garis patah dari pasangan koordinat; [closed] menutup bentuk. */
    private fun poly(canvas: Canvas, closed: Boolean, vararg p: Float) {
        path.rewind()
        path.moveTo(x(p[0]), y(p[1]))
        var i = 2
        while (i < p.size) { path.lineTo(x(p[i]), y(p[i + 1])); i += 2 }
        if (closed) path.close()
        canvas.drawPath(path, paint)
    }

    private fun circle(canvas: Canvas, cx: Float, cy: Float, r: Float) = canvas.drawCircle(x(cx), y(cy), r * s, paint)

    private fun roundRect(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float) {
        rect.set(x(l), y(t), x(r), y(b))
        canvas.drawRoundRect(rect, rad * s, rad * s, paint)
    }

    /**
     * Menggambar [icon] berpusat di ([cx], [cy]) dengan sisi [size] piksel.
     * [filled] dipakai untuk SHIFT (aktif). Warna memakai [color].
     */
    fun draw(canvas: Canvas, icon: Icon, cx: Float, cy: Float, size: Float, color: Int, filled: Boolean = false) {
        s = size / 24f
        ox = cx - size / 2f
        oy = cy - size / 2f
        paint.color = color
        paint.strokeWidth = 2f * s
        stroke()

        when (icon) {
            Icon.EMOJI -> {                       // wajah tersenyum
                circle(canvas, 12f, 12f, 9f)
                fill(); circle(canvas, 9f, 10f, 1.2f); circle(canvas, 15f, 10f, 1.2f); stroke()
                rect.set(x(7.5f), y(8f), x(16.5f), y(17f))
                canvas.drawArc(rect, 25f, 130f, false, paint)
            }
            Icon.CLIPBOARD -> {
                roundRect(canvas, 5f, 5f, 19f, 21f, 2.5f)
                roundRect(canvas, 8.5f, 3f, 15.5f, 7f, 1.5f)
                line(canvas, 8.5f, 12f, 15.5f, 12f)
                line(canvas, 8.5f, 16f, 13.5f, 16f)
            }
            Icon.EDIT -> {                        // pensil
                poly(canvas, true, 4f, 20f, 5f, 15f, 16f, 4f, 20f, 8f, 9f, 19f)
                line(canvas, 13.5f, 6.5f, 17.5f, 10.5f)
            }
            Icon.TRANSLATE -> {                   // dua balon: "A" dan baris teks
                roundRect(canvas, 3f, 3f, 14f, 14f, 2.5f)
                roundRect(canvas, 10f, 10f, 21f, 21f, 2.5f)
                poly(canvas, false, 5.5f, 11f, 8.5f, 5.5f, 11.5f, 11f)
                line(canvas, 6.6f, 9.2f, 10.4f, 9.2f)
                line(canvas, 13.5f, 14.5f, 17.5f, 14.5f)
                line(canvas, 13.5f, 17.5f, 17.5f, 17.5f)
            }
            Icon.SPLIT -> {                       // dua belah keyboard
                roundRect(canvas, 2.5f, 6f, 10.5f, 18f, 2.5f)
                roundRect(canvas, 13.5f, 6f, 21.5f, 18f, 2.5f)
                fill()
                for (r in 0..1) for (c in 0..1) {
                    circle(canvas, 5.2f + c * 3f, 9.5f + r * 4.5f, 0.9f)
                    circle(canvas, 16.2f + c * 3f, 9.5f + r * 4.5f, 0.9f)
                }
                stroke()
            }
            Icon.UNDO, Icon.REDO -> {
                val m = icon == Icon.REDO
                fun X(v: Float) = if (m) 24f - v else v
                poly(canvas, false, X(9f), 5f, X(4f), 10f, X(9f), 15f)
                path.rewind()
                path.moveTo(x(X(4f)), y(10f))
                path.lineTo(x(X(14f)), y(10f))
                path.quadTo(x(X(20f)), y(10f), x(X(20f)), y(15f))
                path.quadTo(x(X(20f)), y(19.5f), x(X(14f)), y(19.5f))
                path.lineTo(x(X(9f)), y(19.5f))
                canvas.drawPath(path, paint)
            }
            Icon.SETTINGS -> {                    // roda gigi
                path.rewind()
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    for ((da, r) in listOf(-14.0 to 6.9f, -9.0 to 9.4f, 9.0 to 9.4f, 14.0 to 6.9f)) {
                        val ang = a + Math.toRadians(da)
                        val px = x(12f + r * cos(ang).toFloat())
                        val py = y(12f + r * sin(ang).toFloat())
                        if (k == 0 && da == -14.0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                }
                path.close()
                canvas.drawPath(path, paint)
                circle(canvas, 12f, 12f, 3.1f)
            }
            Icon.BACK -> {
                line(canvas, 19f, 12f, 5f, 12f)
                poly(canvas, false, 11f, 6f, 5f, 12f, 11f, 18f)
            }
            Icon.CLOSE -> { line(canvas, 6f, 6f, 18f, 18f); line(canvas, 18f, 6f, 6f, 18f) }
            Icon.SWAP -> {
                line(canvas, 4f, 8f, 20f, 8f); poly(canvas, false, 16f, 4f, 20f, 8f, 16f, 12f)
                line(canvas, 20f, 16f, 4f, 16f); poly(canvas, false, 8f, 12f, 4f, 16f, 8f, 20f)
            }
            Icon.PIN -> {
                poly(canvas, true, 9f, 3.5f, 15f, 3.5f, 14f, 10f, 17f, 13f, 7f, 13f, 10f, 10f)
                line(canvas, 12f, 13f, 12f, 21f)
            }
            Icon.CLOCK -> {
                circle(canvas, 12f, 12f, 9f)
                poly(canvas, false, 12f, 7f, 12f, 12f, 15.5f, 14f)
            }
            Icon.CHECK -> poly(canvas, false, 5f, 12.5f, 10f, 17.5f, 19f, 7f)
            Icon.ARROW_LEFT -> poly(canvas, false, 15f, 5f, 8f, 12f, 15f, 19f)
            Icon.ARROW_RIGHT -> poly(canvas, false, 9f, 5f, 16f, 12f, 9f, 19f)
            Icon.ARROW_UP -> poly(canvas, false, 5f, 15f, 12f, 8f, 19f, 15f)
            Icon.ARROW_DOWN -> poly(canvas, false, 5f, 9f, 12f, 16f, 19f, 9f)
            Icon.HOME -> {
                line(canvas, 5f, 6f, 5f, 18f)
                line(canvas, 19f, 12f, 8.5f, 12f)
                poly(canvas, false, 13.5f, 7f, 8.5f, 12f, 13.5f, 17f)
            }
            Icon.END -> {
                line(canvas, 19f, 6f, 19f, 18f)
                line(canvas, 5f, 12f, 15.5f, 12f)
                poly(canvas, false, 10.5f, 7f, 15.5f, 12f, 10.5f, 17f)
            }
            Icon.SHIFT -> {
                if (filled) fill()
                poly(canvas, true, 12f, 4f, 20f, 13f, 15f, 13f, 15f, 20f, 9f, 20f, 9f, 13f, 4f, 13f)
            }
            Icon.CAPS -> {
                fill()
                poly(canvas, true, 12f, 3f, 20f, 12f, 15f, 12f, 15f, 17f, 9f, 17f, 9f, 12f, 4f, 12f)
                stroke()
                line(canvas, 9f, 20.5f, 15f, 20.5f)
            }
            Icon.BACKSPACE -> {
                poly(canvas, true, 9f, 5.5f, 20f, 5.5f, 21.5f, 7f, 21.5f, 17f, 20f, 18.5f, 9f, 18.5f, 2.5f, 12f)
                line(canvas, 12.5f, 9.5f, 17f, 14.5f)
                line(canvas, 17f, 9.5f, 12.5f, 14.5f)
            }
            Icon.GLOBE -> {
                circle(canvas, 12f, 12f, 9f)
                rect.set(x(7.5f), y(3f), x(16.5f), y(21f))
                canvas.drawOval(rect, paint)
                line(canvas, 3f, 12f, 21f, 12f)
            }
            Icon.ENTER -> {                       // panah kembali (return)
                poly(canvas, false, 20f, 6f, 20f, 13f, 6f, 13f)
                poly(canvas, false, 10f, 9f, 6f, 13f, 10f, 17f)
            }
            Icon.SEARCH -> {
                circle(canvas, 10.5f, 10.5f, 6f)
                line(canvas, 15f, 15f, 20f, 20f)
            }
            Icon.SEND -> {
                poly(canvas, true, 3f, 11f, 21f, 3f, 14f, 21f, 11f, 13f)
                line(canvas, 11f, 13f, 21f, 3f)
            }
            Icon.NEXT -> {
                line(canvas, 5f, 12f, 19f, 12f)
                poly(canvas, false, 13f, 6f, 19f, 12f, 13f, 18f)
            }
            Icon.INCOGNITO -> {                   // topi dan kacamata
                poly(canvas, false, 7f, 11f, 9f, 4f, 15f, 4f, 17f, 11f)
                line(canvas, 4f, 11f, 20f, 11f)
                circle(canvas, 8f, 16.5f, 2.8f)
                circle(canvas, 16f, 16.5f, 2.8f)
                line(canvas, 10.8f, 16f, 13.2f, 16f)
            }
            Icon.MORE -> {                        // tiga titik
                fill()
                circle(canvas, 6f, 12f, 1.6f); circle(canvas, 12f, 12f, 1.6f); circle(canvas, 18f, 12f, 1.6f)
                stroke()
            }
            Icon.MIC -> {                         // mikrofon
                roundRect(canvas, 9f, 3f, 15f, 13f, 3f)
                poly(canvas, false, 6f, 11f, 6.5f, 14.5f, 9f, 17f, 12f, 17.8f, 15f, 17f, 17.5f, 14.5f, 18f, 11f)
                line(canvas, 12f, 17.8f, 12f, 21f)
                line(canvas, 9f, 21f, 15f, 21f)
            }
            Icon.SELECT_ALL -> {                  // bingkai putus-putus berisi kotak
                roundRect(canvas, 4f, 4f, 20f, 20f, 2.5f)
                roundRect(canvas, 8.5f, 8.5f, 15.5f, 15.5f, 1f)
            }
            Icon.COPY -> {                        // dua lembar bertumpuk
                roundRect(canvas, 4f, 4f, 15f, 15f, 2f)
                roundRect(canvas, 9f, 9f, 20f, 20f, 2f)
            }
            Icon.CUT -> {                         // gunting
                circle(canvas, 7f, 17f, 2.6f); circle(canvas, 17f, 17f, 2.6f)
                line(canvas, 8.6f, 15f, 17f, 4f)
                line(canvas, 15.4f, 15f, 7f, 4f)
            }
            Icon.PASTE -> {                       // papan klip dengan baris teks
                roundRect(canvas, 5f, 6f, 19f, 21f, 2f)
                roundRect(canvas, 9f, 3f, 15f, 8f, 1.5f)
                line(canvas, 9f, 13f, 15f, 13f)
                line(canvas, 9f, 17f, 13f, 17f)
            }
            Icon.PALETTE -> {                     // palet warna
                circle(canvas, 12f, 12f, 9f)
                circle(canvas, 8f, 10f, 1.1f); circle(canvas, 12f, 7.5f, 1.1f); circle(canvas, 16f, 10f, 1.1f)
            }
            Icon.TEXT_STYLE -> {                  // huruf A bergaris bawah
                poly(canvas, false, 5f, 17f, 12f, 4f, 19f, 17f)
                line(canvas, 8f, 12f, 16f, 12f)
                line(canvas, 5f, 21f, 19f, 21f)
            }
            Icon.RESIZE -> {                      // panah naik-turun dengan garis pegangan
                line(canvas, 12f, 4f, 12f, 20f)
                poly(canvas, false, 8f, 8f, 12f, 4f, 16f, 8f)
                poly(canvas, false, 8f, 16f, 12f, 20f, 16f, 16f)
                line(canvas, 3.5f, 12f, 8f, 12f)
                line(canvas, 16f, 12f, 20.5f, 12f)
            }
            Icon.KEYBOARD -> {                    // badan keyboard dengan tombol dan spasi
                roundRect(canvas, 2.5f, 6f, 21.5f, 18f, 2.5f)
                fill()
                for (cx in listOf(6.5f, 10f, 13.5f, 17f)) circle(canvas, cx, 9.8f, 0.9f)
                for (cx in listOf(8.2f, 12f, 15.8f)) circle(canvas, cx, 13f, 0.9f)
                stroke()
                line(canvas, 8f, 15.8f, 16f, 15.8f)
            }
            Icon.SPARKLE -> {                     // bintang empat sudut
                poly(canvas, true, 12f, 3f, 14.2f, 9.8f, 21f, 12f, 14.2f, 14.2f, 12f, 21f, 9.8f, 14.2f, 3f, 12f, 9.8f, 9.8f)
            }
            Icon.LAYOUT -> {                      // bingkai dengan pembagi
                roundRect(canvas, 3.5f, 3.5f, 20.5f, 20.5f, 3f)
                line(canvas, 3.5f, 10f, 20.5f, 10f)
                line(canvas, 11f, 10f, 11f, 20.5f)
            }
            Icon.APPS -> {                        // empat kotak
                roundRect(canvas, 4f, 4f, 10.5f, 10.5f, 1.8f)
                roundRect(canvas, 13.5f, 4f, 20f, 10.5f, 1.8f)
                roundRect(canvas, 4f, 13.5f, 10.5f, 20f, 1.8f)
                roundRect(canvas, 13.5f, 13.5f, 20f, 20f, 1.8f)
            }
            Icon.SOUND -> {                       // pengeras suara dengan gelombang
                poly(canvas, true, 4f, 9.5f, 8f, 9.5f, 12.5f, 5.5f, 12.5f, 18.5f, 8f, 14.5f, 4f, 14.5f)
                rect.set(x(9.5f), y(8f), x(17.5f), y(16f))
                canvas.drawArc(rect, -50f, 100f, false, paint)
                rect.set(x(7f), y(4.5f), x(22f), y(19.5f))
                canvas.drawArc(rect, -50f, 100f, false, paint)
            }
            Icon.SHIELD -> {                      // perisai dengan centang
                poly(canvas, true, 12f, 3f, 19.5f, 6f, 19.5f, 12f, 12f, 21f, 4.5f, 12f, 4.5f, 6f)
                poly(canvas, false, 8.5f, 12f, 11f, 14.5f, 15.5f, 9.5f)
            }
            Icon.INFO -> {                        // lingkaran dengan huruf i
                circle(canvas, 12f, 12f, 9f)
                line(canvas, 12f, 11f, 12f, 16.5f)
                fill(); circle(canvas, 12f, 7.9f, 1.1f); stroke()
            }
        }
    }
}

/** Drawable ikon, untuk compound drawable atau latar. */
class IconDrawable(private val icon: Icon, private var color: Int, private val sizePx: Int) : Drawable() {
    private val painter = IconPainter()
    override fun draw(canvas: Canvas) {
        val b = bounds
        painter.draw(canvas, icon, b.exactCenterX(), b.exactCenterY(), min(b.width(), b.height()).toFloat(), color)
    }
    override fun getIntrinsicWidth() = sizePx
    override fun getIntrinsicHeight() = sizePx
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Tombol ikon: area sentuh lebar (minimal 44dp bila diberi ruang), umpan balik tekan, dan deskripsi aksesibilitas.
 * [contentDescription] wajib diisi pemanggil untuk ikon yang dapat disentuh.
 */
class IconView(context: Context) : View(context) {
    private val painter = IconPainter()
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val d = context.resources.displayMetrics.density

    var icon: Icon = Icon.CLOSE
        set(v) { field = v; invalidate() }
    var tint: Int = 0xFF000000.toInt()
        set(v) { field = v; invalidate() }
    var pressedColor: Int = 0x33FFFFFF
        set(v) { field = v; invalidate() }
    var iconDp: Float = 22f
        set(v) { field = v; invalidate() }
    var filled: Boolean = false
        set(v) { field = v; invalidate() }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (isPressed && isEnabled) {
            val r = min(min(w, h) / 2f - 2f * d, 22f * d)
            bg.color = pressedColor
            rect.set(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r)
            canvas.drawRoundRect(rect, r, r, bg)
        }
        painter.draw(canvas, icon, w / 2f, h / 2f, iconDp * d, tint, filled)
    }

    override fun performClick(): Boolean = super.performClick()
}
