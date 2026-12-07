package com.shinvonreinhaver.keyboard.swipe

import kotlin.math.hypot

/**
 * Membedakan tap dari swipe untuk SATU pointer. Murni logika (tanpa Android) agar bisa dites.
 *
 * Gesture dianggap swipe hanya jika:
 *  - dimulai pada tombol huruf (bukan spasi, shift, hapus, simbol, atau toolbar),
 *  - long-press belum aktif,
 *  - jari sudah menempuh jarak >= [minDistance] dari titik sentuh awal, DAN
 *  - sudah melewati minimal dua tombol huruf berbeda.
 * Selain itu perilaku keyboard lama (tap, long-press hint, dll.) tetap berjalan.
 * Titik lintasan hanya disimpan di memori selama gesture dan dibuang oleh [reset].
 */
class SwipeTracker(var minDistance: Float, private val maxPoints: Int = 600) {

    private var xs = FloatArray(64)
    private var ys = FloatArray(64)
    private var n = 0
    private var startedOnLetter = false
    private var cancelled = false
    private val visited = HashSet<Char>()
    var isSwipe = false
        private set
    private var startX = 0f
    private var startY = 0f

    fun start(x: Float, y: Float, letterAtStart: Char?) {
        reset()
        startedOnLetter = letterAtStart != null
        startX = x; startY = y
        if (letterAtStart != null) visited += letterAtStart
        add(x, y)
    }

    /** @return true tepat saat gesture berubah menjadi swipe. */
    fun move(x: Float, y: Float, letterHere: Char?): Boolean {
        if (!startedOnLetter || cancelled) return false
        add(x, y)
        if (letterHere != null) visited += letterHere
        if (isSwipe) return false
        if (visited.size >= 2 && hypot(x - startX, y - startY) >= minDistance) {
            isSwipe = true
            return true
        }
        return false
    }

    /** Dipanggil ketika long-press/aksi lain sudah aktif: gesture ini tidak boleh jadi swipe. */
    fun cancel() { cancelled = true }

    /** Salinan lintasan (x0,y0,x1,y1,...) bila gesture adalah swipe, selain itu null. */
    fun path(): FloatArray? {
        if (!isSwipe || n < 2) return null
        val out = FloatArray(n * 2)
        for (i in 0 until n) { out[2 * i] = xs[i]; out[2 * i + 1] = ys[i] }
        return out
    }

    /** Jejak untuk digambar (tanpa menyalin). */
    val pointCount: Int get() = n
    fun x(i: Int) = xs[i]
    fun y(i: Int) = ys[i]

    fun reset() {
        n = 0; visited.clear(); isSwipe = false; cancelled = false; startedOnLetter = false
    }

    private fun add(x: Float, y: Float) {
        if (n > 0 && x == xs[n - 1] && y == ys[n - 1]) return
        if (n >= maxPoints) { xs[n - 1] = x; ys[n - 1] = y; return } // lintasan sangat panjang: pertahankan titik akhir
        if (n == xs.size) { xs = xs.copyOf(n * 2); ys = ys.copyOf(n * 2) }
        xs[n] = x; ys[n] = y; n++
    }
}
