package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.layout.BottomRowBalance
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.LayoutExtras
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.layout.QuickPlacement
import com.shinvonreinhaver.keyboard.layout.Row
import com.shinvonreinhaver.keyboard.view.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spasi harus tepat di tengah baris bawah untuk semua kombinasi tombol, dan pilihan penempatan harus dihormati. */
class BottomRowTest {
    private fun bottom(extras: LayoutExtras, kind: FieldKind = FieldKind.NORMAL): Row =
        Layouts.letters(kind, false, Icon.ENTER, 0, extras).rows[3]

    private fun centerOffset(row: Row): Float {
        val i = row.keys.indexOfFirst { it.type == KeyType.SPACE }
        val left = row.keys.subList(0, i).sumOf { it.weight.toDouble() }.toFloat()
        val right = row.keys.subList(i + 1, row.keys.size).sumOf { it.weight.toDouble() }.toFloat()
        return left - right
    }

    private val all = QuickPlacement.COUNT

    @Test fun spaceIsCenteredForEveryCombination() {
        for (kind in FieldKind.values()) for (ext in listOf(false, true)) for (l in 0 until all) for (e in 0 until all) {
            val row = bottom(LayoutExtras(extended = ext, langPlace = l, emojiPlace = e), kind)
            assertEquals("kind=$kind ext=$ext lang=$l emoji=$e", 0f, centerOffset(row), 0.001f)
            assertEquals(10f, row.keys.sumOf { it.weight.toDouble() }.toFloat(), 0.001f)
        }
    }

    @Test fun spaceAndKeysStayUsableForEveryCombination() {
        for (ext in listOf(false, true)) for (l in 0 until all) for (e in 0 until all) {
            val row = bottom(LayoutExtras(extended = ext, langPlace = l, emojiPlace = e))
            val space = row.keys.first { it.type == KeyType.SPACE }.weight
            assertTrue("spasi terlalu sempit ($space) ext=$ext l=$l e=$e", space >= 2f - 0.001f)
            for (k in row.keys) assertTrue("tombol ${k.type} terlalu sempit (${k.weight}) ext=$ext l=$l e=$e", k.weight >= 0.6f)
        }
    }

    @Test fun defaultLayoutIsCenteredAndKeepsSpaceWidth() {
        val row = bottom(LayoutExtras())
        assertEquals(0f, centerOffset(row), 0.001f)
        assertEquals(4f, row.keys.first { it.type == KeyType.SPACE }.weight, 0.001f)
        assertEquals(listOf(KeyType.SYMBOLS, KeyType.CHAR, KeyType.GLOBE, KeyType.SPACE, KeyType.CHAR, KeyType.ENTER), row.keys.map { it.type })
    }

    @Test fun legacyEmojiKeyStillAddsEmojiOnTheLeft() {
        val types = bottom(LayoutExtras(emojiKey = true)).keys.map { it.type }
        assertEquals(listOf(KeyType.SYMBOLS, KeyType.CHAR, KeyType.EMOJI, KeyType.GLOBE, KeyType.SPACE, KeyType.CHAR, KeyType.ENTER), types)
    }

    @Test fun emojiReplacesCommaWithoutAddingAKey() {
        val row = bottom(LayoutExtras(langPlace = QuickPlacement.LEFT, emojiPlace = QuickPlacement.REPLACE_COMMA))
        val types = row.keys.map { it.type }
        assertEquals(listOf(KeyType.SYMBOLS, KeyType.EMOJI, KeyType.GLOBE, KeyType.SPACE, KeyType.CHAR, KeyType.ENTER), types)
        assertFalse(row.keys.any { it.label == "," })
    }

    @Test fun languageReplacesPeriod() {
        val row = bottom(LayoutExtras(langPlace = QuickPlacement.REPLACE_PERIOD))
        val i = row.keys.indexOfFirst { it.type == KeyType.SPACE }
        assertEquals(KeyType.GLOBE, row.keys[i + 1].type)
        assertEquals(1, row.keys.count { it.type == KeyType.GLOBE })
        assertFalse(row.keys.any { it.label == "." })
    }

    @Test fun rightPlacementPutsKeysAfterTheSpace() {
        val row = bottom(LayoutExtras(langPlace = QuickPlacement.RIGHT, emojiPlace = QuickPlacement.RIGHT))
        val i = row.keys.indexOfFirst { it.type == KeyType.SPACE }
        assertEquals(listOf(KeyType.EMOJI, KeyType.GLOBE, KeyType.CHAR, KeyType.ENTER), row.keys.drop(i + 1).map { it.type })
    }

    @Test fun hiddenKeysAreRemoved() {
        val none = bottom(LayoutExtras(langPlace = QuickPlacement.HIDDEN, emojiPlace = QuickPlacement.HIDDEN))
        assertFalse(none.keys.any { it.type == KeyType.GLOBE || it.type == KeyType.EMOJI })
    }

    @Test fun bothButtonsAreNeverDuplicatedOrLostOnConflict() {
        for (p in listOf(QuickPlacement.REPLACE_COMMA, QuickPlacement.REPLACE_PERIOD)) {
            val types = bottom(LayoutExtras(langPlace = p, emojiPlace = p)).keys.map { it.type }
            assertEquals(1, types.count { it == KeyType.GLOBE })
            assertEquals(1, types.count { it == KeyType.EMOJI })
        }
    }

    @Test fun emailAndUrlFieldsKeepTheirRequiredKey() {
        val email = bottom(LayoutExtras(langPlace = QuickPlacement.REPLACE_COMMA), FieldKind.EMAIL)
        assertTrue(email.keys.any { it.label == "@" })
        assertEquals(1, email.keys.count { it.type == KeyType.GLOBE })
        val url = bottom(LayoutExtras(emojiPlace = QuickPlacement.REPLACE_COMMA), FieldKind.URL)
        assertTrue(url.keys.any { it.label == "/" })
        assertEquals(1, url.keys.count { it.type == KeyType.EMOJI })
    }

    @Test fun invalidPlacementFallsBackSafely() {
        val row = bottom(LayoutExtras(langPlace = 99, emojiPlace = -4))
        assertEquals(1, row.keys.count { it.type == KeyType.GLOBE })
        assertEquals(0, row.keys.count { it.type == KeyType.EMOJI })
    }

    @Test fun balanceHandlesDegenerateInput() {
        val r = BottomRowBalance.balance(emptyList(), listOf(1f, 1.5f))
        assertEquals(7.5f, r.space, 0.001f)
        val b = BottomRowBalance.balance(listOf(1.5f, 1f, 1f), listOf(1f, 1.5f))
        assertEquals(b.left.sum(), b.right.sum(), 0.001f)
        assertEquals(4f, b.space, 0.001f)
    }
}
