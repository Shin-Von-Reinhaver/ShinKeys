package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.data.ToolbarItems
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.Key
import com.shinvonreinhaver.keyboard.layout.KeyDescriptions
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layer
import com.shinvonreinhaver.keyboard.layout.LetterArrangement
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.view.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityAndToolbarTest {

    // ---------- toolbar ----------

    @Test fun defaultToolbarShowsCommonActionsAndHidesTheRest() {
        val v = ToolbarItems.visible("", ToolbarItems.DEFAULT_HIDDEN)
        for (id in listOf("emoji", "selectall", "clipboard", "edit", "undo", "redo", "copy", "cut", "paste", "settings")) assertTrue(id in v)
        for (id in listOf("voice", "theme", "wordstyle", "left", "right", "up", "down")) assertFalse(id in v)
    }

    @Test fun hidingAndShowingItems() {
        var csv = ""
        csv = ToolbarItems.setVisible(csv, "translate", false)
        csv = ToolbarItems.setVisible(csv, "emoji", false)
        assertFalse(ToolbarItems.isVisible(csv, "translate"))
        assertFalse(ToolbarItems.isVisible(csv, "emoji"))
        assertTrue(ToolbarItems.isVisible(csv, "clipboard"))
        assertEquals("emoji,translate", csv)          // urutan CSV tetap seperti daftar utama
        csv = ToolbarItems.setVisible(csv, "emoji", true)
        assertEquals("translate", csv)
    }

    @Test fun settingsItemCanNeverBeHidden() {
        assertEquals("", ToolbarItems.setVisible("", "settings", false))
        assertTrue(ToolbarItems.isVisible("settings,emoji", "settings"))      // data lama/rusak pun tidak menyembunyikannya
        assertTrue("settings" in ToolbarItems.visible("", ToolbarItems.all.joinToString(",") { it.id }))
    }

    @Test fun unknownIdsAreIgnored() {
        assertEquals("emoji", ToolbarItems.setVisible("emoji", "tidak_ada", false))
        assertEquals(ToolbarItems.all.size, ToolbarItems.visible("tidak_ada,,  ", "").size)
    }

    @Test fun itemIdsAreUnique() {
        assertEquals(ToolbarItems.all.size, ToolbarItems.all.map { it.id }.toSet().size)
    }

    @Test fun userOrderComesFirstAndNewActionsFollow() {
        val ids = ToolbarItems.ordered("paste,emoji,tidak_ada,paste").map { it.id }
        assertEquals(listOf("paste", "emoji"), ids.take(2))
        assertEquals(ToolbarItems.all.size, ids.size)              // semua aksi tetap ada, tanpa duplikat
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun movingActionsUpAndDown() {
        val start = ToolbarItems.all.map { it.id }.joinToString(",")
        val down = ToolbarItems.move(start, "emoji", 1)
        assertEquals(listOf("selectall", "emoji"), ToolbarItems.ordered(down).map { it.id }.take(2))
        val back = ToolbarItems.move(down, "emoji", -1)
        assertEquals(start, back)
        // di ujung daftar tidak berubah
        assertEquals(start, ToolbarItems.move(start, "emoji", -1))
        assertEquals(start, ToolbarItems.move(start, "settings", 1))
        assertEquals("x", ToolbarItems.move("x", "tidak_ada", 1))
    }

    // ---------- deskripsi tombol untuk TalkBack ----------

    @Test fun specialKeysHaveReadableNames() {
        fun k(t: KeyType) = Key("", t)
        assertEquals("Hapus", KeyDescriptions.describe(k(KeyType.BACKSPACE), 0, true))
        assertEquals("Spasi", KeyDescriptions.describe(k(KeyType.SPACE), 0, true))
        assertEquals("Enter", KeyDescriptions.describe(k(KeyType.ENTER), 0, true))
        assertEquals("Ganti bahasa", KeyDescriptions.describe(k(KeyType.GLOBE), 0, true))
        assertEquals("Shift", KeyDescriptions.describe(k(KeyType.SHIFT), 0, true))
        assertNotEquals(KeyDescriptions.describe(k(KeyType.SHIFT), 0, true), KeyDescriptions.describe(k(KeyType.SHIFT), 1, true))
        assertNotEquals(KeyDescriptions.describe(k(KeyType.SHIFT), 1, true), KeyDescriptions.describe(k(KeyType.SHIFT), 2, true))
    }

    @Test fun lettersDigitsAndSymbolsAreSpokenClearly() {
        assertEquals("huruf a", KeyDescriptions.charName("a", false))
        assertEquals("huruf kapital A", KeyDescriptions.charName("a", true))
        assertEquals("angka 7", KeyDescriptions.charName("7", false))
        assertEquals("koma", KeyDescriptions.charName(",", false))
        assertEquals("titik", KeyDescriptions.charName(".", false))
        assertEquals("tidak dikenal", KeyDescriptions.charName("tidak dikenal", false))   // label tak dikenal dibacakan apa adanya
    }

    @Test fun shiftOnlyCapitalizesOnTheLettersLayer() {
        val a = Key("a")
        assertEquals("huruf kapital A", KeyDescriptions.describe(a, 1, true))
        assertEquals("huruf a", KeyDescriptions.describe(a, 1, false))
    }

    @Test fun everyKeyInEveryLayoutHasANonBlankDescription() {
        val layouts = ArrayList<com.shinvonreinhaver.keyboard.layout.Layout>()
        for (a in 0 until LetterArrangement.count) layouts += Layouts.letters(FieldKind.NORMAL, true, Icon.ENTER, a)
        layouts += Layouts.symbols1(FieldKind.EMAIL, Icon.ENTER)
        layouts += Layouts.symbols2(FieldKind.URL, Icon.ENTER)
        val all = com.shinvonreinhaver.keyboard.layout.LayoutExtras(arrows = true, extended = true, emojiKey = true)
        layouts += Layouts.letters(FieldKind.NORMAL, true, Icon.ENTER, 0, all)
        layouts += Layouts.symbols1(FieldKind.NORMAL, Icon.ENTER, all)
        for (l in layouts) for (row in l.rows) for (key in row.keys) {
            val d = KeyDescriptions.describe(key, 0, Layer.LETTERS == Layer.LETTERS)
            assertTrue("tombol '${key.label}' (${key.type}) tanpa deskripsi", d.isNotBlank())
        }
    }
}
