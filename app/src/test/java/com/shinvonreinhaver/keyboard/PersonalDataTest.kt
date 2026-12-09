package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.data.ClipItem
import com.shinvonreinhaver.keyboard.data.ClipPolicy
import com.shinvonreinhaver.keyboard.data.TextShortcuts
import com.shinvonreinhaver.keyboard.data.WordCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalDataTest {

    // ---------- kamus pribadi ----------

    @Test fun addedWordsAreNormalizedAndValidated() {
        val w = WordCounts()
        assertTrue(w.add("  Halo  "))
        assertTrue(w.add("rock-n'roll"))
        assertFalse(w.add("a"))                 // terlalu pendek
        assertFalse(w.add("abc123"))            // angka tidak diizinkan
        assertFalse(w.add("kata dua"))          // spasi tidak diizinkan
        assertFalse(w.add("x".repeat(41)))
        assertEquals(setOf("halo", "rock-n'roll"), w.asMap().keys)
    }

    @Test fun listIsSortedByUsageAndFilterable() {
        val w = WordCounts(mapOf("apel" to 2, "apa" to 9, "buku" to 5))
        assertEquals(listOf("apa", "buku", "apel"), w.list().map { it.first })
        assertEquals(listOf("apa", "apel"), w.list("ap").map { it.first })
        assertEquals(1, w.list(limit = 1).size)
    }

    @Test fun removeDeletesAndReportsWhetherItExisted() {
        val w = WordCounts(mapOf("apel" to 2))
        assertTrue(w.remove("apel"))
        assertFalse(w.remove("apel"))
        assertEquals(0, w.size)
    }

    @Test fun liveMapSeesChangesImmediately() {
        // pemberi saran memegang peta ini; penambahan/penghapusan dari pengaturan harus langsung terlihat
        val w = WordCounts()
        val live = w.asMap()
        w.add("baru")
        assertTrue(live.containsKey("baru"))
        w.remove("baru")
        assertFalse(live.containsKey("baru"))
    }

    @Test fun addingExistingWordRaisesItsRank() {
        val w = WordCounts(mapOf("kata" to 1))
        w.add("kata")
        assertEquals(1 + WordCounts.ADDED_WEIGHT, w.asMap()["kata"])
    }

    @Test fun serializationRoundTrips() {
        val w = WordCounts(mapOf("satu" to 1, "dua" to 22))
        assertEquals(w.asMap(), WordCounts.parse(w.serialize()).asMap())
        assertEquals(0, WordCounts.parse("").size)
        assertEquals(0, WordCounts.parse("rusak\nlagi\trusak").size)
    }

    @Test fun learningPrunesTheLeastUsedWordsWhenFull() {
        val w = WordCounts()
        for (i in 0..WordCounts.MAX) w.learn("kata$i", 1 + i)
        assertTrue(w.size <= WordCounts.MAX)
        assertNull(w.asMap()["kata0"])                       // paling jarang dipakai dibuang
        assertTrue(w.asMap().containsKey("kata${WordCounts.MAX}"))
    }

    // ---------- pintasan teks ----------

    @Test fun shortcutLookupIsCaseInsensitive() {
        val t = TextShortcuts()
        assertTrue(t.put("OTW", "Otw, sampai sebentar lagi"))
        assertEquals("Otw, sampai sebentar lagi", t.lookup("otw"))
        assertEquals("Otw, sampai sebentar lagi", t.lookup("Otw"))
        assertNull(t.lookup("ot"))
    }

    @Test fun invalidShortcutsAreRejected() {
        val t = TextShortcuts()
        assertFalse(t.put("a", "x"))                    // 1 huruf terlalu berbahaya
        assertFalse(t.put("a b", "x"))
        assertFalse(t.put("abc1", "x"))                 // keyboard hanya mengenali huruf dan apostrof sebagai kata
        assertFalse(t.put("ok", "   "))
        assertFalse(t.put("ok", "x".repeat(TextShortcuts.MAX_EXPANSION + 1)))
        assertEquals(0, t.size)
    }

    @Test fun shortcutListHasALimit() {
        val t = TextShortcuts()
        fun key(i: Int) = "k" + ('a' + i / 26 % 26) + ('a' + i % 26)
        for (i in 0 until TextShortcuts.MAX_ENTRIES) assertTrue(t.put(key(i).replace("k", "kk"), "x"))
        assertFalse(t.put("zzzzzz", "x"))
        assertTrue(t.put(key(0).replace("k", "kk"), "ganti"))      // memperbarui yang ada tetap boleh
    }

    @Test fun multilineAndSpecialCharactersRoundTrip() {
        val t = TextShortcuts()
        t.put("ttd", "Salam,\n\tBudi \\ Santoso")
        val back = TextShortcuts.parse(t.serialize())
        assertEquals("Salam,\n\tBudi \\ Santoso", back.lookup("ttd"))
    }

    @Test fun parseIgnoresBrokenLines() {
        val back = TextShortcuts.parse("rusak tanpa tab\nok\tsiap\n\t kosong\nx\tsatuhuruf\nabc1\tangka")
        assertEquals(listOf("ok"), back.all().map { it.first })
    }

    @Test fun removeWorks() {
        val t = TextShortcuts(mapOf("ok" to "siap"))
        assertTrue(t.remove("OK"))
        assertFalse(t.remove("ok"))
    }

    // ---------- retensi clipboard ----------

    private val hour = 60 * 60_000L

    @Test fun neverDeletesWhenRetentionIsOff() {
        val items = listOf(ClipItem("lama", false, 0L))
        assertEquals(items, ClipPolicy.prune(items, 1000 * hour, 0))
    }

    @Test fun deletesOnlyExpiredUnpinnedItems() {
        val now = 10 * hour
        val items = listOf(
            ClipItem("baru", false, now - 30 * 60_000L),
            ClipItem("lama", false, now - 2 * hour),
            ClipItem("lama tapi disematkan", true, now - 100 * hour)
        )
        assertEquals(listOf("baru", "lama tapi disematkan"), ClipPolicy.prune(items, now, 60).map { it.text })
    }

    @Test fun retentionOptionsMapBackToIndex() {
        for ((i, m) in ClipPolicy.retentionOptions.withIndex()) assertEquals(i, ClipPolicy.optionIndex(m))
        assertEquals(0, ClipPolicy.optionIndex(12345))
        assertEquals(ClipPolicy.retentionOptions.size, ClipPolicy.retentionLabels.size)
    }
}
