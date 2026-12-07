package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.swipe.SwipeTracker
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tap dan gesture lain harus tetap berperilaku lama; hanya gesture yang jelas swipe yang berubah menjadi swipe. */
class SwipeTrackerTest {
    private fun tracker() = SwipeTracker(minDistance = 32f)

    @Test fun plainTapIsNotSwipe() {
        val t = tracker()
        t.start(100f, 20f, 'a')
        assertFalse(t.move(101f, 21f, 'a'))
        assertFalse(t.isSwipe)
        assertNull(t.path())
    }

    @Test fun smallSlideWithinOneKeyIsStillATap() {
        val t = tracker()
        t.start(100f, 20f, 'a')
        for (dx in 1..20) assertFalse(t.move(100f + dx, 20f, 'a'))   // 20 px, tetap di tombol yang sama
        assertNull(t.path())
    }

    @Test fun movingAcrossTwoLettersBeyondThresholdBecomesSwipe() {
        val t = tracker()
        t.start(100f, 20f, 'a')
        assertFalse(t.move(110f, 20f, 'a'))
        assertFalse(t.move(125f, 20f, 's'))          // dua huruf, tetapi jarak < ambang
        assertTrue(t.move(140f, 20f, 's'))           // jarak >= ambang: jadi swipe tepat sekali
        assertFalse(t.move(160f, 20f, 'd'))          // sudah swipe: tidak memicu lagi
        assertTrue(t.isSwipe)
        val p = t.path()!!
        assertEquals(100f, p[0], 0f)
        assertEquals(160f, p[p.size - 2], 0f)
    }

    @Test fun longDragOverOneKeyOnlyIsNotSwipe() {
        val t = tracker()
        t.start(100f, 20f, 'a')
        assertFalse(t.move(100f, 80f, 'a'))          // jauh tetapi masih huruf yang sama (mis. tombol tinggi)
        assertNull(t.path())
    }

    @Test fun startingOnNonLetterNeverSwipes() {
        val t = tracker()
        t.start(10f, 20f, null)                      // spasi, shift, hapus, simbol, toolbar
        assertFalse(t.move(100f, 20f, 'a'))
        assertFalse(t.move(200f, 20f, 's'))
        assertFalse(t.isSwipe)
    }

    @Test fun cancelAfterLongPressBlocksSwipe() {
        val t = tracker()
        t.start(100f, 20f, 'a')
        t.cancel()                                   // long-press hint sudah aktif
        assertFalse(t.move(160f, 20f, 's'))
        assertFalse(t.isSwipe)
    }

    @Test fun resetClearsEverythingSoNothingIsKept() {
        val t = tracker()
        t.start(100f, 20f, 'a'); t.move(140f, 20f, 's')
        assertTrue(t.isSwipe)
        t.reset()
        assertFalse(t.isSwipe)
        assertEquals(0, t.pointCount)
        assertNull(t.path())
    }

    @Test fun veryLongGestureKeepsTheEndPoint() {
        val t = SwipeTracker(minDistance = 10f, maxPoints = 50)
        t.start(0f, 0f, 'a')
        for (i in 1..500) t.move(i.toFloat() * 2f, 1f * (i % 3), if (i % 2 == 0) 's' else 'd')
        val p = t.path()!!
        assertEquals(50, p.size / 2)
        assertEquals(1000f, p[p.size - 2], 0f)       // titik akhir tetap yang terakhir
    }

    @Test fun pathIsACopy() {
        val t = tracker()
        t.start(100f, 20f, 'a'); t.move(140f, 20f, 's')
        val a = t.path()!!
        a[0] = -1f
        assertArrayEquals(floatArrayOf(100f), floatArrayOf(t.path()!![0]), 0f)
    }
}
