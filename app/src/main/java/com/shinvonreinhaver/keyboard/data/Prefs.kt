package com.shinvonreinhaver.keyboard.data

import android.content.Context
import android.content.SharedPreferences
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("kbd_prefs", Context.MODE_PRIVATE)

    private fun boolPref(key: String, def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getBoolean(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            sp.edit().putBoolean(key, value).apply()
        }
    }

    private fun intPref(key: String, def: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getInt(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
            sp.edit().putInt(key, value).apply()
        }
    }

    private fun strPref(key: String, def: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getString(key, def) ?: def
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            sp.edit().putString(key, value).apply()
        }
    }

    // tata letak
    var splitMode by boolPref("split", false)
    var autoSplit by boolPref("auto_split", true)
    var splitGap by intPref("split_gap", 12)            // % lebar layar
    var hints by boolPref("hints", true)
    var numberRow by boolPref("number_row", false)
    var keyHeight by intPref("key_height", 50)          // dp
    var longPressMs by intPref("long_press_ms", 350)

    // perilaku
    var vibrate by boolPref("vibrate", true)
    var autoCap by boolPref("auto_cap", true)
    var doubleSpace by boolPref("double_space", true)
    var clipboardOn by boolPref("clipboard_on", true)
    var lang by strPref("lang", "id")
    var trSource by strPref("tr_source", "id")
    var trTarget by strPref("tr_target", "en")

    // saran
    var wordSuggest by boolPref("word_suggest", true)
    var learnWords by boolPref("learn_words", true)
    var autoCorrect by boolPref("auto_correct", true)
    var swipeTyping by boolPref("swipe_typing", true)
    var emailSuggest by boolPref("email_suggest", true)
    var emailLearn by boolPref("email_learn", true)
    var emailEverywhere by boolPref("email_everywhere", false)

    // tema
    var themeIndex by intPref("theme_index", 2)
    var customBg by strPref("custom_bg", "#14002E")
    var customKey by strPref("custom_key", "#2A1458")
    var customText by strPref("custom_text", "#F3E8FF")
    var customAccent by strPref("custom_accent", "#A78BFA")
    var useBgImage by boolPref("use_bg_image", false)
    var bgDim by intPref("bg_dim", 35)                  // 0..100
    var keyAlpha by intPref("key_alpha", 85)            // 0..100

    fun isTabletWidth(context: Context): Boolean = context.resources.configuration.screenWidthDp >= 600
    fun effectiveSplit(context: Context): Boolean = splitMode || (autoSplit && isTabletWidth(context))
}
