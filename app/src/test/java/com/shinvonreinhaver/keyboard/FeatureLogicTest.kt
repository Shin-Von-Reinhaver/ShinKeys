package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.data.WordList
import com.shinvonreinhaver.keyboard.layout.Accents
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.LayoutExtras
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.suggest.EmojiSuggest
import com.shinvonreinhaver.keyboard.swipe.SmartHit
import com.shinvonreinhaver.keyboard.text.TextStyles
import com.shinvonreinhaver.keyboard.view.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FeatureLogicTest {

    // ---------- karakter beraksen / popup tahan tombol ----------

    @Test fun vowelsOfferAccentsAfterTheHint() {
        val o = Accents.options("e", "3", showHint = true, accents = true, quickPeriod = true, shifted = false)
        assertEquals("3", o.first())            // simbol kecil tetap yang pertama (perilaku lama saat tahan)
        assertTrue(o.size > 3 && "é" in o && "è" in o)
    }

    @Test fun shiftedAccentsAreUppercase() {
        val o = Accents.options("a", "@", true, true, true, shifted = true)
        assertTrue("Á" in o && "á" !in o)
        assertEquals("@", o.first())            // simbol tidak berubah oleh shift
    }

    @Test fun keysWithoutAlternatesKeepTheOldInstantBehaviour() {
        // satu pilihan saja = tidak ada popup, simbol langsung diketik seperti sebelumnya
        assertEquals(listOf("1"), Accents.options("q", "1", true, true, true, false))
        assertEquals(emptyList<String>(), Accents.options("q", "1", false, true, true, false))
        assertEquals(emptyList<String>(), Accents.options("", null, true, true, true, false))   // tombol khusus
    }

    @Test fun accentsAndQuickPeriodCanBeTurnedOff() {
        assertEquals(listOf("2"), Accents.options("w", "2", true, accents = false, quickPeriod = true, shifted = false))
        assertEquals(emptyList<String>(), Accents.options(".", null, false, true, quickPeriod = false, shifted = false))
        val period = Accents.options(".", null, true, true, quickPeriod = true, shifted = false)
        assertTrue("!" in period && "?" in period && "," in period)
        assertTrue(Accents.options(",", null, true, true, true, false).isNotEmpty())
    }

    @Test fun optionsHaveNoDuplicates() {
        for (c in 'a'..'z') {
            val o = Accents.options(c.toString(), "1", true, true, true, false)
            assertEquals(o.size, o.toSet().size)
        }
    }

    // ---------- gaya teks ----------

    @Test fun everyStyleRoundTripsToPlain() {
        val text = "Halo Dunia 2026, hehe!"
        for (st in TextStyles.Style.values()) {
            val styled = TextStyles.apply(st, text)
            assertEquals(st.name, text, TextStyles.plain(styled))
            if (st != TextStyles.Style.NORMAL) assertNotEquals(text, styled)
        }
    }

    @Test fun nonLettersAreLeftAlone() {
        assertEquals(" ,.!?-_", TextStyles.apply(TextStyles.Style.BOLD, " ,.!?-_"))
        assertEquals("emoji lain 😀".length, TextStyles.apply(TextStyles.Style.NORMAL, "emoji lain 😀").length)
    }

    @Test fun detectAndCycleVisitEveryStyleAndComeBack() {
        var text = "Kata"
        val seen = ArrayList<TextStyles.Style>()
        repeat(TextStyles.Style.values().size) {
            val (st, out) = TextStyles.cycle(text)
            seen += st
            assertEquals(st, TextStyles.detect(out))
            text = out
        }
        assertEquals(TextStyles.Style.values().toSet(), seen.toSet())
        assertEquals("Kata", TextStyles.plain(text))
        assertEquals(TextStyles.Style.NORMAL, TextStyles.detect(text))     // siklus penuh kembali ke teks biasa
    }

    @Test fun italicHAndCircledDigitsUseTheirSpecialCodePoints() {
        assertEquals(0x210E, TextStyles.apply(TextStyles.Style.ITALIC, "h").codePointAt(0))
        assertEquals("h", TextStyles.plain(TextStyles.apply(TextStyles.Style.ITALIC, "h")))
        val c = TextStyles.apply(TextStyles.Style.CIRCLED, "0159")
        assertEquals("0159", TextStyles.plain(c))
        assertEquals(4, c.codePointCount(0, c.length))
    }

    // ---------- prediksi emoji ----------

    @Test fun emojiKeywordsParseAndMatchCaseInsensitively() {
        val e = EmojiSuggest.parse(sequenceOf("# komentar", "senyum, smile\tE1 E2", "", "rusak tanpa tab", "cinta,love\tE3", "x\tE4"))
        assertEquals(listOf("E1"), e.suggest("Senyum"))
        assertEquals(listOf("E1", "E2"), e.suggest("smile", 2))
        assertEquals(listOf("E3"), e.suggest("LOVE"))
        assertEquals(emptyList<String>(), e.suggest("tidakada"))
        assertEquals(emptyList<String>(), e.suggest("x"))           // kunci 1 huruf diabaikan
        assertEquals(4, e.size)
    }

    @Test fun shippedEmojiKeywordFileIsWellFormed() {
        val f = listOf(File("src/main/assets/emoji_keywords.txt"), File("app/src/main/assets/emoji_keywords.txt")).first { it.exists() }
        val e = EmojiSuggest.parse(f.readLines().asSequence())
        assertTrue("kata kunci terlalu sedikit: ${e.size}", e.size > 100)
        for (w in listOf("senyum", "smile", "kucing", "cat", "terimakasih", "thanks")) assertTrue(w, e.suggest(w).isNotEmpty())
        // setiap entri berisi emoji sungguhan (bukan teks biasa)
        for (line in f.readLines().filter { it.isNotBlank() && !it.startsWith("#") }) {
            val emojis = line.substringAfter('\t').trim().split(' ')
            assertTrue(line, emojis.all { it.codePointAt(0) > 0x2000 })
        }
    }

    // ---------- daftar kata terlarang ----------

    @Test fun wordListNormalizesDeduplicatesAndFilters() {
        val w = WordList()
        assertTrue(w.add(" Jelek ")); assertTrue(w.add("jelek")); assertTrue(w.add("buruk"))
        assertFalse(w.add("a")); assertFalse(w.add("kata dua")); assertFalse(w.add("x1"))
        assertEquals(2, w.size)
        assertTrue(w.contains("JELEK"))
        assertEquals(listOf("buruk"), w.list("bur"))
        assertTrue(w.remove("Buruk")); assertFalse(w.remove("buruk"))
        assertEquals(w.list(), WordList.parse(w.serialize()).list())
    }

    @Test fun wordListHasALimit() {
        val w = WordList()
        for (i in 0 until WordList.MAX) assertTrue(w.add("kata" + ('a' + i / 26 / 26 % 26) + ('a' + i / 26 % 26) + ('a' + i % 26)))
        assertFalse(w.add("tambahanbaru"))
    }

    // ---------- smart key-hit ----------

    @Test fun smartHitKeepsTheNearestKeyWhenItCanContinueTheWord() {
        val c = listOf(SmartHit.Candidate('a', 5f), SmartHit.Candidate('s', 9f))
        assertEquals('a', SmartHit.pick(c, 10f) { true })
    }

    @Test fun smartHitPrefersANearbyKeyThatContinuesTheWord() {
        val c = listOf(SmartHit.Candidate('a', 5f), SmartHit.Candidate('s', 9f), SmartHit.Candidate('d', 40f))
        assertEquals('s', SmartHit.pick(c, 10f) { it == 's' })
        assertEquals('a', SmartHit.pick(c, 2f) { it == 's' })       // terlalu jauh dari yang terdekat: tidak dipindah
        assertEquals('a', SmartHit.pick(c, 10f) { false })          // tidak ada yang cocok: tetap yang terdekat
        assertEquals(null, SmartHit.pick(emptyList(), 10f) { true })
    }

    // ---------- tata letak tambahan ----------

    private fun bottom(extras: LayoutExtras) = Layouts.letters(FieldKind.NORMAL, false, Icon.ENTER, 0, extras).rows[3]

    @Test fun bottomRowKeepsItsFullWidthWithExtraKeys() {
        for (extras in listOf(LayoutExtras(), LayoutExtras(extended = true), LayoutExtras(emojiKey = true), LayoutExtras(extended = true, emojiKey = true))) {
            val row = bottom(extras)
            assertEquals(10f, row.keys.sumOf { it.weight.toDouble() }.toFloat(), 0.001f)
        }
    }

    @Test fun extrasAddTheExpectedKeys() {
        val types = { e: LayoutExtras -> bottom(e).keys.map { it.type } }
        assertFalse(KeyType.EMOJI in types(LayoutExtras()))
        assertTrue(KeyType.EMOJI in types(LayoutExtras(emojiKey = true)))
        val ext = types(LayoutExtras(extended = true))
        assertTrue(ext.indexOf(KeyType.ARROW_LEFT) < ext.indexOf(KeyType.SPACE) && ext.indexOf(KeyType.SPACE) < ext.indexOf(KeyType.ARROW_RIGHT))
    }

    @Test fun arrowRowIsShorterAndOnlyAddedWhenAsked() {
        val none = Layouts.letters(FieldKind.NORMAL, false, Icon.ENTER, 0, LayoutExtras())
        val with = Layouts.letters(FieldKind.NORMAL, false, Icon.ENTER, 0, LayoutExtras(arrows = true))
        assertEquals(none.rows.size + 1, with.rows.size)
        val arrows = with.rows.last()
        assertEquals(KeyboardMetrics.ARROW_ROW_FACTOR, arrows.height, 0f)
        assertEquals(setOf(KeyType.ARROW_UP, KeyType.ARROW_DOWN, KeyType.ARROW_LEFT, KeyType.ARROW_RIGHT), arrows.keys.map { it.type }.toSet())
        assertTrue(none.rows.all { it.height == 1f })
        assertNotEquals(none.signature, with.signature)
    }

    @Test fun symbolLayersAlsoGetTheExtras() {
        val ex = LayoutExtras(arrows = true, emojiKey = true)
        assertEquals(5, Layouts.symbols1(FieldKind.NORMAL, Icon.ENTER, ex).rows.size)
        assertTrue(Layouts.symbols2(FieldKind.NORMAL, Icon.ENTER, ex).rows[3].keys.any { it.type == KeyType.EMOJI })
    }

    @Test fun fractionalRowsAreUsedForHeight() {
        val rows = 4f + KeyboardMetrics.ARROW_ROW_FACTOR
        val key = KeyboardMetrics.keyDp(50, rows, 900f, KeyboardMetrics.CHROME_DP)
        assertEquals(50f, key, 0.001f)
        assertEquals(rows * 50f + KeyboardMetrics.GRID_PAD_DP, KeyboardMetrics.gridHeightDp(key, rows), 0.001f)
    }

    @Test fun hidingBarsGivesTheKeyboardMoreRoomOnShortScreens() {
        val withBars = KeyboardMetrics.keyDp(80, 4f, 400f, KeyboardMetrics.chromeDp(true, true))
        val noBars = KeyboardMetrics.keyDp(80, 4f, 400f, KeyboardMetrics.chromeDp(false, false))
        assertTrue(noBars > withBars)
        assertEquals(KeyboardMetrics.TOOLBAR_DP, KeyboardMetrics.chromeDp(true, false), 0f)
        assertEquals(0f, KeyboardMetrics.chromeDp(false, false), 0f)
    }
}
