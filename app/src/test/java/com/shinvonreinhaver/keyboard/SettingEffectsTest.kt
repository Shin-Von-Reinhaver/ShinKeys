package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.data.ChangeBatcher
import com.shinvonreinhaver.keyboard.data.Effect
import com.shinvonreinhaver.keyboard.data.PrefKeys
import com.shinvonreinhaver.keyboard.data.SettingEffects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Pagar utama untuk "pengaturan berlaku realtime": setiap pengaturan yang ada WAJIB punya aturan efek,
 * sehingga pengaturan baru tidak bisa lupa diterapkan ke keyboard yang sedang aktif.
 */
class SettingEffectsTest {

    private fun declaredKeys(): Set<String> =
        PrefKeys::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .map { it.get(null) as String }
            .toSet()

    @Test fun allKeysRegistryIsComplete() {
        assertEquals(declaredKeys(), PrefKeys.ALL)
    }

    @Test fun keysAreUnique() {
        val fields = PrefKeys::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
        assertEquals(fields.size, fields.map { it.get(null) as String }.toSet().size)
    }

    @Test fun everyPreferenceHasAnEffectRule() {
        for (k in PrefKeys.ALL) assertNotNull("kunci '$k' belum punya aturan efek", SettingEffects.forKey(k))
    }

    @Test fun visualSettingsTriggerRelayout() {
        for (k in listOf(
            PrefKeys.KEY_HEIGHT, PrefKeys.KB_WIDTH_PCT, PrefKeys.KB_ALIGN, PrefKeys.BOTTOM_OFFSET, PrefKeys.FONT_SCALE,
            PrefKeys.KEY_CORNER, PrefKeys.KEY_GAP_H, PrefKeys.KEY_GAP_V, PrefKeys.KEY_LIP, PrefKeys.SPLIT,
            PrefKeys.SPLIT_GAP, PrefKeys.NUMBER_ROW, PrefKeys.HINTS, PrefKeys.KEY_ALPHA, PrefKeys.BG_DIM, PrefKeys.BG_OPACITY, PrefKeys.LANG_PLACE, PrefKeys.EMOJI_PLACE,
            PrefKeys.USE_BG_IMAGE, PrefKeys.BG_REV, PrefKeys.SWIPE_TYPING
        )) assertTrue("$k harus memicu VISUAL", Effect.VISUAL in SettingEffects.effectsOf(listOf(k)))
    }

    @Test fun themeChangesAlsoRebuildOpenPanels() {
        for (k in listOf(PrefKeys.THEME_INDEX, PrefKeys.CUSTOM_BG, PrefKeys.CUSTOM_KEY, PrefKeys.CUSTOM_TEXT, PrefKeys.CUSTOM_ACCENT)) {
            val e = SettingEffects.effectsOf(listOf(k))
            assertTrue(Effect.VISUAL in e && Effect.PANEL in e)
        }
        // mengubah ukuran tidak boleh membangun ulang panel (mis. overlay ubah ukuran yang sedang digeser)
        assertTrue(Effect.PANEL !in SettingEffects.effectsOf(listOf(PrefKeys.KEY_HEIGHT)))
    }

    @Test fun suggestionAndTypingSettingsAreHandled() {
        assertTrue(Effect.SUGGEST in SettingEffects.effectsOf(listOf(PrefKeys.WORD_SUGGEST)))
        assertTrue(Effect.SUGGEST in SettingEffects.effectsOf(listOf(PrefKeys.LANG)))
        assertTrue(Effect.CAPS in SettingEffects.effectsOf(listOf(PrefKeys.AUTO_CAP)))
        // dibaca saat dipakai: langsung berlaku tanpa tindakan tambahan
        assertEquals(setOf(Effect.LIVE), SettingEffects.effectsOf(listOf(PrefKeys.VIBRATE)))
    }

    @Test fun nullKeyMeansEverythingChanged() {
        val e = SettingEffects.effectsOf(listOf<String?>(null))
        assertTrue(Effect.VISUAL in e && Effect.PANEL in e && Effect.SUGGEST in e && Effect.CAPS in e)
    }

    @Test fun unknownKeysAreTreatedConservatively() {
        val e = SettingEffects.effectsOf(listOf("kunci_masa_depan"))
        assertTrue(Effect.VISUAL in e && Effect.SUGGEST in e)
    }

    // ---------- penggabungan perubahan beruntun ----------

    private class FakeLooper {
        val queue = ArrayList<Runnable>()
        fun post(r: Runnable) { queue += r }
        fun runAll() { while (queue.isNotEmpty()) queue.removeAt(0).run() }
    }

    @Test fun burstOfChangesProducesOneBatch() {
        val loop = FakeLooper()
        val batches = ArrayList<Set<String?>>()
        val b = ChangeBatcher(loop::post) { batches += it }
        for (k in listOf(PrefKeys.CUSTOM_BG, PrefKeys.CUSTOM_KEY, PrefKeys.CUSTOM_TEXT, PrefKeys.CUSTOM_ACCENT, PrefKeys.THEME_INDEX, PrefKeys.THEME_INDEX)) b.offer(k)
        assertEquals("hanya satu runnable terjadwal", 1, loop.queue.size)
        assertTrue(batches.isEmpty())
        loop.runAll()
        assertEquals(1, batches.size)
        assertEquals(5, batches[0].size)    // kunci kembar digabung
    }

    @Test fun changesAfterAFlushStartANewBatch() {
        val loop = FakeLooper()
        val batches = ArrayList<Set<String?>>()
        val b = ChangeBatcher(loop::post) { batches += it }
        b.offer(PrefKeys.KEY_HEIGHT); loop.runAll()
        b.offer(PrefKeys.KB_WIDTH_PCT); loop.runAll()
        assertEquals(listOf(setOf<String?>(PrefKeys.KEY_HEIGHT), setOf<String?>(PrefKeys.KB_WIDTH_PCT)), batches)
    }

    @Test fun cancelDropsPendingChanges() {
        val loop = FakeLooper()
        var calls = 0
        val b = ChangeBatcher(loop::post) { calls++ }
        b.offer(PrefKeys.KEY_HEIGHT)
        b.cancel()
        loop.runAll()
        assertEquals(0, calls)
        // setelah dibatalkan, perubahan berikutnya tetap diproses
        b.offer(PrefKeys.KEY_HEIGHT); loop.runAll()
        assertEquals(1, calls)
    }

    @Test fun nullKeyIsKeptInTheBatch() {
        val loop = FakeLooper()
        var got: Set<String?> = emptySet()
        val b = ChangeBatcher(loop::post) { got = it }
        b.offer(null); b.offer(PrefKeys.LANG); loop.runAll()
        assertTrue(null in got && PrefKeys.LANG in got)
    }
}
