package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.lexicon.BigramModel
import com.shinvonreinhaver.keyboard.lexicon.Lexicon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LexiconTest {
    private val lex = Lexicon.fromLines(
        sequenceOf("# komentar", "halo\t50", "hari\t60", "harga\t55", "saya\t70", "", "rusak\tabc", "kopi\t40")
    )

    @Test fun parsesLinesAndIgnoresBadOnes() {
        assertEquals(5, lex.size)
        assertEquals(6.0, lex.zipf("hari"), 1e-9)
        assertEquals(0.0, lex.zipf("rusak"), 1e-9)
    }

    @Test fun containsUsesExactMatch() {
        assertTrue(lex.contains("saya"))
        assertFalse(lex.contains("say"))
        assertFalse(lex.contains("sayaa"))
    }

    @Test fun prefixRangeCoversExactlyMatchingWords() {
        val r = lex.prefixRange("ha")
        assertEquals(setOf("halo", "hari", "harga"), r.map { lex.word(it) }.toSet())
        assertTrue(lex.prefixRange("zzz").isEmpty())
        assertEquals(1, lex.prefixRange("harga").count())
    }

    @Test fun firstLetterBucketsAndTopWords() {
        assertEquals(3, lex.indicesByFirstLetter('h').size)
        assertEquals(0, lex.indicesByFirstLetter('7').size)
        assertEquals(listOf("saya", "hari"), lex.topWords(2))
    }

    @Test fun duplicateKeepsHigherZipf() {
        val l = Lexicon.fromLines(sequenceOf("kata\t40", "kata\t55"))
        assertEquals(5.5, l.zipf("kata"), 1e-9)
    }

    @Test fun bigramModelCountsAndBonus() {
        val b = BigramModel.fromLines(sequenceOf("<s> saya 10", "saya mau 4", "saya suka 2", "jelek"))
        assertEquals(4, b.count("saya", "mau"))
        assertEquals(0, b.count("saya", "makan"))
        assertEquals(listOf("mau", "suka"), b.successors("saya").map { it.first })
        assertTrue(b.bonus("saya", "mau") > b.bonus("saya", "suka"))
        assertEquals(0.0, b.bonus("saya", "makan"), 1e-9)
        assertEquals(0.0, b.bonus(null, "mau"), 1e-9)
    }
}
