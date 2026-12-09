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
    // Indeks tersimpan di pengaturan: 0..3 bawaan awal, 4 = Custom, 5.. tema tambahan (indeks lama tidak berubah)
    val names = listOf("Gelap", "Terang", "Ungu Malam", "AMOLED", "Custom", "Kontras Tinggi", "Biru Laut", "Hijau Hutan", "Mawar")

    /** Urutan tampil di pemilih tema (Custom paling akhir). */
    val order = listOf(0, 1, 2, 3, 5, 6, 7, 8, 4)

    /** Semua indeks tema bawaan (tanpa Custom). */
    val builtinIndices = listOf(0, 1, 2, 3, 5, 6, 7, 8)

    // ---- matematika warna murni (tanpa kelas Android, supaya bisa dites di JVM) ----
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun mix(a: Int, b: Int, t: Float): Int =
        rgb((red(a) * (1 - t) + red(b) * t).toInt(), (green(a) * (1 - t) + green(b) * t).toInt(), (blue(a) * (1 - t) + blue(b) * t).toInt())

    /** Luminans relatif WCAG 2.x. */
    fun luminance(c: Int): Double {
        fun ch(v: Int): Double { val x = v / 255.0; return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        return 0.2126 * ch(red(c)) + 0.7152 * ch(green(c)) + 0.0722 * ch(blue(c))
    }

    /** Rasio kontras WCAG (1..21). */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a); val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    fun isLight(color: Int): Boolean = luminance(color) > 0.4

    /** Warna teks (hitam/putih pekat) yang paling terbaca di atas [background]. */
    fun onColor(background: Int): Int =
        if (contrast(0xFF111111.toInt(), background) >= contrast(0xFFFFFFFF.toInt(), background)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

    /** Pertahankan [fg] bila cukup kontras terhadap [bg]; jika tidak, geser ke hitam/putih sampai [min] terpenuhi. */
    fun ensureContrast(fg: Int, bg: Int, min: Double): Int {
        if (contrast(fg, bg) >= min) return fg
        val target = onColor(bg)
        var t = 0.1f
        while (t < 1f) { val c = mix(fg, target, t); if (contrast(c, bg) >= min) return c; t += 0.1f }
        return target
    }

    /** Gelapkan sedikit ([amount] 0..1), dipakai untuk bayangan bawah tombol. */
    fun shade(c: Int, amount: Float): Int = mix(c, 0xFF000000.toInt(), amount)

    fun parse(hex: String, fallback: Int): Int = try {
        Color.parseColor(hex.trim())
    } catch (_: Exception) {
        fallback
    }

    /** Tema bawaan tanpa membutuhkan Android; null untuk indeks Custom (4) dan indeks tak dikenal. */
    fun builtin(index: Int): KbTheme? = when (index) {
        0 -> KbTheme(names[0], 0xFF1B1F23.toInt(), 0xFF2F3338.toInt(), 0xFF454B52.toInt(),
            0xFFE8EAED.toInt(), 0xFFA9AFB6.toInt(), 0xFF8AB4F8.toInt())
        1 -> KbTheme(names[1], 0xFFD9DEE3.toInt(), 0xFFFFFFFF.toInt(), 0xFFB7C0C8.toInt(),
            0xFF202124.toInt(), 0xFF565B61.toInt(), 0xFF1A73E8.toInt())
        2 -> KbTheme(names[2], 0xFF14002E.toInt(), 0xFF2A1458.toInt(), 0xFF3D2080.toInt(),
            0xFFF3E8FF.toInt(), 0xFFC4B3EE.toInt(), 0xFFA78BFA.toInt())
        3 -> KbTheme(names[3], 0xFF000000.toInt(), 0xFF1A1A1A.toInt(), 0xFF2E2E2E.toInt(),
            0xFFFFFFFF.toInt(), 0xFF9A9A9A.toInt(), 0xFFBB86FC.toInt())
        // kontras tinggi: teks putih di atas hitam, aksen kuning (rasio kontras jauh di atas WCAG AA)
        5 -> KbTheme(names[5], 0xFF000000.toInt(), 0xFF262626.toInt(), 0xFF3D3D3D.toInt(),
            0xFFFFFFFF.toInt(), 0xFFFFD60A.toInt(), 0xFFFFD60A.toInt())
        6 -> KbTheme(names[6], 0xFF0B1F33.toInt(), 0xFF16324F.toInt(), 0xFF21496F.toInt(),
            0xFFEAF4FF.toInt(), 0xFFA9C7E4.toInt(), 0xFF4FC3F7.toInt())
        7 -> KbTheme(names[7], 0xFF0F1F14.toInt(), 0xFF1D3A27.toInt(), 0xFF2B5639.toInt(),
            0xFFEAF7EE.toInt(), 0xFFA8C9B2.toInt(), 0xFF6FCF97.toInt())
        8 -> KbTheme(names[8], 0xFFF4DDE3.toInt(), 0xFFFFFFFF.toInt(), 0xFFE3B7C4.toInt(),
            0xFF3A1020.toInt(), 0xFF6B3A4A.toInt(), 0xFFC2185B.toInt())
        else -> null
    }

    fun resolve(prefs: Prefs): KbTheme = builtin(prefs.themeIndex) ?: run {
        val bg = parse(prefs.customBg, 0xFF14002E.toInt())
        val key = parse(prefs.customKey, 0xFF2A1458.toInt())
        val special = mix(key, parse(prefs.customText, 0xFFF3E8FF.toInt()), 0.15f)
        // warna kustom yang kontrasnya terlalu rendah dikoreksi otomatis supaya tetap terbaca
        val text = ensureContrast(parse(prefs.customText, 0xFFF3E8FF.toInt()), special, 4.5)
            .let { ensureContrast(it, key, 4.5) }
        val accent = parse(prefs.customAccent, 0xFFA78BFA.toInt())
        KbTheme(names[4], bg, key, special, text, ensureContrast(mix(text, key, 0.35f), key, 3.0), accent)
    }

    fun bgFile(context: Context) = File(context.filesDir, "bg.jpg")

    /** Foto latar dari cache; cache otomatis dimuat ulang bila berkas atau [Prefs.bgRev] berubah. */
    fun loadBackground(context: Context, prefs: Prefs): Bitmap? = BackgroundCache.get(context, prefs)
}

/**
 * Cache foto latar. Tanpa cache, setiap geseran slider memicu decode ulang foto (berat); dengan cache yang
 * tidak pernah dibatalkan, foto lama tetap dipakai. Kunci cache = waktu ubah + ukuran berkas + [Prefs.bgRev].
 */
object BackgroundCache {
    private var key: String? = null
    private var bitmap: Bitmap? = null

    @Synchronized
    fun get(context: Context, prefs: Prefs): Bitmap? {
        val f = Themes.bgFile(context)
        if (!prefs.useBgImage || !f.exists()) {
            key = null
            bitmap = null          // lepaskan memori saat foto tidak dipakai
            return null
        }
        val k = "${f.lastModified()}:${f.length()}:${prefs.bgRev}"
        if (k == key) return bitmap
        val decoded = try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null }
        key = k
        bitmap = decoded
        return decoded
    }

    @Synchronized
    fun invalidate() {
        key = null
        bitmap = null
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
