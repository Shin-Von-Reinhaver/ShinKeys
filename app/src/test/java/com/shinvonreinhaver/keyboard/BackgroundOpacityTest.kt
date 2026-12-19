package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.theme.ColorAlpha
import org.junit.Assert.assertEquals
import org.junit.Test

/** Perhitungan kepekatan latar keyboard: warna tetap, hanya alfa yang diskalakan dan selalu di rentang valid. */
class BackgroundOpacityTest {
    private val opaque = 0xFF14002E.toInt()

    @Test fun fullOpacityLeavesColorUnchanged() {
        assertEquals(opaque, ColorAlpha.scale(opaque, 100))
    }

    @Test fun halfOpacityHalvesAlphaAndKeepsRgb() {
        val c = ColorAlpha.scale(opaque, 50)
        assertEquals(0x14002E, c and 0xFFFFFF)
        assertEquals(128, c ushr 24)
    }

    @Test fun minimumOpacityStaysVisible() {
        assertEquals(77, ColorAlpha.scale(opaque, 30) ushr 24)
    }

    @Test fun outOfRangePercentIsClamped() {
        assertEquals(255, ColorAlpha.scale(opaque, 500) ushr 24)
        assertEquals(0, ColorAlpha.scale(opaque, -20) ushr 24)
    }

    @Test fun alreadyTranslucentColorsAreScaledNotReplaced() {
        val half = 0x80FFFFFF.toInt()
        assertEquals(64, ColorAlpha.scale(half, 50) ushr 24)
    }
}
