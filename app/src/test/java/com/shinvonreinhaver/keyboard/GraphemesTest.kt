package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.text.Graphemes
import org.junit.Assert.assertEquals
import org.junit.Test

/** Hapus harus membuang satu "karakter" utuh dan tidak pernah menyisakan fragmen emoji atau memecah surrogate. */
class GraphemesTest {
    private fun del(s: String): String = s.substring(0, s.length - Graphemes.backspaceLength(s))

    @Test fun emptyAndPlainText() {
        assertEquals(0, Graphemes.backspaceLength(""))
        assertEquals("halo", del("halo!"))
        assertEquals("", del("a"))
        assertEquals("ab", del("abc"))
    }

    @Test fun singleEmojiWithSurrogatePair() {
        assertEquals("a", del("a\uD83D\uDE00"))
        assertEquals("", del("\uD83D\uDE00"))
    }

    @Test fun zwjFamilyIsDeletedAsOne() {
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals("hai ", del("hai $family"))
        val profession = "\uD83D\uDC69\u200D\uD83D\uDCBB"
        assertEquals("", del(profession))
    }

    @Test fun skinToneModifierStaysWithItsBase() {
        assertEquals("x", del("x\uD83D\uDC4D\uD83C\uDFFD"))
    }

    @Test fun variationSelectorStaysWithItsBase() {
        assertEquals("x", del("x\u270C\uFE0F"))
        assertEquals("", del("\u2764\uFE0F"))
    }

    @Test fun keycapIsOneUnit() {
        assertEquals("a", del("a1\uFE0F\u20E3"))
        assertEquals("a", del("a#\u20E3"))
    }

    @Test fun flagsAreDeletedAsPairs() {
        val id = "\uD83C\uDDEE\uD83C\uDDE9"
        val us = "\uD83C\uDDFA\uD83C\uDDF8"
        assertEquals("", del(id))
        assertEquals(id, del(id + us))
        // jumlah ganjil: hapus satu indikator yang menggantung, bendera sebelumnya tetap utuh
        assertEquals(id + us, del(id + us + "\uD83C\uDDEE"))
    }

    @Test fun tagSequenceFlagIsOneUnit() {
        val england = "\uD83C\uDFF4" + "\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F"
        assertEquals("a", del("a$england"))
    }

    @Test fun combiningAccentIsDeletedAloneLikeAndroid() {
        assertEquals("cafe", del("cafe\u0301"))   // hanya aksen; huruf dasar tetap
        assertEquals("ca", del("caf"))
    }

    @Test fun precomposedAccentIsOneChar() {
        assertEquals("caf", del("caf\u00E9"))
    }

    @Test fun zwjInNonEmojiScriptIsNotMergedIntoEmojiSequence() {
        // Devanagari: क + virama + ZWJ -> hapus satu code point, bukan seluruh klaster
        val s = "\u0915\u094D\u200D"
        assertEquals(1, Graphemes.backspaceLength(s))
    }

    @Test fun crlfIsDeletedTogether() {
        assertEquals("a", del("a\r\n"))
        assertEquals("a\r\n", del("a\r\n\n"))
    }

    @Test fun neverSplitsSurrogatesEvenWhenTailIsCutMidPair() {
        val long = "x".repeat(100) + "\uD83D\uDE00"
        assertEquals(2, Graphemes.backspaceLength(long))
        val fam = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals(fam.length, Graphemes.backspaceLength("y".repeat(70) + fam))
    }

    @Test fun mixedSentenceKeepsEarlierEmoji() {
        val s = "hai \uD83D\uDE00\uD83D\uDC4D"
        assertEquals("hai \uD83D\uDE00", del(s))
    }
}
