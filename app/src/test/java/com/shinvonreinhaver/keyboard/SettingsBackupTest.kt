package com.shinvonreinhaver.keyboard

import com.shinvonreinhaver.keyboard.data.PrefKeys
import com.shinvonreinhaver.keyboard.data.SettingsBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SettingsBackupTest {

    @Test fun everyPreferenceHasABackupType() {
        assertEquals(PrefKeys.ALL, SettingsBackup.kinds.keys)
    }

    @Test fun exportThenImportRoundTrips() {
        val values = mapOf<String, Any?>(
            PrefKeys.KEY_HEIGHT to 62, PrefKeys.KB_ALIGN to 2, PrefKeys.KEY_LIP to false,
            PrefKeys.CUSTOM_BG to "#112233", PrefKeys.LANG to "en", PrefKeys.INCOGNITO to true
        )
        val parsed = SettingsBackup.parse(SettingsBackup.toJson(values))
        assertEquals(0, parsed.skipped)
        assertEquals(values.mapValues { it.value!! }, parsed.values)
    }

    @Test fun backgroundPhotoStateIsNotBackedUp() {
        val json = SettingsBackup.toJson(mapOf(PrefKeys.USE_BG_IMAGE to true, PrefKeys.BG_REV to 7, PrefKeys.KEY_ALPHA to 70))
        val parsed = SettingsBackup.parse(json)
        assertEquals(mapOf<String, Any>(PrefKeys.KEY_ALPHA to 70), parsed.values)
    }

    @Test fun wrongTypesAndBadValuesAreSkippedNotApplied() {
        val json = """{"app":"ShinKey","format":1,"prefs":{
            "key_height":"tinggi","vibrate":1,"lang":"xx","custom_bg":"merah","unknown_key":5,
            "auto_cap":false,"theme_index":3}}"""
        val parsed = SettingsBackup.parse(json)
        assertEquals(mapOf<String, Any>(PrefKeys.AUTO_CAP to false, PrefKeys.THEME_INDEX to 3), parsed.values)
        assertEquals(5, parsed.skipped)
    }

    @Test fun nonBackupFilesAreRejected() {
        for (bad in listOf("bukan json", "{}", """{"app":"Lain","prefs":{}}""", """{"app":"ShinKey"}""")) {
            try {
                SettingsBackup.parse(bad)
                fail("seharusnya ditolak: $bad")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
    }

    @Test fun onlyKnownKeysAreExported() {
        val json = SettingsBackup.toJson(mapOf("rahasia_lain" to "x", PrefKeys.HINTS to true))
        assertFalse(json.contains("rahasia_lain"))
        assertTrue(json.contains(PrefKeys.HINTS))
    }
}
