package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.settings.SettingsPalette
import com.shinvonreinhaver.keyboard.theme.Themes
import com.shinvonreinhaver.keyboard.view.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Pagar kualitas antarmuka: tidak ada emoji sebagai ikon, ikon tombol utama, dan kontras warna WCAG. */
class UiQualityTest {

    // ---------- tanpa emoji sebagai ikon UI ----------

    private fun srcRoot(): File = listOf("src/main", "app/src/main").map(::File).first { it.exists() }

    private fun isEmojiCodePoint(cp: Int) =
        cp in 0x1F000..0x1FAFF || cp == 0xFE0F || cp == 0x200D || (cp in 0x2600..0x27BF && cp != 0x2713)

    private fun hasEmoji(text: String): Boolean {
        // karakter langsung
        if (text.codePoints().anyMatch { isEmojiCodePoint(it) }) return true
        // escape unicode di source: \uD83D\uDE00 (surrogate), \uFE0F, \u200D, \u2600..\u27BF
        val esc = Regex("\\\\u([0-9A-Fa-f]{4})")
        for (m in esc.findAll(text)) {
            val v = m.groupValues[1].toInt(16)
            if (v in 0xD800..0xDFFF || v == 0xFE0F || v == 0x200D || (v in 0x2600..0x27BF && v != 0x2713)) return true
        }
        return false
    }

    @Test fun onlyTheEmojiDataFileContainsEmoji() {
        val files = srcRoot().walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()
        assertTrue(files.size > 20)
        val offenders = files.filter { it.name != "EmojiData.kt" && hasEmoji(it.readText()) }.map { it.name }
        assertTrue("emoji tersisa di file UI: $offenders", offenders.isEmpty())
        // dan data emoji untuk diketik pengguna tetap ada
        val data = files.first { it.name == "EmojiData.kt" }.readText()
        assertTrue(data.codePoints().filter { it in 0x1F300..0x1FAFF }.count() > 250)
    }

    @Test fun emojiCategoryTabsAreTextNotEmoji() {
        val names = Class.forName("com.shinvonreinhaver.keyboard.view.EmojiData")
            .getDeclaredMethod("getCategories").invoke(
                Class.forName("com.shinvonreinhaver.keyboard.view.EmojiData").getField("INSTANCE").get(null)
            ) as List<*>
        for (c in names) {
            val label = (c as Pair<*, *>).first as String
            assertFalse("tab '$label' tidak boleh berisi emoji", hasEmoji(label))
            assertTrue(label.all { it.isLetter() })
        }
    }

    @Test fun mainKeysUseCustomIconsInEveryLayout() {
        val layouts = listOf(
            Layouts.letters(FieldKind.NORMAL, false, Icon.ENTER),
            Layouts.letters(FieldKind.NORMAL, true, Icon.SEARCH),
            Layouts.letters(FieldKind.EMAIL, false, Icon.NEXT),
            Layouts.letters(FieldKind.URL, true, Icon.SEND),
            Layouts.symbols1(FieldKind.NORMAL, Icon.CHECK),
            Layouts.symbols2(FieldKind.NORMAL, Icon.ENTER)
        )
        for (l in layouts) for (row in l.rows) for (k in row.keys) {
            when (k.type) {
                KeyType.SHIFT, KeyType.BACKSPACE, KeyType.GLOBE, KeyType.ENTER -> {
                    assertNotNull("tombol ${k.type} harus punya ikon", k.icon)
                    assertEquals("", k.label)
                }
                else -> assertFalse("label '${k.label}' tidak boleh emoji", hasEmoji(k.label))
            }
        }
    }

    // ---------- kontras ----------

    @Test fun builtInThemesMeetContrastTargets() {
        for (i in Themes.builtinIndices) {
            val t = Themes.builtin(i)!!
            assertTrue("${t.name}: teks/tombol", Themes.contrast(t.text, t.key) >= 7.0)
            assertTrue("${t.name}: teks/tombol khusus", Themes.contrast(t.text, t.keySpecial) >= 4.5)
            assertTrue("${t.name}: simbol kecil/tombol", Themes.contrast(t.hint, t.key) >= 3.0)
            assertTrue("${t.name}: label di atas aksen", Themes.contrast(Themes.onColor(t.accent), t.accent) >= 4.5)
            assertTrue("${t.name}: tombol terlihat dari latar", Themes.contrast(t.key, t.bg) >= 1.15)
            assertTrue("${t.name}: tombol khusus terlihat dari latar", Themes.contrast(t.keySpecial, t.bg) >= 1.15)
            assertTrue("${t.name}: aksen terlihat dari latar", Themes.contrast(t.accent, t.bg) >= 3.0)
        }
        assertEquals(null, Themes.builtin(4))
    }

    @Test fun themeListIsConsistent() {
        // setiap tema tampil tepat satu kali di pemilih, Custom (4) tetap indeks 4, dan semua punya nama
        assertEquals(Themes.names.indices.toSet(), Themes.order.toSet())
        assertEquals(Themes.order.size, Themes.order.toSet().size)
        // selain tema bawaan murni: hanya Custom (4) dan tema dinamis dari warna sistem
        assertEquals(setOf(4) + Themes.dynamicIndices.toSet(), Themes.order.toSet() - Themes.builtinIndices.toSet())
        for (i in Themes.builtinIndices) assertEquals(Themes.names[i], Themes.builtin(i)!!.name)
    }

    @Test fun ensureContrastRescuesUnreadableCustomColors() {
        val key = 0xFF2A1458.toInt()
        val bad = 0xFF2F1A60.toInt()               // hampir sama dengan tombol
        val fixed = Themes.ensureContrast(bad, key, 4.5)
        assertTrue(Themes.contrast(fixed, key) >= 4.5)
        // warna yang sudah baik tidak diubah
        val good = 0xFFF3E8FF.toInt()
        assertEquals(good, Themes.ensureContrast(good, key, 4.5))
    }

    @Test fun settingsPaletteIsReadableInLightAndDark() {
        for (p in listOf(SettingsPalette.LIGHT, SettingsPalette.DARK)) {
            assertTrue(Themes.contrast(p.text, p.card) >= 7.0)
            assertTrue(Themes.contrast(p.text, p.bg) >= 7.0)
            assertTrue(Themes.contrast(p.text2, p.card) >= 4.5)
            assertTrue(Themes.contrast(p.accent, p.card) >= 4.5)
            assertTrue(Themes.contrast(p.danger, p.card) >= 4.5)
            assertTrue(Themes.contrast(p.onAccent, p.accent) >= 4.5)
            assertTrue(Themes.contrast(p.card, p.bg) >= 1.05)
        }
    }

    @Test fun contrastMathMatchesKnownValues() {
        assertEquals(21.0, Themes.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, Themes.contrast(0xFF777777.toInt(), 0xFF777777.toInt()), 0.001)
    }
}
