package com.shinvonreinhaver.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import com.shinvonreinhaver.keyboard.data.Effect
import com.shinvonreinhaver.keyboard.data.PrefKeys
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.data.SettingEffects
import com.shinvonreinhaver.keyboard.data.SettingsBackup
import com.shinvonreinhaver.keyboard.data.ShortcutStore
import com.shinvonreinhaver.keyboard.data.WordStore
import com.shinvonreinhaver.keyboard.theme.BackgroundCache
import com.shinvonreinhaver.keyboard.theme.Themes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.FileOutputStream

/**
 * Menguji alur sebenarnya: penyimpanan pengaturan (SharedPreferences) -> pemantau yang dipakai keyboard aktif.
 * "Layar pengaturan" dan "layanan keyboard" disimulasikan sebagai dua objek [Prefs] di proses yang sama,
 * persis seperti di aplikasi.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealtimeFlowTest {
    private lateinit var ctx: Context

    @Before fun setUp() {
        ctx = RuntimeEnvironment.getApplication()
        for (name in listOf("kbd_prefs", "kbd_words", "kbd_shortcuts", "kbd_clip")) ctx.getSharedPreferences(name, 0).edit().clear().commit()
        // singleton milik proses: kosongkan agar tiap tes memakai Context miliknya
        for (c in listOf(WordStore::class.java, ShortcutStore::class.java)) {
            c.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        }
        BackgroundCache.invalidate()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun changeMadeInSettingsReachesTheRunningKeyboardImmediately() {
        val keyboard = Prefs(ctx)          // sisi layanan keyboard
        val settings = Prefs(ctx)          // sisi layar pengaturan
        val seen = ArrayList<String?>()
        val sub = keyboard.observe { seen += it }

        settings.keyHeight = 66
        settings.kbAlign = 2
        idle()

        assertEquals(listOf<String?>(PrefKeys.KEY_HEIGHT, PrefKeys.KB_ALIGN), seen)
        assertEquals(66, keyboard.keyHeight)          // nilai baru langsung terbaca, tanpa restart
        assertEquals(2, keyboard.kbAlign)
        sub.close()
    }

    @Test fun closedSubscriptionStopsReceivingChanges() {
        val a = Prefs(ctx)
        var count = 0
        val sub = a.observe { count++ }
        a.keyHeight = 60; idle()
        sub.close()
        sub.close()                         // aman dipanggil dua kali
        a.keyHeight = 61; idle()
        assertEquals(1, count)
    }

    @Test fun writingTheSameValueDoesNotNotifyWhichIsWhyBackgroundHasARevision() {
        val p = Prefs(ctx)
        val seen = ArrayList<String?>()
        val sub = p.observe { seen += it }
        p.useBgImage = true; idle()
        p.useBgImage = true; idle()          // sama: Android tidak memberi tahu
        assertEquals(1, seen.size)
        p.touchBackground(); idle()          // revisi selalu berubah -> keyboard selalu diberi tahu
        p.touchBackground(); idle()
        assertEquals(listOf<String?>(PrefKeys.USE_BG_IMAGE, PrefKeys.BG_REV, PrefKeys.BG_REV), seen)
        sub.close()
    }

    @Test fun everyDeclaredPreferenceIsBackedByAPropertyAndEmitsItsOwnKey() {
        // Mengubah SETIAP properti Prefs lewat refleksi: kunci yang dipancarkan harus persis PrefKeys.ALL.
        // Menjamin tidak ada kunci "yatim" dan tidak ada properti yang memakai kunci di luar daftar (yang tidak
        // akan punya aturan realtime).
        val p = Prefs(ctx)
        val seen = LinkedHashSet<String?>()
        val sub = p.observe { seen += it }
        val setters = Prefs::class.java.methods.filter { it.name.startsWith("set") && it.parameterTypes.size == 1 }
        for (m in setters) {
            val prop = m.name.removePrefix("set")
            val getter = Prefs::class.java.methods.firstOrNull { it.parameterTypes.isEmpty() && (it.name == "get$prop" || it.name == "is$prop") } ?: continue
            val before = getter.invoke(p)
            val candidates: List<Any> = when (before) {
                is Boolean -> listOf(!before)
                is Int -> listOf(before + 1, before - 1)
                is String -> listOf(before + "x")
                else -> continue
            }
            for (c in candidates) {
                m.invoke(p, c)
                if (getter.invoke(p) != before) break
            }
        }
        idle()
        assertEquals(PrefKeys.ALL, seen.filterNotNull().toSet())
        for (k in seen.filterNotNull()) assertNotNull(SettingEffects.forKey(k))
        sub.close()
    }

    @Test fun resetAllNotifiesEveryChangedKeyAndRestoresDefaults() {
        val p = Prefs(ctx)
        p.keyHeight = 70; p.keyCorner = 90; p.splitMode = true; p.themeIndex = 6; p.incognito = true
        idle()
        val seen = ArrayList<String?>()
        val sub = p.observe { seen += it }
        p.resetAll(); idle()
        assertTrue(seen.containsAll(listOf(PrefKeys.KEY_HEIGHT, PrefKeys.KEY_CORNER, PrefKeys.SPLIT, PrefKeys.THEME_INDEX, PrefKeys.INCOGNITO)))
        assertEquals(50, p.keyHeight)
        assertEquals(42, p.keyCorner)
        assertEquals(false, p.splitMode)
        assertEquals(2, p.themeIndex)
        assertEquals(false, p.incognito)
        sub.close()
    }

    @Test fun resetSizeAndShapeOnlyTouchTheirOwnGroup() {
        val p = Prefs(ctx)
        p.keyHeight = 70; p.kbWidthPct = 80; p.keyCorner = 100; p.themeIndex = 3
        p.resetSize(); idle()
        assertEquals(50, p.keyHeight); assertEquals(100, p.kbWidthPct); assertEquals(100, p.keyCorner); assertEquals(3, p.themeIndex)
        p.resetShape(); idle()
        assertEquals(42, p.keyCorner); assertEquals(3, p.themeIndex)
    }

    @Test fun outOfRangeValuesAreClampedOnReadAndWrite() {
        val p = Prefs(ctx)
        p.keyHeight = 500; assertEquals(80, p.keyHeight)
        p.kbWidthPct = 5; assertEquals(60, p.kbWidthPct)
        p.bottomOffset = -9; assertEquals(0, p.bottomOffset)
        // data rusak yang ditulis langsung ke penyimpanan (mis. impor lama) juga dibatasi saat dibaca
        ctx.getSharedPreferences("kbd_prefs", 0).edit().putInt(PrefKeys.FONT_SCALE, 9999).commit()
        assertEquals(140, p.fontScale)
    }

    @Test fun importedBackupAppliesToARunningKeyboard() {
        val keyboard = Prefs(ctx)
        val seen = ArrayList<String?>()
        val sub = keyboard.observe { seen += it }
        val json = """{"app":"ShinKey","format":1,"prefs":{"key_height":64,"key_lip":false,"theme_index":7,"lang":"en"}}"""
        Prefs(ctx).importAll(SettingsBackup.parse(json).values); idle()
        assertEquals(64, keyboard.keyHeight)
        assertEquals(false, keyboard.keyLip)
        assertEquals(7, keyboard.themeIndex)
        assertEquals("en", keyboard.lang)
        assertEquals(setOf<String?>(PrefKeys.KEY_HEIGHT, PrefKeys.KEY_LIP, PrefKeys.THEME_INDEX, PrefKeys.LANG), seen.toSet())
        // dan hasilnya memicu penerapan visual
        assertTrue(Effect.VISUAL in SettingEffects.effectsOf(seen))
        sub.close()
    }

    @Test fun exportThenImportRoundTripsThroughRealPrefs() {
        val a = Prefs(ctx)
        a.keyHeight = 58; a.kbAlign = 0; a.customBg = "#102030"; a.keyPopup = false
        val json = SettingsBackup.toJson(a.exportAll())
        a.resetAll()
        a.importAll(SettingsBackup.parse(json).values)
        assertEquals(58, a.keyHeight); assertEquals(0, a.kbAlign); assertEquals("#102030", a.customBg); assertEquals(false, a.keyPopup)
    }

    // ---------- cache foto latar ----------

    private fun writePng(w: Int, h: Int) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        FileOutputStream(Themes.bgFile(ctx)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun backgroundCacheReloadsWhenThePhotoChangesAndFreesWhenDisabled() {
        val p = Prefs(ctx)
        assertNull(BackgroundCache.get(ctx, p))               // belum dipakai

        writePng(10, 10)
        p.useBgImage = true
        val first = BackgroundCache.get(ctx, p)
        assertNotNull(first)
        assertEquals(10, first!!.width)
        assertSame("tanpa perubahan harus memakai cache, bukan decode ulang", first, BackgroundCache.get(ctx, p))

        writePng(20, 20)                                      // foto diganti selagi use_bg_image tetap true
        p.touchBackground()
        val second = BackgroundCache.get(ctx, p)
        assertNotNull(second)
        assertNotSame(first, second)
        assertEquals(20, second!!.width)

        p.useBgImage = false
        assertNull(BackgroundCache.get(ctx, p))
    }

    // ---------- penyimpanan bersama (tidak ada cache ganda) ----------

    @Test fun wordStoreIsSharedAndClearedWordsDoNotComeBack() {
        val inKeyboard = WordStore.of(ctx)
        val inSettings = WordStore.of(ctx)
        assertSame(inKeyboard, inSettings)

        inKeyboard.learn("id", "halo")
        assertTrue(inSettings.get("id").containsKey("halo"))           // pengaturan melihat kata yang baru dipelajari
        inSettings.clearAll()
        assertEquals(0, inKeyboard.count("id"))                        // keyboard melihat penghapusan seketika
        inKeyboard.flush()                                             // dulu: flush cache lama menghidupkan kata lagi
        assertEquals(0, inKeyboard.count("id"))
        // yang tersimpan hanya entri kosong: tidak ada kata yang hidup lagi di penyimpanan
        assertEquals("", ctx.getSharedPreferences("kbd_words", 0).getString("w_id", "") ?: "")
    }

    @Test fun wordsAddedInSettingsAreVisibleToSuggestionsAndPersist() {
        val s = WordStore.of(ctx)
        assertTrue(s.add("id", "Kopi"))
        assertTrue(s.get("id").containsKey("kopi"))
        s.remove("id", "kopi")
        assertTrue(s.list("id").none { it.first == "kopi" })
    }

    @Test fun shortcutsPersistAndAreSharedAcrossComponents() {
        val a = ShortcutStore.of(ctx)
        assertTrue(a.put("otw", "Otw, sampai sebentar lagi"))
        assertEquals("Otw, sampai sebentar lagi", ShortcutStore.of(ctx).lookup("OTW"))
        // simulasi proses baru: singleton dibuat ulang dan data dibaca dari penyimpanan
        ShortcutStore::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, null)
        assertEquals("Otw, sampai sebentar lagi", ShortcutStore.of(ctx).lookup("otw"))
        ShortcutStore.of(ctx).clear()
        assertNull(ShortcutStore.of(ctx).lookup("otw"))
    }
}
