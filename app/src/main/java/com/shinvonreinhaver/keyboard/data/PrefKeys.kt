package com.shinvonreinhaver.keyboard.data

/**
 * Semua kunci pengaturan di satu tempat. Setiap kunci WAJIB punya entri di [SettingEffects]
 * (dijaga oleh tes), sehingga pengaturan baru tidak mungkin lupa diterapkan secara realtime.
 */
object PrefKeys {
    // tata letak
    const val SPLIT = "split"
    const val AUTO_SPLIT = "auto_split"
    const val SPLIT_GAP = "split_gap"
    const val HINTS = "hints"
    const val NUMBER_ROW = "number_row"
    const val KEY_HEIGHT = "key_height"
    const val LONG_PRESS_MS = "long_press_ms"

    // ukuran dan bentuk
    const val KB_WIDTH_PCT = "kb_width_pct"
    const val KB_ALIGN = "kb_align"
    const val BOTTOM_OFFSET = "bottom_offset"
    const val FONT_SCALE = "font_scale"
    const val KEY_CORNER = "key_corner"
    const val KEY_GAP_H = "key_gap_h"
    const val KEY_GAP_V = "key_gap_v"
    const val KEY_LIP = "key_lip"
    const val KEY_POPUP = "key_popup"

    // perilaku
    const val VIBRATE = "vibrate"
    const val VIBRATE_MS = "vibrate_ms"
    const val KEY_SOUND = "key_sound"
    const val KEY_VOLUME = "key_volume"
    const val TOOLBAR_HIDDEN = "toolbar_hidden"
    const val AUTO_CAP = "auto_cap"
    const val DOUBLE_SPACE = "double_space"
    const val CLIPBOARD_ON = "clipboard_on"
    const val LANG = "lang"
    const val TR_SOURCE = "tr_source"
    const val TR_TARGET = "tr_target"

    const val LETTER_LAYOUT = "letter_layout"

    // privasi
    const val INCOGNITO = "incognito"
    const val CLIP_RETENTION = "clip_retention"

    // saran
    const val WORD_SUGGEST = "word_suggest"
    const val LEARN_WORDS = "learn_words"
    const val AUTO_CORRECT = "auto_correct"
    const val SWIPE_TYPING = "swipe_typing"
    const val EMAIL_SUGGEST = "email_suggest"
    const val EMAIL_LEARN = "email_learn"
    const val EMAIL_EVERYWHERE = "email_everywhere"

    // tema
    const val THEME_INDEX = "theme_index"
    const val CUSTOM_BG = "custom_bg"
    const val CUSTOM_KEY = "custom_key"
    const val CUSTOM_TEXT = "custom_text"
    const val CUSTOM_ACCENT = "custom_accent"
    const val USE_BG_IMAGE = "use_bg_image"
    const val BG_DIM = "bg_dim"
    const val KEY_ALPHA = "key_alpha"
    /** Naik setiap kali foto latar diganti, supaya perubahan terdeteksi walau use_bg_image tetap true. */
    const val BG_REV = "bg_rev"

    val ALL: Set<String> = setOf(
        SPLIT, AUTO_SPLIT, SPLIT_GAP, HINTS, NUMBER_ROW, KEY_HEIGHT, LONG_PRESS_MS,
        KB_WIDTH_PCT, KB_ALIGN, BOTTOM_OFFSET, FONT_SCALE, KEY_CORNER, KEY_GAP_H, KEY_GAP_V, KEY_LIP, KEY_POPUP,
        VIBRATE, VIBRATE_MS, KEY_SOUND, KEY_VOLUME, TOOLBAR_HIDDEN, AUTO_CAP, DOUBLE_SPACE, CLIPBOARD_ON, LANG, TR_SOURCE, TR_TARGET,
        WORD_SUGGEST, LEARN_WORDS, AUTO_CORRECT, SWIPE_TYPING, EMAIL_SUGGEST, EMAIL_LEARN, EMAIL_EVERYWHERE,
        THEME_INDEX, CUSTOM_BG, CUSTOM_KEY, CUSTOM_TEXT, CUSTOM_ACCENT, USE_BG_IMAGE, BG_DIM, KEY_ALPHA, BG_REV,
        LETTER_LAYOUT, INCOGNITO, CLIP_RETENTION
    )
}
