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
    const val ARROW_KEYS = "arrow_keys"
    const val EXTENDED_LAYOUT = "extended_layout"
    const val EMOJI_KEY = "emoji_key"
    const val LANG_PLACE = "lang_place"
    const val EMOJI_PLACE = "emoji_place"
    const val ACCENTS = "accents"
    const val QUICK_PERIOD = "quick_period"
    const val BIG_TEXT = "big_text"
    const val SHOW_TOOLBAR = "show_toolbar"
    const val SHOW_SUGGEST_BAR = "show_suggest_bar"
    const val SUGGEST_COUNT = "suggest_count"
    const val TOOLBAR_ORDER = "toolbar_order"
    const val HIDE_ON_HW_KEYBOARD = "hide_on_hw_keyboard"

    // mengetik
    const val UNDO_AUTOCORRECT = "undo_autocorrect"
    const val QUICK_INSERT = "quick_insert"
    const val AUTO_SPACE_PUNCT = "auto_space_punct"
    const val SPACE_CURSOR = "space_cursor"
    const val SWIPE_DELETE = "swipe_delete"
    const val SWIPE_SPACE = "swipe_space"
    const val SWIPE_SENSITIVE = "swipe_sensitive"
    const val DELETE_PASTED = "delete_pasted"
    const val SPACE_AFTER_SUGGEST = "space_after_suggest"
    const val SMART_HIT = "smart_hit"
    const val EMOJI_SUGGEST = "emoji_suggest"

    // papan klip
    const val CLIP_SUGGEST = "clip_suggest"
    const val CLIP_MAX = "clip_max"
    const val CLIP_SENSITIVE = "clip_sensitive"
    const val CLIP_PINNED_TOP = "clip_pinned_top"

    // suara
    const val VOICE_INPUT = "voice_input"
    const val VOICE_OFFLINE = "voice_offline"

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
    const val BG_OPACITY = "bg_opacity"
    /** Naik setiap kali foto latar diganti, supaya perubahan terdeteksi walau use_bg_image tetap true. */
    const val BG_REV = "bg_rev"

    val ALL: Set<String> = setOf(
        SPLIT, AUTO_SPLIT, SPLIT_GAP, HINTS, NUMBER_ROW, KEY_HEIGHT, LONG_PRESS_MS,
        KB_WIDTH_PCT, KB_ALIGN, BOTTOM_OFFSET, FONT_SCALE, KEY_CORNER, KEY_GAP_H, KEY_GAP_V, KEY_LIP, KEY_POPUP,
        VIBRATE, VIBRATE_MS, KEY_SOUND, KEY_VOLUME, TOOLBAR_HIDDEN, AUTO_CAP, DOUBLE_SPACE, CLIPBOARD_ON, LANG, TR_SOURCE, TR_TARGET,
        WORD_SUGGEST, LEARN_WORDS, AUTO_CORRECT, SWIPE_TYPING, EMAIL_SUGGEST, EMAIL_LEARN, EMAIL_EVERYWHERE,
        THEME_INDEX, CUSTOM_BG, CUSTOM_KEY, CUSTOM_TEXT, CUSTOM_ACCENT, USE_BG_IMAGE, BG_DIM, KEY_ALPHA, BG_OPACITY, BG_REV,
        LETTER_LAYOUT, INCOGNITO, CLIP_RETENTION,
        ARROW_KEYS, EXTENDED_LAYOUT, EMOJI_KEY, LANG_PLACE, EMOJI_PLACE, ACCENTS, QUICK_PERIOD, BIG_TEXT, SHOW_TOOLBAR, SHOW_SUGGEST_BAR,
        SUGGEST_COUNT, TOOLBAR_ORDER, HIDE_ON_HW_KEYBOARD,
        UNDO_AUTOCORRECT, QUICK_INSERT, AUTO_SPACE_PUNCT, SPACE_CURSOR, SWIPE_DELETE, SWIPE_SPACE, SWIPE_SENSITIVE,
        DELETE_PASTED, SPACE_AFTER_SUGGEST, SMART_HIT, EMOJI_SUGGEST,
        CLIP_SUGGEST, CLIP_MAX, CLIP_SENSITIVE, CLIP_PINNED_TOP, VOICE_INPUT, VOICE_OFFLINE
    )
}
