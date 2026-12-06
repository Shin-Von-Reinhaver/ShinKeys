package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.suggest.WordSuggester
import org.junit.Assert.assertEquals
import org.junit.Test

class WordSuggesterTest {
    private val s = WordSuggester(listOf("halo", "hari", "harga", "saya"))

    @Test fun seedPrefix() {
        assertEquals(listOf("halo", "hari", "harga"), s.suggest("ha", emptyMap()))
    }

    @Test fun learnedWordsComeFirst() {
        assertEquals(listOf("hasil", "halo", "hari"), s.suggest("ha", mapOf("hasil" to 5)))
    }

    @Test fun exactWordIsNotSuggested() {
        assertEquals(emptyList<String>(), s.suggest("harga", emptyMap()))
    }

    @Test fun matchesCase() {
        assertEquals("Halo", s.suggest("Ha", emptyMap()).first())
        assertEquals("HALO", s.suggest("HA", emptyMap()).first())
    }

    @Test fun emptyPrefixUsesLearnedThenSeed() {
        assertEquals(listOf("kopi", "halo", "hari"), s.suggest("", mapOf("kopi" to 3)))
    }
}
