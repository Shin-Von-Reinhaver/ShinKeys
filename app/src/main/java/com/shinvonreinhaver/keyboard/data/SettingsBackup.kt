package com.shinvonreinhaver.keyboard.data

import com.shinvonreinhaver.keyboard.data.PrefKeys as K
import org.json.JSONObject

/**
 * Format cadangan pengaturan (JSON). Hanya pengaturan; kata yang dipelajari, clipboard, email, dan foto latar
 * TIDAK ikut. Impor memvalidasi tipe setiap nilai, jadi berkas rusak atau buatan tangan tidak bisa merusak keyboard.
 */
object SettingsBackup {
    enum class Kind { BOOL, INT, STR }

    val kinds: Map<String, Kind> = mapOf(
        K.SPLIT to Kind.BOOL, K.AUTO_SPLIT to Kind.BOOL, K.SPLIT_GAP to Kind.INT, K.HINTS to Kind.BOOL,
        K.NUMBER_ROW to Kind.BOOL, K.KEY_HEIGHT to Kind.INT, K.LONG_PRESS_MS to Kind.INT,
        K.KB_WIDTH_PCT to Kind.INT, K.KB_ALIGN to Kind.INT, K.BOTTOM_OFFSET to Kind.INT, K.FONT_SCALE to Kind.INT,
        K.KEY_CORNER to Kind.INT, K.KEY_GAP_H to Kind.INT, K.KEY_GAP_V to Kind.INT, K.KEY_LIP to Kind.BOOL,
        K.KEY_POPUP to Kind.BOOL, K.VIBRATE_MS to Kind.INT, K.KEY_SOUND to Kind.BOOL, K.KEY_VOLUME to Kind.INT,
        K.TOOLBAR_HIDDEN to Kind.STR,
        K.VIBRATE to Kind.BOOL, K.AUTO_CAP to Kind.BOOL, K.DOUBLE_SPACE to Kind.BOOL, K.CLIPBOARD_ON to Kind.BOOL,
        K.LANG to Kind.STR, K.TR_SOURCE to Kind.STR, K.TR_TARGET to Kind.STR,
        K.WORD_SUGGEST to Kind.BOOL, K.LEARN_WORDS to Kind.BOOL, K.AUTO_CORRECT to Kind.BOOL,
        K.SWIPE_TYPING to Kind.BOOL, K.EMAIL_SUGGEST to Kind.BOOL, K.EMAIL_LEARN to Kind.BOOL,
        K.EMAIL_EVERYWHERE to Kind.BOOL,
        K.THEME_INDEX to Kind.INT, K.CUSTOM_BG to Kind.STR, K.CUSTOM_KEY to Kind.STR, K.CUSTOM_TEXT to Kind.STR,
        K.CUSTOM_ACCENT to Kind.STR, K.USE_BG_IMAGE to Kind.BOOL, K.BG_DIM to Kind.INT, K.KEY_ALPHA to Kind.INT, K.BG_OPACITY to Kind.INT,
        K.BG_REV to Kind.INT,
        K.LETTER_LAYOUT to Kind.INT, K.INCOGNITO to Kind.BOOL, K.CLIP_RETENTION to Kind.INT,
        K.ARROW_KEYS to Kind.BOOL, K.EXTENDED_LAYOUT to Kind.BOOL, K.EMOJI_KEY to Kind.BOOL, K.LANG_PLACE to Kind.INT, K.EMOJI_PLACE to Kind.INT, K.ACCENTS to Kind.BOOL,
        K.QUICK_PERIOD to Kind.BOOL, K.BIG_TEXT to Kind.BOOL, K.SHOW_TOOLBAR to Kind.BOOL, K.SHOW_SUGGEST_BAR to Kind.BOOL,
        K.SUGGEST_COUNT to Kind.INT, K.TOOLBAR_ORDER to Kind.STR, K.HIDE_ON_HW_KEYBOARD to Kind.BOOL,
        K.UNDO_AUTOCORRECT to Kind.BOOL, K.QUICK_INSERT to Kind.BOOL, K.AUTO_SPACE_PUNCT to Kind.BOOL,
        K.SPACE_CURSOR to Kind.BOOL, K.SWIPE_DELETE to Kind.BOOL, K.SWIPE_SPACE to Kind.BOOL, K.SWIPE_SENSITIVE to Kind.BOOL,
        K.DELETE_PASTED to Kind.BOOL, K.SPACE_AFTER_SUGGEST to Kind.BOOL, K.SMART_HIT to Kind.BOOL, K.EMOJI_SUGGEST to Kind.BOOL,
        K.CLIP_SUGGEST to Kind.BOOL, K.CLIP_MAX to Kind.INT, K.CLIP_SENSITIVE to Kind.BOOL, K.CLIP_PINNED_TOP to Kind.BOOL,
        K.VOICE_INPUT to Kind.BOOL, K.VOICE_OFFLINE to Kind.BOOL
    )

    /** Tidak dicadangkan: foto latar tidak ikut tersimpan, jadi penandanya juga dilewati. */
    val excluded: Set<String> = setOf(K.USE_BG_IMAGE, K.BG_REV)

    class Parsed(val values: Map<String, Any>, val skipped: Int)

    private val colorRegex = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

    private val toolbarRegex = Regex("^[a-z,]{0,120}$")

    private fun validString(key: String, v: String): Boolean = when (key) {
        K.LANG -> v == "id" || v == "en"
        K.CUSTOM_BG, K.CUSTOM_KEY, K.CUSTOM_TEXT, K.CUSTOM_ACCENT -> colorRegex.matches(v)
        K.TOOLBAR_HIDDEN, K.TOOLBAR_ORDER -> toolbarRegex.matches(v)
        else -> v.length in 1..12
    }

    fun toJson(values: Map<String, Any?>): String {
        val prefs = JSONObject()
        for ((k, v) in values) if (k in kinds && k !in excluded && v != null) prefs.put(k, v)
        return JSONObject().put("app", "ShinKey").put("format", 1).put("prefs", prefs).toString(2)
    }

    /** @throws IllegalArgumentException bila teks bukan cadangan ShinKey. Nilai yang tidak valid dilewati dan dihitung. */
    fun parse(text: String): Parsed {
        val root = try { JSONObject(text) } catch (e: Exception) {
            throw IllegalArgumentException("Berkas bukan JSON yang valid")
        }
        if (root.optString("app") != "ShinKey") throw IllegalArgumentException("Bukan berkas cadangan ShinKey")
        val obj = root.optJSONObject("prefs") ?: throw IllegalArgumentException("Berkas cadangan tidak berisi pengaturan")
        val out = LinkedHashMap<String, Any>()
        var skipped = 0
        for (k in obj.keys()) {
            val kind = kinds[k]
            val v = obj.opt(k)
            val ok = kind != null && k !in excluded && when (kind) {
                Kind.BOOL -> v is Boolean
                Kind.INT -> v is Int || (v is Long && v in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
                Kind.STR -> v is String && validString(k, v)
            }
            if (ok && v != null) out[k] = if (v is Long) v.toInt() else v else skipped++
        }
        return Parsed(out, skipped)
    }
}
