package com.shinvonreinhaver.keyboard.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import com.shinvonreinhaver.keyboard.data.Prefs
import java.io.File
import kotlin.math.max

data class KbTheme(
    val name: String,
    val bg: Int,
    val key: Int,
    val keySpecial: Int,
    val text: Int,
    val hint: Int,
    val accent: Int
)

object Themes {
    val names = listOf("Gelap", "Terang", "Ungu Malam", "AMOLED", "Custom")

    fun mix(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) * (1 - t) + Color.red(b) * t).toInt()
        val g = (Color.green(a) * (1 - t) + Color.green(b) * t).toInt()
        val bl = (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt()
        return Color.rgb(r, g, bl)
    }

    fun parse(hex: String, fallback: Int): Int = try {
        Color.parseColor(hex.trim())
    } catch (_: Exception) {
        fallback
    }

    fun isLight(color: Int): Boolean =
        (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) > 150

    fun onColor(background: Int): Int = if (isLight(background)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

    fun resolve(prefs: Prefs): KbTheme = when (prefs.themeIndex) {
        0 -> KbTheme(names[0], 0xFF1B1F23.toInt(), 0xFF2F3338.toInt(), 0xFF4A4F55.toInt(),
            0xFFE8EAED.toInt(), 0xFF9AA0A6.toInt(), 0xFF8AB4F8.toInt())
        1 -> KbTheme(names[1], 0xFFECEFF1.toInt(), 0xFFFFFFFF.toInt(), 0xFFCFD8DC.toInt(),
            0xFF202124.toInt(), 0xFF5F6368.toInt(), 0xFF1A73E8.toInt())
        2 -> KbTheme(names[2], 0xFF14002E.toInt(), 0xFF2A1458.toInt(), 0xFF3D2080.toInt(),
            0xFFF3E8FF.toInt(), 0xFFB9A5E6.toInt(), 0xFFA78BFA.toInt())
        3 -> KbTheme(names[3], 0xFF000000.toInt(), 0xFF1A1A1A.toInt(), 0xFF2B2B2B.toInt(),
            0xFFFFFFFF.toInt(), 0xFF888888.toInt(), 0xFFBB86FC.toInt())
        else -> {
            val bg = parse(prefs.customBg, 0xFF14002E.toInt())
            val key = parse(prefs.customKey, 0xFF2A1458.toInt())
            val text = parse(prefs.customText, 0xFFF3E8FF.toInt())
            val accent = parse(prefs.customAccent, 0xFFA78BFA.toInt())
            KbTheme(names[4], bg, key, mix(key, text, 0.15f), text, mix(text, bg, 0.4f), accent)
        }
    }

    fun bgFile(context: Context) = File(context.filesDir, "bg.jpg")

    fun loadBackground(context: Context, prefs: Prefs): Bitmap? {
        if (!prefs.useBgImage) return null
        val f = bgFile(context)
        if (!f.exists()) return null
        return try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null }
    }
}

/** Latar keyboard: warna polos atau foto (center-crop) dengan lapisan gelap. */
class BackgroundDrawable(
    private val color: Int,
    private val bitmap: Bitmap?,
    private val dimPercent: Int
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = color
        canvas.drawRect(b, paint)
        val bmp = bitmap ?: return
        if (b.width() <= 0 || b.height() <= 0) return
        val scale = max(b.width().toFloat() / bmp.width, b.height().toFloat() / bmp.height)
        val sw = b.width() / scale
        val sh = b.height() / scale
        val sx = (bmp.width - sw) / 2f
        val sy = (bmp.height - sh) / 2f
        val src = Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt(), (sy + sh).toInt())
        paint.color = Color.WHITE
        canvas.drawBitmap(bmp, src, b, paint)
        paint.color = Color.argb((dimPercent.coerceIn(0, 100) * 255) / 100, 0, 0, 0)
        canvas.drawRect(b, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
