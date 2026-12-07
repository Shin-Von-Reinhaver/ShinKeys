package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import com.shinvonreinhaver.keyboard.suggest.AutoCorrector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCorrectorTest {
    private val c = AutoCorrector(listOf("yang", "dengan", "tidak", "saya", "kamu", "sudah", "belum"))

    @Test fun fixesSwappedLetters() = assertEquals("yang", c.correct("yagn", emptyMap()))
    @Test fun fixesMissingLetter() = assertEquals("dengan", c.correct("dngan", emptyMap()))
    @Test fun fixesExtraLetter() = assertEquals("tidak", c.correct("tidaak", emptyMap()))
    @Test fun fixesWrongLetter() = assertEquals("sudah", c.correct("sudsh", emptyMap()))
    @Test fun keepsCase() {
        assertEquals("Tidak", c.correct("Tidaak", emptyMap()))
        assertEquals("TIDAK", c.correct("TIDAAK", emptyMap()))
    }
    @Test fun leavesDictionaryWords() = assertNull(c.correct("yang", emptyMap()))
    @Test fun leavesLearnedWords() = assertNull(c.correct("yagn", mapOf("yagn" to 1)))
    @Test fun leavesShortWords() = assertNull(c.correct("sya", emptyMap()))
    @Test fun leavesWordsWithDigitsOrSymbols() {
        assertNull(c.correct("yag4n", emptyMap()))
        assertNull(c.correct("ya-gn", emptyMap()))
    }
    @Test fun leavesFarWords() = assertNull(c.correct("komputer", emptyMap()))
    @Test fun leavesAmbiguousWords() {
        val amb = AutoCorrector(listOf("kita", "kata"))
        assertNull(amb.correct("kuta", emptyMap()))
    }
    @Test fun requiresSameFirstLetter() = assertNull(c.correct("xudah", emptyMap()))

    @Test fun nameLikeCapitalizedWordsAreSkippedMidSentence() {
        assertNull(c.correct("Yagn", emptyMap(), allowCapitalized = false))
        assertEquals("Yang", c.correct("Yagn", emptyMap(), allowCapitalized = true))
    }

    @Test fun knownDerivedFormsAreNotCorrected() {
        val withForms = AutoCorrector(
            Lexicon.fromRanked(listOf("kerja", "kerjaan")),
            isKnownForm = { it == "kerjain" }
        )
        assertNull(withForms.correct("kerjain", emptyMap()))
        assertEquals("kerjaan", withForms.correct("kerjaam", emptyMap()))
    }

    @Test fun rareCandidatesAreNeverUsedAsCorrections() {
        val lex = Lexicon.fromLines(sequenceOf("tidak\t70", "tidek\t25"))
        val strict = AutoCorrector(lex, minCandidateZipf = 4.0)
        assertEquals("tidak", strict.correct("tidik", emptyMap())) // kandidat langka diabaikan, tidak ambigu
        val loose = AutoCorrector(lex, minCandidateZipf = 0.0)
        assertNull(loose.correct("tidik", emptyMap()))             // tanpa batas: dua kandidat = ambigu
    }

    @Test fun distance() {
        assertTrue(AutoCorrector.distanceIsOne("abcd", "abdc"))
        assertTrue(AutoCorrector.distanceIsOne("abcd", "abd"))
        assertTrue(AutoCorrector.distanceIsOne("abd", "abcd"))
        assertFalse(AutoCorrector.distanceIsOne("abcd", "abcd"))
        assertFalse(AutoCorrector.distanceIsOne("abcd", "badc"))
    }
}
