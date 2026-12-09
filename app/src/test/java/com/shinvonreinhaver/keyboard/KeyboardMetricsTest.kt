package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ukuran dan posisi keyboard (tinggi, lebar, satu tangan) dihitung murni, jadi bisa dites tanpa Android. */
class KeyboardMetricsTest {

    @Test fun keyHeightFollowsPreferenceOnTallScreens() {
        assertEquals(50f, KeyboardMetrics.keyDp(50, 4, 800f), 0.001f)
        assertEquals(70f, KeyboardMetrics.keyDp(70, 4, 900f), 0.001f)
    }

    @Test fun keyHeightIsCappedSoTheTextFieldStaysVisible() {
        // layar landscape pendek: total keyboard tidak boleh melewati ~56% tinggi layar
        val screen = 400f
        val key = KeyboardMetrics.keyDp(80, 4, screen)
        val total = KeyboardMetrics.CHROME_DP + KeyboardMetrics.gridHeightDp(key, 4)
        assertTrue("total=$total", total <= screen * KeyboardMetrics.MAX_SCREEN_FRACTION + 0.01f)
    }

    @Test fun keyHeightNeverGoesBelowMinimum() {
        assertEquals(KeyboardMetrics.MIN_KEY_DP, KeyboardMetrics.keyDp(80, 5, 300f), 0.001f)
    }

    @Test fun numberRowAddsOneRowToTheGrid() {
        assertEquals(4 * 50f + KeyboardMetrics.GRID_PAD_DP, KeyboardMetrics.gridHeightDp(50f, 4), 0.001f)
        assertEquals(5 * 50f + KeyboardMetrics.GRID_PAD_DP, KeyboardMetrics.gridHeightDp(50f, 5), 0.001f)
    }

    @Test fun fullWidthHasNoInsets() {
        for (align in 0..2) assertEquals(0 to 0, KeyboardMetrics.horizontalInsets(1080, 100, align))
    }

    @Test fun narrowKeyboardIsAlignedLeftCenterRight() {
        val total = 1000
        assertEquals(0 to 200, KeyboardMetrics.horizontalInsets(total, 80, KeyboardMetrics.ALIGN_LEFT))
        assertEquals(100 to 100, KeyboardMetrics.horizontalInsets(total, 80, KeyboardMetrics.ALIGN_CENTER))
        assertEquals(200 to 0, KeyboardMetrics.horizontalInsets(total, 80, KeyboardMetrics.ALIGN_RIGHT))
    }

    @Test fun insetsAlwaysSumToTheFreeWidthAndAreClamped() {
        for (total in listOf(720, 1080, 1441)) for (pct in listOf(10, 60, 75, 99, 100, 150)) for (align in 0..2) {
            val (l, r) = KeyboardMetrics.horizontalInsets(total, pct, align)
            val clamped = pct.coerceIn(KeyboardMetrics.WIDTH_MIN, KeyboardMetrics.WIDTH_MAX)
            assertTrue(l >= 0 && r >= 0)
            assertEquals(total - total * clamped / 100, l + r)
        }
    }

    @Test fun cornerPresetsRoundTrip() {
        for (preset in 0..2) assertEquals(preset, KeyboardMetrics.cornerPreset(KeyboardMetrics.cornerOfPreset(preset)))
        assertEquals(-1, KeyboardMetrics.cornerPreset(63))   // nilai kustom: tidak ada preset terpilih
    }
}
