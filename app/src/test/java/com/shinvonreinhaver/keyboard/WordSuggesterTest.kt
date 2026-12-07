package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.BigramModel
import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import com.shinvonreinhaver.keyboard.suggest.WordSuggester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordSuggesterTest {
    private val lex = Lexicon.fromLines(
        sequenceOf("halo\t60", "hari\t68", "harga\t62", "saya\t75", "satu\t70", "sama\t66", "salah\t60", "kopi\t45")
    )
    private val bi = BigramModel.fromLines(sequenceOf("salah satu 50", "<s> halo 20", "saya sama 3"))
    private val s = WordSuggester(lex, bi)

    @Test fun prefixOrderedByFrequency() {
        assertEquals(listOf("hari", "harga", "halo"), s.suggest("ha", emptyMap()))
    }

    @Test fun oftenUsedLearnedWordOutranksRarerDictionaryWordsButNotMuchMoreCommonOnes() {
        val r = s.suggest("ha", mapOf("hasil" to 20))
        assertEquals(listOf("hari", "hasil", "harga"), r)
    }

    @Test fun learnedWordDoesNotBeatFarMoreCommonWordWhenSeenOnce() {
        val r = s.suggest("sa", mapOf("sambal" to 1))
        assertEquals("saya", r.first())
    }

    @Test fun exactWordIsNotSuggested() {
        assertEquals(emptyList<String>(), s.suggest("harga", emptyMap()))
    }

    @Test fun matchesCase() {
        assertEquals("Hari", s.suggest("Ha", emptyMap()).first())
        assertEquals("HARI", s.suggest("HA", emptyMap()).first())
    }

    @Test fun bigramContextPromotesLikelyContinuation() {
        assertEquals("satu", s.suggest("sa", emptyMap(), 3, "salah").first())
        assertEquals("saya", s.suggest("sa", emptyMap(), 3, null).first())
    }

    @Test fun nextWordUsesBigramThenLearnedThenFrequent() {
        assertEquals("halo", s.suggest("", emptyMap(), 3, "<s>").first())
        val r = s.suggest("", mapOf("kopi" to 9), 3, null)
        assertTrue("kata dipelajari harus ikut: $r", r.contains("kopi"))
        assertEquals(3, r.size)
    }

    @Test fun usefulWithoutAnyContext() {
        assertTrue(s.suggest("", emptyMap(), 3, null).isNotEmpty())
    }

    @Test fun seedListConstructorKeepsOrder() {
        val seeded = WordSuggester(listOf("halo", "hari", "harga"))
        assertEquals(listOf("halo", "hari", "harga"), seeded.suggest("ha", emptyMap()))
    }
}
