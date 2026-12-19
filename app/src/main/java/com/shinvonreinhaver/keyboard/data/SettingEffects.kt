package com.shinvonreinhaver.keyboard.data

/**
 * Apa yang harus dilakukan keyboard aktif saat sebuah pengaturan berubah.
 * VISUAL  = hitung ulang tema, ukuran, bentuk, tata letak, toolbar (satu kali `applyAll`).
 * PANEL   = bangun ulang panel yang sedang terbuka (warna panel mengikuti tema).
 * SUGGEST = segarkan bar saran.
 * CAPS    = hitung ulang huruf kapital otomatis.
 * WINDOW  = tampilkan/sembunyikan jendela keyboard (mis. saat keyboard fisik terpasang).
 * LIVE    = dibaca setiap kali dipakai, sehingga langsung berlaku tanpa tindakan tambahan.
 */
enum class Effect { VISUAL, PANEL, SUGGEST, CAPS, WINDOW, LIVE }

object SettingEffects {
    private val visual = setOf(Effect.VISUAL)
    private val theme = setOf(Effect.VISUAL, Effect.PANEL)
    private val suggest = setOf(Effect.SUGGEST)
    private val live = setOf(Effect.LIVE)

    private val table: Map<String, Set<Effect>> = mapOf(
        PrefKeys.SPLIT to visual, PrefKeys.AUTO_SPLIT to visual, PrefKeys.SPLIT_GAP to visual,
        PrefKeys.HINTS to visual, PrefKeys.NUMBER_ROW to visual, PrefKeys.KEY_HEIGHT to visual,
        PrefKeys.LONG_PRESS_MS to visual,
        PrefKeys.KB_WIDTH_PCT to visual, PrefKeys.KB_ALIGN to visual, PrefKeys.BOTTOM_OFFSET to visual,
        PrefKeys.FONT_SCALE to visual, PrefKeys.KEY_CORNER to visual, PrefKeys.KEY_GAP_H to visual,
        PrefKeys.KEY_GAP_V to visual, PrefKeys.KEY_LIP to visual, PrefKeys.KEY_POPUP to visual,
        PrefKeys.VIBRATE to live, PrefKeys.VIBRATE_MS to live, PrefKeys.KEY_SOUND to live, PrefKeys.KEY_VOLUME to live,
        PrefKeys.TOOLBAR_HIDDEN to visual, PrefKeys.AUTO_CAP to setOf(Effect.CAPS), PrefKeys.DOUBLE_SPACE to live,
        PrefKeys.CLIPBOARD_ON to live,
        PrefKeys.LANG to setOf(Effect.VISUAL, Effect.SUGGEST),
        PrefKeys.TR_SOURCE to live, PrefKeys.TR_TARGET to live,
        PrefKeys.WORD_SUGGEST to suggest, PrefKeys.LEARN_WORDS to live, PrefKeys.AUTO_CORRECT to live,
        PrefKeys.SWIPE_TYPING to visual,
        PrefKeys.EMAIL_SUGGEST to suggest, PrefKeys.EMAIL_LEARN to live, PrefKeys.EMAIL_EVERYWHERE to suggest,
        PrefKeys.THEME_INDEX to theme, PrefKeys.CUSTOM_BG to theme, PrefKeys.CUSTOM_KEY to theme,
        PrefKeys.CUSTOM_TEXT to theme, PrefKeys.CUSTOM_ACCENT to theme,
        PrefKeys.USE_BG_IMAGE to visual, PrefKeys.BG_DIM to visual, PrefKeys.KEY_ALPHA to visual, PrefKeys.BG_OPACITY to visual,
        PrefKeys.BG_REV to visual,
        PrefKeys.LETTER_LAYOUT to visual, PrefKeys.INCOGNITO to visual, PrefKeys.CLIP_RETENTION to live,
        PrefKeys.ARROW_KEYS to visual, PrefKeys.EXTENDED_LAYOUT to visual, PrefKeys.EMOJI_KEY to visual, PrefKeys.LANG_PLACE to visual, PrefKeys.EMOJI_PLACE to visual,
        PrefKeys.ACCENTS to visual, PrefKeys.QUICK_PERIOD to visual, PrefKeys.BIG_TEXT to visual,
        PrefKeys.SHOW_TOOLBAR to visual, PrefKeys.SHOW_SUGGEST_BAR to visual, PrefKeys.SUGGEST_COUNT to setOf(Effect.VISUAL, Effect.SUGGEST),
        PrefKeys.TOOLBAR_ORDER to visual, PrefKeys.HIDE_ON_HW_KEYBOARD to setOf(Effect.WINDOW),
        PrefKeys.UNDO_AUTOCORRECT to live, PrefKeys.QUICK_INSERT to live, PrefKeys.AUTO_SPACE_PUNCT to live,
        PrefKeys.SPACE_CURSOR to visual, PrefKeys.SWIPE_DELETE to visual, PrefKeys.SWIPE_SPACE to live,
        PrefKeys.SWIPE_SENSITIVE to visual, PrefKeys.DELETE_PASTED to live, PrefKeys.SPACE_AFTER_SUGGEST to live,
        PrefKeys.SMART_HIT to suggest, PrefKeys.EMOJI_SUGGEST to suggest,
        PrefKeys.CLIP_SUGGEST to suggest, PrefKeys.CLIP_MAX to live, PrefKeys.CLIP_SENSITIVE to live,
        PrefKeys.CLIP_PINNED_TOP to live, PrefKeys.VOICE_INPUT to visual, PrefKeys.VOICE_OFFLINE to live
    )

    /** Efek untuk satu kunci; null bila kunci belum dikenal. */
    fun forKey(key: String): Set<Effect>? = table[key]

    /**
     * Gabungan efek untuk sekumpulan kunci yang berubah. `null` berarti "semua berubah" (mis. prefs.clear()).
     * Kunci tak dikenal diperlakukan konservatif (VISUAL + SUGGEST) supaya tidak pernah terlewat.
     */
    fun effectsOf(keys: Collection<String?>): Set<Effect> {
        val out = HashSet<Effect>()
        for (k in keys) {
            if (k == null) { out += Effect.VISUAL; out += Effect.PANEL; out += Effect.SUGGEST; out += Effect.CAPS; out += Effect.WINDOW; continue }
            out += table[k] ?: setOf(Effect.VISUAL, Effect.SUGGEST)
        }
        return out
    }
}
