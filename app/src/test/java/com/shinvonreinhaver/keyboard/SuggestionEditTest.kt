package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.suggest.EditTarget
import com.shinvonreinhaver.keyboard.suggest.Suggestion
import com.shinvonreinhaver.keyboard.suggest.SuggestionEdit
import com.shinvonreinhaver.keyboard.suggest.WordContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Menguji penggantian rentang kata saat saran dipilih, dengan editor simulasi yang mengikuti kontrak InputConnection. */
class SuggestionEditTest {

    /** Editor simulasi: teks + seleksi [selStart, selEnd). deleteSurroundingText dihitung dari tepi seleksi, seperti Android. */
    private class FakeEditor(var text: String, var selStart: Int, var selEnd: Int = selStart) : EditTarget {
        var composingFinished = 0
        var batchDepth = 0
        override fun textBefore(n: Int) = text.substring(maxOf(0, selStart - n), selStart)
        override fun textAfter(n: Int) = text.substring(selEnd, minOf(text.length, selEnd + n))
        override fun hasSelection() = selEnd > selStart
        override fun finishComposing() { composingFinished++ }
        override fun beginBatch() { batchDepth++ }
        override fun endBatch() { batchDepth-- }
        override fun deleteAround(before: Int, after: Int) {
            val a = minOf(after, text.length - selEnd)
            val b = minOf(before, selStart)
            text = text.substring(0, selStart - b) + text.substring(selStart, selEnd) + text.substring(selEnd + a)
            selEnd -= b
            selStart -= b
        }
        override fun commit(text: String) {
            this.text = this.text.substring(0, selStart) + text + this.text.substring(selEnd)
            selStart += text.length
            selEnd = selStart
        }
        fun render() = text.substring(0, selStart) + "|" + text.substring(selEnd)
    }

    /** "mema|jin" -> editor dengan kursor di posisi '|'. */
    private fun editor(marked: String): FakeEditor {
        val i = marked.indexOf('|')
        return FakeEditor(marked.removeRange(i, i + 1), i)
    }

    private fun suggestionsFor(e: FakeEditor, candidates: List<String>, capitalizeFirst: Boolean = false): List<Suggestion> {
        val ctx = WordContext(e.textBefore(64), e.textAfter(SuggestionEdit.AFTER_WINDOW))
        return SuggestionEdit.wordSuggestions(ctx, candidates, capitalizeFirst)
    }

    // ---------- kasus wajib ----------

    @Test fun midWordSuggestionReplacesWholeWordWithoutLeftoverSuffix() {
        val e = editor("mema|jin")
        val s = suggestionsFor(e, listOf("memakan")).first()
        assertTrue(SuggestionEdit.apply(e, s, allowTrailingSpace = true))
        assertEquals("memakan|", e.render())
    }

    @Test fun midWordWithRealLexiconCandidate() {
        val lex = TestData.lang("id")
        val e = editor("mema|jin")
        val ctx = WordContext(e.textBefore(64), e.textAfter(SuggestionEdit.AFTER_WINDOW))
        val found = lex.suggester.suggest(ctx.prefix, emptyMap(), 30, null)
        assertTrue("memakan harus menjadi kandidat awalan 'mema': $found", "memakan" in found)
        val s = SuggestionEdit.wordSuggestions(ctx, found, false).first { it.text == "memakan" }
        assertTrue(SuggestionEdit.apply(e, s, true))
        assertEquals("memakan|", e.render())
    }

    // ---------- posisi kursor ----------

    @Test fun cursorAtWordEndKeepsNormalBehaviourAndAddsSpace() {
        val e = editor("mema|")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("memakan |", e.render())
    }

    @Test fun cursorAtWordEndWithoutSpacePreference() {
        val e = editor("mema|")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), false))
        assertEquals("memakan|", e.render())
    }

    @Test fun existingSpaceAfterWordIsNotDoubled() {
        val e = editor("mema| kita")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("memakan| kita", e.render())
    }

    @Test fun punctuationAfterWordGetsNoSpaceBeforeIt() {
        val e = editor("mema|, kita")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("memakan|, kita", e.render())
    }

    @Test fun surroundingTextAndPunctuationArePreserved() {
        val e = editor("Saya mema|jin besok, ya.")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("Saya memakan| besok, ya.", e.render())
    }

    @Test fun cursorAtWordStartInsertsNextWordPredictionAndKeepsFollowingWord() {
        val e = editor("kata |jin")
        val s = suggestionsFor(e, listOf("makan")).first()
        assertEquals(0, s.replaceAfter)
        assertTrue(SuggestionEdit.apply(e, s, true))
        assertEquals("kata makan |jin", e.render())
    }

    @Test fun cursorBetweenFirstLetterAndRest() {
        val e = editor("m|ajin")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("makan")).first(), true))
        assertEquals("makan|", e.render())
    }

    @Test fun cursorBeforeLastLetter() {
        val e = editor("memaji|n")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memajukan")).first(), true))
        assertEquals("memajukan|", e.render())
    }

    @Test fun emojiOnEitherSideIsKept() {
        val e = editor("\uD83D\uDE00mema|jin\uD83D\uDE00")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("\uD83D\uDE00memakan|\uD83D\uDE00", e.render())
    }

    @Test fun apostropheIsPartOfWord() {
        val ctx = WordContext("saya don", "'t tahu")
        assertEquals("don", ctx.prefix)
        assertEquals("'t", ctx.suffix)
        assertTrue(ctx.insideWord)
    }

    @Test fun multiLineTextKeepsOtherLines() {
        val e = editor("baris satu\nmema|jin\nbaris tiga")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals("baris satu\nmemakan|\nbaris tiga", e.render())
    }

    // ---------- keadaan basi ----------

    @Test fun staleSuggestionAfterCursorMovedDoesNotChangeText() {
        val e = editor("mema|jin")
        val s = suggestionsFor(e, listOf("memakan")).first()
        e.selStart = 5; e.selEnd = 5                      // kursor dipindah ke "memaj|in"
        assertFalse(SuggestionEdit.apply(e, s, true))
        assertEquals("memaj|in", e.render())
    }

    @Test fun staleSuggestionAfterMoreTypingDoesNotChangeText() {
        val e = editor("mema|jin")
        val s = suggestionsFor(e, listOf("memakan")).first()
        e.commit("x")                                      // pengguna mengetik lagi sebelum memilih saran
        assertFalse(SuggestionEdit.apply(e, s, true))
        assertEquals("memax|jin", e.render())
    }

    @Test fun selectedTextIsNeverReplacedBySuggestion() {
        val e = FakeEditor("memajin", 4, 6)                // "ji" terpilih
        val s = Suggestion("memakan", 4, false, false, replaceAfter = 3, expectBefore = "mema", expectAfter = "jin")
        assertFalse(SuggestionEdit.apply(e, s, true))
        assertEquals("memajin", e.text)
    }

    @Test fun composingRegionIsFinishedBeforeEditing() {
        val e = editor("mema|jin")
        assertTrue(SuggestionEdit.apply(e, suggestionsFor(e, listOf("memakan")).first(), true))
        assertEquals(1, e.composingFinished)
        assertEquals(0, e.batchDepth)
    }

    @Test fun batchEditIsAlwaysClosed() {
        val e = object : EditTarget by editor("mema|jin") {
            var depth = 0
            override fun beginBatch() { depth++ }
            override fun endBatch() { depth-- }
            override fun commit(text: String) { throw IllegalStateException("editor error") }
        }
        val s = Suggestion("memakan", 4, false, false, replaceAfter = 3, expectBefore = "mema", expectAfter = "jin")
        try { SuggestionEdit.apply(e, s, true) } catch (_: IllegalStateException) {}
        assertEquals(0, e.depth)
    }

    @Test fun clipboardSuggestionPastesWithoutReplacingAnything() {
        val e = editor("halo |")
        val s = Suggestion("teks salinan", 0, false, false, "Tempel: teks salinan")
        assertTrue(SuggestionEdit.apply(e, s, true))
        assertEquals("halo teks salinan|", e.render())
    }

    // ---------- WordContext ----------

    @Test fun wordContextAtStartMiddleEnd() {
        assertEquals("" to "jin", WordContext("", "jin").let { it.prefix to it.suffix })
        assertEquals("mema" to "jin", WordContext("mema", "jin").let { it.prefix to it.suffix })
        assertEquals("memajin" to "", WordContext("memajin", "").let { it.prefix to it.suffix })
        assertFalse(WordContext("memajin", "").insideWord)
        assertFalse(WordContext("", "jin").insideWord)
    }

    @Test fun wordContextStopsAtSpacesPunctuationAndDigits() {
        assertEquals("", WordContext("mema", " jin").suffix)
        assertEquals("", WordContext("mema", ",jin").suffix)
        assertEquals("", WordContext("mema", "1jin").suffix)
        assertEquals("mema", WordContext("saya mema", "").prefix)
        assertEquals("", WordContext("saya 123", "").prefix)
    }
}
