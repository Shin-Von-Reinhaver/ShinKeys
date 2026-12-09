package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layout
import com.shinvonreinhaver.keyboard.layout.LetterArrangement
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.view.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutsTest {
    private fun letters(a: Int, numberRow: Boolean = false): Layout = Layouts.letters(FieldKind.NORMAL, numberRow, Icon.ENTER, a)

    @Test fun everyArrangementHasEachLetterExactlyOnce() {
        for (a in 0 until LetterArrangement.count) {
            val got = letters(a).rows.flatMap { it.keys }
                .filter { it.type == KeyType.CHAR && it.label.length == 1 && it.label[0].isLetter() }
                .map { it.label }.sorted()
            assertEquals("susunan ${LetterArrangement.names[a]}", ('a'..'z').map { it.toString() }, got)
        }
    }

    @Test fun letterRowsFillTheFullWidth() {
        for (a in 0 until LetterArrangement.count) for (row in letters(a).rows.take(3)) {
            val total = row.indent * 2 + row.keys.sumOf { it.weight.toDouble() }.toFloat()
            assertEquals("susunan ${LetterArrangement.names[a]}", 10f, total, 0.001f)
        }
    }

    @Test fun mirroredKeyIsTheLastKeyOfTheLeftHalf() {
        // mode split menggandakan tombol ini ke belahan kanan; harus tepat di batas belahan
        for (a in 0 until LetterArrangement.count) {
            val rows = letters(a).rows
            assertEquals(-1, rows[0].keys.indexOfFirst { it.mirror })
            for (row in rows.subList(1, 3)) assertEquals(row.splitAfter - 1, row.keys.indexOfFirst { it.mirror })
        }
    }

    @Test fun qwertyIsUnchangedFromTheOriginalLayout() {
        val rows = letters(0).rows
        assertEquals("qwertyuiop", rows[0].keys.joinToString("") { it.label })
        assertEquals("1234567890", rows[0].keys.joinToString("") { it.hint ?: "" })
        assertEquals(0f, rows[0].indent, 0f)
        assertEquals("asdfghjkl", rows[1].keys.joinToString("") { it.label })
        assertEquals("@#\$_&-+()", rows[1].keys.joinToString("") { it.hint ?: "" })
        assertEquals(0.5f, rows[1].indent, 0f)
        assertEquals("g", rows[1].keys.first { it.mirror }.label)
        val r3 = rows[2].keys
        assertEquals(KeyType.SHIFT, r3.first().type)
        assertEquals(KeyType.BACKSPACE, r3.last().type)
        assertEquals("zxcvbnm", r3.drop(1).dropLast(1).joinToString("") { it.label })
        assertEquals("\\%*\"':;", r3.drop(1).dropLast(1).joinToString("") { it.hint ?: "" })
        assertEquals("v", r3.first { it.mirror }.label)
    }

    @Test fun numberRowAddsOneRowForEveryArrangement() {
        for (a in 0 until LetterArrangement.count) assertEquals(letters(a).rows.size + 1, letters(a, true).rows.size)
    }

    @Test fun differentArrangementsProduceDifferentSignatures() {
        val sigs = (0 until LetterArrangement.count).map { letters(it).signature }
        assertEquals(sigs.size, sigs.toSet().size)     // dipakai KeyboardView untuk tahu susunan tombol berubah
        assertEquals(letters(0).signature, letters(0).signature)
    }

    @Test fun outOfRangeArrangementFallsBackSafely() {
        assertTrue(letters(99).rows.isNotEmpty())
        assertTrue(letters(-3).rows.isNotEmpty())
    }
}
