package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    private fun assertMeetsTargets(t: KbTheme, label: String = t.name) {
        val bgs = listOfNotNull(t.bg, t.bgEnd)
        assertTrue("$label: teks/tombol ${Themes.contrast(t.text, t.key)}", Themes.contrast(t.text, t.key) >= 7.0)
        assertTrue("$label: teks/tombol khusus", Themes.contrast(t.text, t.keySpecial) >= 4.5)
        assertTrue("$label: simbol kecil/tombol", Themes.contrast(t.hint, t.key) >= 3.0)
        assertTrue("$label: label di atas aksen", Themes.contrast(Themes.onColor(t.accent), t.accent) >= 4.5)
        for (bg in bgs) {
            assertTrue("$label: tombol terlihat", Themes.contrast(t.key, bg) >= 1.15)
            assertTrue("$label: tombol khusus terlihat", Themes.contrast(t.keySpecial, bg) >= 1.15)
            assertTrue("$label: aksen terlihat", Themes.contrast(t.accent, bg) >= 3.0)
        }
    }

    @Test fun gradientThemeMeetsTargetsAtBothEnds() {
        val g = Themes.builtin(21)!!
        assertNotNull(g.bgEnd)
        assertMeetsTargets(g)
    }

    @Test fun onlyTheGradientThemeHasAnEndColor() {
        for (i in Themes.builtinIndices) if (i !in Themes.gradientIndices) assertNull(Themes.names[i], Themes.builtin(i)!!.bgEnd)
    }

    @Test fun builtInThemeNamesAreUnique() {
        assertEquals(Themes.names.size, Themes.names.toSet().size)
    }

    @Test fun dynamicDarkThemesMeetTargetsForAnyNeutralTint() {
        // warna netral gelap Android 12 (neutral1_900) berbeda-beda menurut wallpaper
        val tones = listOf(0x10, 0x20, 0x30, 0x40)
        val accents = listOf(0x20, 0x80, 0xE0)
        for (r in tones) for (g in tones) for (b in tones) for (a in accents) {
            val base = Themes.rgb(r, g, b)
            val accent = Themes.rgb(a, 255 - a, (a * 3) % 256)
            assertMeetsTargets(Themes.dynamicFrom("Dinamis Gelap", true, base, accent), "gelap $r,$g,$b/$a")
        }
    }

    @Test fun dynamicLightThemesMeetTargetsForAnyNeutralTint() {
        val tones = listOf(0xC8, 0xDC, 0xF0, 0xFF)
        val accents = listOf(0x20, 0x80, 0xE0)
        for (r in tones) for (g in tones) for (b in tones) for (a in accents) {
            val base = Themes.rgb(r, g, b)
            val accent = Themes.rgb(a, 255 - a, (a * 3) % 256)
            assertMeetsTargets(Themes.dynamicFrom("Dinamis Terang", false, base, accent), "terang $r,$g,$b/$a")
        }
    }

    @Test fun fixupRescuesAPaletteWhereKeysBlendIntoTheBackground() {
        val bad = KbTheme("buruk", 0xFF202020.toInt(), 0xFF202020.toInt(), 0xFF212121.toInt(), 0xFF303030.toInt(), 0xFF303030.toInt(), 0xFF252525.toInt())
        assertMeetsTargets(Themes.fixup(bad))
    }

    @Test fun fixupLeavesAGoodThemeUntouched() {
        for (i in Themes.builtinIndices) {
            val t = Themes.builtin(i)!!
            assertEquals(t.name, t, Themes.fixup(t))
        }
    }

    @Test fun dynamicIndicesAreNotPureBuiltIns() {
        for (i in Themes.dynamicIndices) assertNull(Themes.builtin(i))
    }
}
