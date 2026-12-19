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
    val accent: Int,
    /** Warna bawah bila latar berupa gradien vertikal (null = latar polos). */
    val bgEnd: Int? = null
)

object Themes {
    // Indeks tersimpan di pengaturan: 0..3 bawaan awal, 4 = Custom, 5.. tema tambahan (indeks lama tidak berubah)
    val names = listOf(
        "Gelap", "Terang", "Ungu Malam", "AMOLED", "Custom", "Kontras Tinggi", "Biru Laut", "Hijau Hutan", "Mawar",
        "Dinamis Otomatis", "Dinamis Gelap", "Dinamis Terang", "Material Gelap", "Material Terang", "Bunga Matahari",
        "Salju", "Abu Baja", "Zamrud", "Gulali", "Laut Dalam Terang", "Laut Dalam Gelap", "Gradien", "Konstruksi", "Mocha",
        "Nord", "Dracula", "Sakura", "Senja", "Matcha", "Lavender", "Solarized Gelap", "Aurora"
    )

    /** Urutan tampil di pemilih tema (Custom paling akhir). */
    val order = listOf(0, 1, 9, 10, 11, 12, 13, 3, 2, 14, 15, 16, 17, 18, 19, 20, 21, 22, 5, 23, 6, 7, 8, 24, 25, 26, 27, 28, 29, 30, 31, 4)

    /** Tema yang warnanya diambil dari sistem (Android 12+); di Android lama jatuh ke Gelap/Terang. */
    val dynamicIndices = listOf(9, 10, 11)

    /** Semua indeks tema bawaan murni (tanpa Custom dan tanpa tema dinamis). */
    val builtinIndices = listOf(0, 1, 2, 3, 5, 6, 7, 8, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31)

    /** Tema berlatar gradien vertikal (bgEnd terisi). */
    val gradientIndices = listOf(21, 31)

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
        12 -> KbTheme(names[12], 0xFF1F2A2E.toInt(), 0xFF33444A.toInt(), 0xFF40555C.toInt(),
            0xFFEAF2F4.toInt(), 0xFFA9C0C6.toInt(), 0xFF80CBC4.toInt())
        13 -> KbTheme(names[13], 0xFFE3EAEC.toInt(), 0xFFFFFFFF.toInt(), 0xFFC9D6DA.toInt(),
            0xFF1B2A2F.toInt(), 0xFF4E6A72.toInt(), 0xFF00796B.toInt())
        14 -> KbTheme(names[14], 0xFFEADBB5.toInt(), 0xFFFFF4D6.toInt(), 0xFFD9C690.toInt(),
            0xFF3B2F0A.toInt(), 0xFF6E5A1B.toInt(), 0xFF7A5C00.toInt())
        15 -> KbTheme(names[15], 0xFFF6F6F6.toInt(), 0xFFE2E2E2.toInt(), 0xFFCFCFCF.toInt(),
            0xFF1E1E1E.toInt(), 0xFF555555.toInt(), 0xFF1F1F1F.toInt())
        16 -> KbTheme(names[16], 0xFF2B2B2B.toInt(), 0xFF424242.toInt(), 0xFF555555.toInt(),
            0xFFF2F2F2.toInt(), 0xFFB5B5B5.toInt(), 0xFFB3D4FF.toInt())
        17 -> KbTheme(names[17], 0xFF0A1A12.toInt(), 0xFF163826.toInt(), 0xFF214D36.toInt(),
            0xFFE8FFF1.toInt(), 0xFFA3D9B8.toInt(), 0xFF4CFF7A.toInt())
        18 -> KbTheme(names[18], 0xFFFFB9E3.toInt(), 0xFFFFE4F4.toInt(), 0xFFF29BC8.toInt(),
            0xFF4A0D33.toInt(), 0xFF7A2A5C.toInt(), 0xFFB0206F.toInt())
        19 -> KbTheme(names[19], 0xFFB9C6FF.toInt(), 0xFFE7ECFF.toInt(), 0xFF9DAEF5.toInt(),
            0xFF0E1A4D.toInt(), 0xFF3C4A8F.toInt(), 0xFF2E4BA8.toInt())
        20 -> KbTheme(names[20], 0xFF0E1020.toInt(), 0xFF1C2040.toInt(), 0xFF2A3060.toInt(),
            0xFFE6E9FF.toInt(), 0xFFA7AEE6.toInt(), 0xFFB8BFFF.toInt())
        // gradien vertikal: biru indigo di atas, ungu di bawah
        21 -> KbTheme(names[21], 0xFF1A1F5C.toInt(), 0xFF2F3585.toInt(), 0xFF434B9E.toInt(),
            0xFFF1F2FF.toInt(), 0xFFB9BEF2.toInt(), 0xFFFF9AE0.toInt(), 0xFF6A2C8F.toInt())
        22 -> KbTheme(names[22], 0xFF3A2A12.toInt(), 0xFF4A3A20.toInt(), 0xFF5E4B2C.toInt(),
            0xFFF7E8CC.toInt(), 0xFFCDB88C.toInt(), 0xFFF2D6A8.toInt())
        23 -> KbTheme(names[23], 0xFF1B1B25.toInt(), 0xFF2B2B3A.toInt(), 0xFF3B3B4F.toInt(),
            0xFFE0E2F2.toInt(), 0xFFA6A9C4.toInt(), 0xFFF2A9D0.toInt())
        24 -> KbTheme(names[24], 0xFF2E3440.toInt(), 0xFF434C5E.toInt(), 0xFF4C566A.toInt(),
            0xFFECEFF4.toInt(), 0xFFB8C2D6.toInt(), 0xFF88C0D0.toInt())
        25 -> KbTheme(names[25], 0xFF1E1F29.toInt(), 0xFF343746.toInt(), 0xFF44475A.toInt(),
            0xFFF8F8F2.toInt(), 0xFFB4B8D4.toInt(), 0xFFBD93F9.toInt())
        26 -> KbTheme(names[26], 0xFFF6E3EA.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8C4D2.toInt(),
            0xFF3A1824.toInt(), 0xFF6E4252.toInt(), 0xFFB03A6A.toInt())
        27 -> KbTheme(names[27], 0xFF2A1420.toInt(), 0xFF4A2638.toInt(), 0xFF5E3347.toInt(),
            0xFFFFE9DC.toInt(), 0xFFE0B8A8.toInt(), 0xFFFF8A5B.toInt())
        28 -> KbTheme(names[28], 0xFFDDE8D2.toInt(), 0xFFF7FBF0.toInt(), 0xFFBBCFA8.toInt(),
            0xFF1E3317.toInt(), 0xFF4A6340.toInt(), 0xFF2E7D32.toInt())
        29 -> KbTheme(names[29], 0xFFE4DDF5.toInt(), 0xFFFFFFFF.toInt(), 0xFFC9BCEB.toInt(),
            0xFF24163F.toInt(), 0xFF58477F.toInt(), 0xFF6A48C9.toInt())
        30 -> KbTheme(names[30], 0xFF002B36.toInt(), 0xFF0D4452.toInt(), 0xFF1A5766.toInt(),
            0xFFEEE8D5.toInt(), 0xFFA9BCC0.toInt(), 0xFF2AA198.toInt())
        // gradien vertikal: biru laut di atas, ungu di bawah
        31 -> KbTheme(names[31], 0xFF0B1F2A.toInt(), 0xFF1B4A55.toInt(), 0xFF266070.toInt(),
            0xFFE6FBF7.toInt(), 0xFFA5D8D0.toInt(), 0xFF5EEAD4.toInt(), 0xFF2D1B4E.toInt())
        else -> null
    }

    /**
     * Tema dari warna sistem. [base] = warna netral (gelap untuk tema gelap, terang untuk tema terang) dan
     * [accent] = warna aksen sistem. Dibangun dengan tingkat kecerahan tetap lalu dijamin memenuhi target kontras
     * lewat [fixup], jadi tetap terbaca apa pun wallpaper pengguna. Murni (tanpa Android).
     */
    fun dynamicFrom(name: String, dark: Boolean, base: Int, accent: Int): KbTheme {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        return if (dark) {
            val bg = mix(base, black, 0.35f)
            val key = mix(bg, white, 0.12f)
            val special = mix(bg, white, 0.22f)
            val text = mix(base, white, 0.92f)
            fixup(KbTheme(name, bg, key, special, text, mix(text, key, 0.4f), accent))
        } else {
            val bg = mix(base, black, 0.1f)
            val key = mix(base, white, 0.9f)
            val special = mix(bg, black, 0.14f)
            val text = mix(base, black, 0.92f)
            fixup(KbTheme(name, bg, key, special, text, mix(text, key, 0.45f), accent))
        }
    }

    /** Pastikan tema memenuhi semua target kontras (sama dengan yang diuji untuk tema bawaan). */
    fun fixup(t: KbTheme): KbTheme {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        var bg = t.bg
        var key = t.key
        var special = t.keySpecial
        fun bgs() = listOfNotNull(bg, t.bgEnd)
        fun visible(c: Int) = bgs().all { contrast(c, it) >= 1.15 }
        // tombol terlihat dari latar: geser tombol menjauhi latar; bila mentok (mis. putih di atas abu sangat terang),
        // geser latar menjauhi tombol
        repeat(30) { if (!visible(key)) key = mix(key, if (luminance(key) >= luminance(bg)) white else black, 0.06f) }
        repeat(30) { if (!visible(special)) special = mix(special, if (luminance(special) >= luminance(bg)) white else black, 0.06f) }
        repeat(30) {
            if (!visible(key) || !visible(special)) bg = mix(bg, if (luminance(bg) >= luminance(key)) white else black, 0.04f)
        }
        val text = ensureContrast(ensureContrast(t.text, key, 7.0), special, 4.5).let {
            if (contrast(it, key) >= 7.0 && contrast(it, special) >= 4.5) it else onColor(mix(key, special, 0.5f))
        }
        val hint = ensureContrast(t.hint, key, 3.0)
        // aksen: terlihat dari latar (>= 3) DAN label di atasnya terbaca (>= 4.5). Warna menengah (luminans ~0,19)
        // gagal untuk teks hitam maupun putih, jadi digeser menjauhi tengah ke arah yang sama dengan jarak dari latar.
        val away = if (luminance(bg) > 0.4) black else white
        var accent = t.accent
        repeat(40) {
            if (contrast(onColor(accent), accent) < 4.5 || bgs().any { contrast(accent, it) < 3.0 }) accent = mix(accent, away, 0.06f)
        }
        return t.copy(bg = bg, key = key, keySpecial = special, text = text, hint = hint, accent = accent)
    }

    /** Tema untuk indeks [index]; tema dinamis butuh [context] (tanpa itu atau di Android < 12 jatuh ke Gelap/Terang). */
    fun forIndex(index: Int, prefs: Prefs, context: Context?): KbTheme {
        if (index in dynamicIndices) {
            val night = context != null &&
                (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            val dark = index == 10 || (index == 9 && night)
            return (if (context != null) DynamicColors.build(context, dark, names[index]) else null)
                ?: builtin(if (dark) 0 else 1)!!.copy(name = names[index])
        }
        return builtin(index) ?: run {
            val bg = parse(prefs.customBg, 0xFF14002E.toInt())
            val key = parse(prefs.customKey, 0xFF2A1458.toInt())
            val special = mix(key, parse(prefs.customText, 0xFFF3E8FF.toInt()), 0.15f)
            // warna kustom yang kontrasnya terlalu rendah dikoreksi otomatis supaya tetap terbaca
            val text = ensureContrast(parse(prefs.customText, 0xFFF3E8FF.toInt()), special, 4.5)
                .let { ensureContrast(it, key, 4.5) }
            val accent = parse(prefs.customAccent, 0xFFA78BFA.toInt())
            KbTheme(names[4], bg, key, special, text, ensureContrast(mix(text, key, 0.35f), key, 3.0), accent)
        }
    }

    /** Tema yang dipilih pengguna. Berikan [context] agar tema dinamis bisa memakai warna sistem. */
    fun resolve(prefs: Prefs, context: Context? = null): KbTheme = forIndex(prefs.themeIndex, prefs, context)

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
    private val dimPercent: Int,
    private val colorEnd: Int? = null,
    /** Kepekatan seluruh latar (warna, gradien, foto) 30..100; di bawah 100 latar menjadi tembus pandang. */
    private val opacityPct: Int = 100
) : Drawable() {
    private val a = opacityPct.coerceIn(0, 100)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        paint.color = ColorAlpha.scale(color, a)
        if (colorEnd != null && b.height() > 0) {
            paint.shader = android.graphics.LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), ColorAlpha.scale(color, a), ColorAlpha.scale(colorEnd, a), android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(b, paint)
            paint.shader = null
        } else {
            canvas.drawRect(b, paint)
        }
        val bmp = bitmap ?: return
        if (b.width() <= 0 || b.height() <= 0) return
        val scale = max(b.width().toFloat() / bmp.width, b.height().toFloat() / bmp.height)
        val sw = b.width() / scale
        val sh = b.height() / scale
        val sx = (bmp.width - sw) / 2f
        val sy = (bmp.height - sh) / 2f
        val src = Rect(sx.toInt(), sy.toInt(), (sx + sw).toInt(), (sy + sh).toInt())
        paint.color = ColorAlpha.scale(Color.WHITE, a)
        canvas.drawBitmap(bmp, src, b, paint)
        paint.color = ColorAlpha.scale(Color.argb((dimPercent.coerceIn(0, 100) * 255) / 100, 0, 0, 0), a)
        canvas.drawRect(b, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = if (a >= 100) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT
}
