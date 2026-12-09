package com.shinvonreinhaver.keyboard.data

import android.content.Context
import android.content.SharedPreferences
import com.shinvonreinhaver.keyboard.data.PrefKeys as K
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Penyimpanan pengaturan. Layar pengaturan dan layanan keyboard berjalan di proses yang sama dan memakai
 * instance SharedPreferences yang sama, sehingga [observe] memberi tahu keyboard aktif seketika setelah
 * sebuah pengaturan berubah (tanpa restart).
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("kbd_prefs", Context.MODE_PRIVATE)

    /** Pegangan langganan perubahan. Simpan di properti (bukan variabel lokal) dan panggil [close] saat selesai. */
    class Subscription internal constructor(private val onClose: () -> Unit) {
        private var closed = false
        fun close() {
            if (closed) return
            closed = true
            onClose()
        }
    }

    /**
     * Memantau perubahan. [onChange] menerima kunci yang berubah, atau null bila semua berubah (clear()).
     * SharedPreferences hanya menyimpan referensi lemah ke listener; [Subscription] menahannya tetap hidup.
     */
    fun observe(onChange: (String?) -> Unit): Subscription {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> onChange(key) }
        sp.registerOnSharedPreferenceChangeListener(listener)
        return Subscription { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun boolPref(key: String, def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getBoolean(key, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            sp.edit().putBoolean(key, value).apply()
        }
    }

    /** Bilangan bulat; nilai dibatasi ke [min]..[max] saat dibaca dan ditulis (aman dari data rusak/impor). */
    private fun intPref(key: String, def: Int, min: Int = Int.MIN_VALUE, max: Int = Int.MAX_VALUE) =
        object : ReadWriteProperty<Any?, Int> {
            override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getInt(key, def).coerceIn(min, max)
            override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
                sp.edit().putInt(key, value.coerceIn(min, max)).apply()
            }
        }

    private fun strPref(key: String, def: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getString(key, def) ?: def
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            sp.edit().putString(key, value).apply()
        }
    }

    // tata letak
    var splitMode by boolPref(K.SPLIT, false)
    var autoSplit by boolPref(K.AUTO_SPLIT, true)
    var splitGap by intPref(K.SPLIT_GAP, 12, 4, 30)     // % lebar layar
    var hints by boolPref(K.HINTS, true)
    var numberRow by boolPref(K.NUMBER_ROW, false)
    var longPressMs by intPref(K.LONG_PRESS_MS, 350, 150, 800)
    var letterLayout by intPref(K.LETTER_LAYOUT, 0, 0, 3)    // 0 QWERTY, 1 QWERTZ, 2 AZERTY, 3 Colemak

    // privasi
    var incognito by boolPref(K.INCOGNITO, false)            // tidak belajar/menyimpan apa pun
    var clipRetention by intPref(K.CLIP_RETENTION, 0, 0, 10080)  // menit; 0 = tidak dihapus otomatis

    // ukuran dan bentuk
    var keyHeight by intPref(K.KEY_HEIGHT, 50, 36, 80)      // dp per baris
    var kbWidthPct by intPref(K.KB_WIDTH_PCT, 100, 60, 100)  // % lebar layar
    var kbAlign by intPref(K.KB_ALIGN, 1, 0, 2)              // 0 kiri, 1 tengah, 2 kanan
    var bottomOffset by intPref(K.BOTTOM_OFFSET, 0, 0, 48)   // dp
    var fontScale by intPref(K.FONT_SCALE, 100, 70, 140)     // % ukuran huruf tombol
    var keyCorner by intPref(K.KEY_CORNER, 42, 0, 100)       // % kelengkungan sudut
    var keyGapH by intPref(K.KEY_GAP_H, 5, 0, 14)            // dp antartombol (mendatar)
    var keyGapV by intPref(K.KEY_GAP_V, 7, 0, 16)            // dp antartombol (menurun)
    var keyLip by boolPref(K.KEY_LIP, true)                  // bibir/bayangan di bawah tombol
    var keyPopup by boolPref(K.KEY_POPUP, true)              // huruf membesar di atas tombol yang ditekan

    // perilaku
    var vibrate by boolPref(K.VIBRATE, true)
    var vibrateMs by intPref(K.VIBRATE_MS, 0, 0, 40)         // 0 = ikuti getaran sistem
    var keySound by boolPref(K.KEY_SOUND, false)
    var keyVolume by intPref(K.KEY_VOLUME, 50, 10, 100)
    var toolbarHidden by strPref(K.TOOLBAR_HIDDEN, "")      // id item toolbar yang disembunyikan, dipisah koma
    var autoCap by boolPref(K.AUTO_CAP, true)
    var doubleSpace by boolPref(K.DOUBLE_SPACE, true)
    var clipboardOn by boolPref(K.CLIPBOARD_ON, true)
    var lang by strPref(K.LANG, "id")
    var trSource by strPref(K.TR_SOURCE, "id")
    var trTarget by strPref(K.TR_TARGET, "en")

    // saran
    var wordSuggest by boolPref(K.WORD_SUGGEST, true)
    var learnWords by boolPref(K.LEARN_WORDS, true)
    var autoCorrect by boolPref(K.AUTO_CORRECT, true)
    var swipeTyping by boolPref(K.SWIPE_TYPING, true)
    var emailSuggest by boolPref(K.EMAIL_SUGGEST, true)
    var emailLearn by boolPref(K.EMAIL_LEARN, true)
    var emailEverywhere by boolPref(K.EMAIL_EVERYWHERE, false)

    // tema
    var themeIndex by intPref(K.THEME_INDEX, 2)
    var customBg by strPref(K.CUSTOM_BG, "#14002E")
    var customKey by strPref(K.CUSTOM_KEY, "#2A1458")
    var customText by strPref(K.CUSTOM_TEXT, "#F3E8FF")
    var customAccent by strPref(K.CUSTOM_ACCENT, "#A78BFA")
    var useBgImage by boolPref(K.USE_BG_IMAGE, false)
    var bgDim by intPref(K.BG_DIM, 35, 0, 100)               // 0..100
    var keyAlpha by intPref(K.KEY_ALPHA, 85, 10, 100)        // 10..100
    var bgRev by intPref(K.BG_REV, 0)

    /** Tandai foto latar berubah; perubahan nilai ini memicu keyboard memuat ulang gambar. */
    fun touchBackground() { bgRev += 1 }

    /** Kembalikan ukuran (tinggi, lebar, posisi, jarak bawah, huruf) ke bawaan. Keyboard aktif ikut berubah. */
    fun resetSize() {
        sp.edit().remove(K.KEY_HEIGHT).remove(K.KB_WIDTH_PCT).remove(K.KB_ALIGN)
            .remove(K.BOTTOM_OFFSET).remove(K.FONT_SCALE).apply()
    }

    /** Kembalikan bentuk tombol (sudut, jarak, bibir) ke bawaan. */
    fun resetShape() {
        sp.edit().remove(K.KEY_CORNER).remove(K.KEY_GAP_H).remove(K.KEY_GAP_V).remove(K.KEY_LIP).remove(K.KEY_POPUP).apply()
    }

    /** Kembalikan SEMUA pengaturan ke bawaan. Dihapus per kunci (bukan clear()) karena clear() tidak memberi tahu pemantau di Android < 11. */
    fun resetAll() {
        val ed = sp.edit()
        for (k in K.ALL) ed.remove(k)
        ed.apply()
    }

    /** Nilai pengaturan yang tersimpan (hanya kunci yang dikenal), untuk dicadangkan. */
    fun exportAll(): Map<String, Any?> = sp.all.filterKeys { it in K.ALL }

    /** Terapkan hasil [SettingsBackup.parse]. Semua perubahan ditulis sekali; keyboard aktif langsung ikut berubah. */
    fun importAll(values: Map<String, Any>) {
        val ed = sp.edit()
        for ((k, v) in values) when (v) {
            is Boolean -> ed.putBoolean(k, v)
            is Int -> ed.putInt(k, v)
            is String -> ed.putString(k, v)
        }
        ed.apply()
    }

    fun isTabletWidth(context: Context): Boolean = context.resources.configuration.screenWidthDp >= 600
    fun effectiveSplit(context: Context): Boolean = splitMode || (autoSplit && isTabletWidth(context))
}
