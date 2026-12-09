package com.shinvonreinhaver.keyboard.settings

import android.accounts.AccountManager
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.shinvonreinhaver.keyboard.data.ChangeBatcher
import com.shinvonreinhaver.keyboard.data.ClipPolicy
import com.shinvonreinhaver.keyboard.data.ClipboardStore
import com.shinvonreinhaver.keyboard.data.EmailStore
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.data.SettingsBackup
import com.shinvonreinhaver.keyboard.data.ShortcutStore
import com.shinvonreinhaver.keyboard.data.ToolbarItems
import com.shinvonreinhaver.keyboard.data.WordStore
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.LetterArrangement
import com.shinvonreinhaver.keyboard.theme.BackgroundCache
import com.shinvonreinhaver.keyboard.theme.Themes
import com.shinvonreinhaver.keyboard.view.KeyboardPreviewView
import com.shinvonreinhaver.keyboard.view.PanelUi
import com.shinvonreinhaver.keyboard.view.dpi
import com.shinvonreinhaver.keyboard.view.roundedBg
import com.shinvonreinhaver.keyboard.view.withAlpha
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/** Layar pengaturan + panduan aktivasi. UI dibuat lewat kode agar tanpa dependensi tambahan; mengikuti mode terang/gelap sistem. */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var emails: EmailStore
    private lateinit var words: WordStore
    private lateinit var shortcuts: ShortcutStore
    private lateinit var clips: ClipboardStore
    private lateinit var pal: SettingsPalette
    private lateinit var root: LinearLayout
    private lateinit var statusView: TextView
    private lateinit var emailBox: LinearLayout
    private lateinit var themeInfo: TextView
    private val swatchViews = ArrayList<View>()
    private lateinit var shortcutBox: LinearLayout
    private var card: LinearLayout? = null
    private var preview: KeyboardPreviewView? = null

    /** Penyegar kontrol: dipanggil setiap pengaturan berubah, dari mana pun (layar ini atau keyboard aktif). */
    private val bound = ArrayList<() -> Unit>()
    private var syncing = false
    private var prefsSub: Prefs.Subscription? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private val batcher = ChangeBatcher({ uiHandler.post(it) }, { syncAll() })

    private val reqImage = 11
    private val reqAccount = 12
    private val reqExport = 13
    private val reqImport = 14

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        emails = EmailStore(this)
        words = WordStore.of(this)
        shortcuts = ShortcutStore.of(this)
        clips = ClipboardStore(this)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        pal = SettingsPalette.forNight(night)

        val scroll = ScrollView(this).apply { setBackgroundColor(pal.bg); isFillViewport = true }
        // konten dipusatkan dan dibatasi lebarnya supaya nyaman di tablet dan layar landscape
        val outer = LinearLayout(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16f), dpi(20f), dpi(16f), dpi(40f))
        }
        val maxW = dpi(640f)
        outer.addView(root, LinearLayout.LayoutParams(maxW, ViewGroup.LayoutParams.WRAP_CONTENT).also { it.gravity = Gravity.CENTER_HORIZONTAL })
        scroll.addView(outer, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(scroll)
        build()
    }

    override fun onStart() {
        super.onStart()
        // keyboard aktif bisa mengubah pengaturan (tombol split, ganti bahasa); tampilan layar ini ikut diperbarui
        prefsSub?.close()
        prefsSub = prefs.observe { key -> uiHandler.post { batcher.offer(key) } }
        syncAll()
    }

    override fun onStop() {
        prefsSub?.close()
        prefsSub = null
        batcher.cancel()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) statusView.text = statusText()
        if (::emailBox.isInitialized) renderEmails()   // keyboard bisa menyimpan email baru selagi layar ini di belakang
        if (::shortcutBox.isInitialized) renderShortcuts()
        syncAll()                                       // jumlah kata dipelajari dan nilai lain bisa berubah selagi di belakang
    }

    /** Selaraskan semua kontrol, pratinjau, dan penanda tema dengan nilai pengaturan saat ini. */
    private fun syncAll() {
        if (!::root.isInitialized) return
        syncing = true
        try { for (b in bound.toList()) b() } finally { syncing = false }
        if (::themeInfo.isInitialized) refreshThemeUi()
        preview?.show(prefs)
    }

    private fun statusText(): String {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        return when {
            !enabled -> "Belum diaktifkan. Langkah 1: aktifkan ShinKey di pengaturan perangkat."
            current.startsWith(packageName) -> "Aktif dan sedang dipakai."
            else -> "Sudah diaktifkan, tetapi belum dipilih. Langkah 2: pilih ShinKey sebagai keyboard."
        }
    }

    // ---------- komponen UI ----------

    private fun section(title: String, desc: String? = null) {
        card = null
        root.addView(TextView(this).apply {
            text = title
            textSize = 13f
            letterSpacing = 0.04f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(pal.accent)
            setPadding(dpi(6f), dpi(24f), 0, dpi(if (desc == null) 8f else 2f))
            isAllCaps = false
        })
        if (desc != null) root.addView(TextView(this).apply {
            text = desc
            textSize = 13f
            setTextColor(pal.text2)
            setPadding(dpi(6f), 0, dpi(6f), dpi(8f))
        })
        card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(pal.card, dpi(16f).toFloat())
            setPadding(dpi(16f), dpi(4f), dpi(16f), dpi(4f))
        }
        root.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** Menambah baris ke kartu aktif; antar-baris diberi garis pemisah tipis. */
    private fun row(v: View) {
        val c = card ?: return
        if (c.childCount > 0) c.addView(View(this).apply { setBackgroundColor(pal.divider) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(1f)))
        c.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun titleDesc(title: String, desc: String?): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(this@SettingsActivity).apply { text = title; textSize = 16f; setTextColor(pal.text) })
        if (desc != null) addView(TextView(this@SettingsActivity).apply {
            text = desc; textSize = 13f; setTextColor(pal.text2); setPadding(0, dpi(2f), 0, 0)
        })
    }

    private fun text(t: String, size: Float = 14f, color: Int = pal.text2): TextView {
        val v = TextView(this).apply { text = t; textSize = size; setTextColor(color); setPadding(0, dpi(12f), 0, dpi(12f)) }
        row(v)
        return v
    }

    private fun button(label: String, primary: Boolean = false, danger: Boolean = false, onClick: () -> Unit): TextView {
        val base = if (primary) pal.accent else withAlpha(pal.accent, 28)
        val fg = if (primary) pal.onAccent else if (danger) pal.danger else pal.accent
        val b = TextView(this).apply {
            text = label
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(fg)
            background = PanelUi.keyBg(this@SettingsActivity, base, if (primary) withAlpha(pal.accent, 200) else withAlpha(pal.accent, 60), dpi(12f).toFloat())
            minimumHeight = dpi(48f)
            setPadding(dpi(16f), 0, dpi(16f), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val holder = LinearLayout(this).apply { setPadding(0, dpi(8f), 0, dpi(8f)) }
        holder.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row(holder)
        return b
    }

    private fun tint(): ColorStateList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(pal.accent, withAlpha(pal.text2, 160))
    )

    private fun switchRow(label: String, desc: String?, get: () -> Boolean, set: (Boolean) -> Unit) {
        val line = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpi(12f), 0, dpi(12f))
            minimumHeight = dpi(56f)
        }
        val sw = Switch(this).apply {
            isChecked = get()
            thumbTintList = tint()
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(withAlpha(pal.accent, 110), withAlpha(pal.text2, 70))
            )
            contentDescription = label
            setOnCheckedChangeListener { _, v -> if (!syncing) set(v) }
        }
        bound += { sw.isChecked = get() }
        line.addView(titleDesc(label, desc), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dpi(12f) })
        line.addView(sw)
        line.isClickable = true
        line.setOnClickListener { sw.toggle() }
        row(line)
    }

    private fun seekRow(label: String, min: Int, maxV: Int, unit: String, get: () -> Int, set: (Int) -> Unit, minLabel: String? = null) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dpi(12f), 0, dpi(8f)) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val value = TextView(this).apply { textSize = 15f; setTypeface(typeface, Typeface.BOLD); setTextColor(pal.accent) }
        fun show(v: Int) { value.text = if (v == min && minLabel != null) minLabel else "$v$unit" }
        show(get())
        head.addView(TextView(this).apply { text = label; textSize = 16f; setTextColor(pal.text) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(value)
        box.addView(head)
        val seek = SeekBar(this)
        box.addView(seek.apply {
            max = maxV - min
            progress = get() - min
            progressTintList = ColorStateList.valueOf(pal.accent)
            thumbTintList = ColorStateList.valueOf(pal.accent)
            contentDescription = label
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    val v = p + min
                    show(v)
                    if (fromUser) set(v)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(40f)))
        bound += {
            val v = get().coerceIn(min, maxV)
            seek.progress = v - min
            show(v)
        }
        row(box)
    }

    /** Pilihan tunggal berupa deretan tombol (mis. Kiri / Tengah / Kanan). [get] = indeks terpilih, -1 bila tidak ada. */
    private fun segmentRow(label: String, options: List<String>, get: () -> Int, onPick: (Int) -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dpi(12f), 0, dpi(10f)) }
        box.addView(TextView(this).apply { text = label; textSize = 16f; setTextColor(pal.text) })
        val line = LinearLayout(this).apply { setPadding(0, dpi(8f), 0, 0) }
        val views = ArrayList<TextView>()
        options.forEachIndexed { i, name ->
            val b = TextView(this).apply {
                text = name
                textSize = 14f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                minimumHeight = dpi(44f)
                isClickable = true
                isFocusable = true
                contentDescription = "$label: $name"
                setOnClickListener { onPick(i) }
            }
            views += b
            line.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dpi(3f), 0, dpi(3f), 0)
            })
        }
        fun paint() {
            val sel = get()
            views.forEachIndexed { i, b ->
                val on = i == sel
                b.setTextColor(if (on) pal.onAccent else pal.accent)
                b.background = roundedBg(if (on) pal.accent else withAlpha(pal.accent, 28), dpi(12f).toFloat())
            }
        }
        paint()
        bound += { paint() }
        box.addView(line)
        row(box)
    }

    private fun subheading(t: String) {
        row(TextView(this).apply {
            text = t
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(pal.text2)
            setPadding(0, dpi(14f), 0, dpi(2f))
        })
    }

    /** Pratinjau tema: latar, dua baris tombol, dan titik aksen; dipilih = garis tepi aksen. */
    private inner class Swatch(private val index: Int) : View(this@SettingsActivity) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()
        override fun onDraw(canvas: Canvas) {
            val t = Themes.builtin(index) ?: Themes.resolve(prefs)
            val d = resources.displayMetrics.density
            val selected = prefs.themeIndex == index
            r.set(2 * d, 2 * d, width - 2 * d, height - 2 * d)
            p.style = Paint.Style.FILL; p.color = t.bg
            canvas.drawRoundRect(r, 12 * d, 12 * d, p)
            // tombol
            for (row in 0..1) for (c in 0..3) {
                val x = r.left + 8 * d + c * ((r.width() - 16 * d) / 4f)
                val y = r.top + 10 * d + row * 14 * d
                p.color = if (row == 1 && c == 3) t.accent else if (c == 0 && row == 1) t.keySpecial else t.key
                canvas.drawRoundRect(x, y, x + (r.width() - 16 * d) / 4f - 3 * d, y + 10 * d, 3 * d, 3 * d, p)
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = if (selected) 3 * d else 1 * d
            p.color = if (selected) pal.accent else pal.divider
            canvas.drawRoundRect(r, 12 * d, 12 * d, p)
        }
    }

    private fun refreshThemeUi() {
        themeInfo.text = "Tema aktif: " + Themes.names[prefs.themeIndex.coerceIn(0, Themes.names.size - 1)]
        for (v in swatchViews) v.invalidate()
    }

    private fun themePicker() {
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dpi(12f), 0, dpi(8f)) }
        themeInfo = TextView(this).apply { textSize = 14f; setTextColor(pal.text2); setPadding(0, dpi(8f), 0, 0) }
        val perRow = 5
        for (chunk in Themes.order.chunked(perRow)) {
            val line = LinearLayout(this).apply { setPadding(0, 0, 0, dpi(6f)) }
            for (i in chunk) {
                val name = Themes.names[i]
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Tema $name"
                    setOnClickListener { prefs.themeIndex = i; refreshThemeUi() }
                }
                val sw = Swatch(i)
                swatchViews += sw
                cell.addView(sw, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(58f)))
                cell.addView(TextView(this).apply {
                    text = name; textSize = 12f; gravity = Gravity.CENTER; setTextColor(pal.text); maxLines = 2
                    setPadding(0, dpi(4f), 0, 0)
                })
                line.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dpi(3f), 0, dpi(3f), 0)
                })
            }
            // sel kosong agar baris terakhir tetap sejajar dengan baris di atasnya
            repeat(perRow - chunk.size) {
                line.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { setMargins(dpi(3f), 0, dpi(3f), 0) })
            }
            grid.addView(line)
        }
        grid.addView(themeInfo)
        row(grid)
        refreshThemeUi()
    }

    private fun build() {
        root.addView(TextView(this).apply {
            text = "ShinKey"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(pal.text)
        })
        root.addView(TextView(this).apply {
            text = "Keyboard cepat, ringkas, dan privat."
            textSize = 14f
            setTextColor(pal.text2)
            setPadding(0, dpi(2f), 0, 0)
        })

        section("Aktivasi", "Dua langkah agar ShinKey bisa dipakai di semua aplikasi.")
        statusView = text(statusText(), 14f, pal.text)
        button("1. Aktifkan keyboard", primary = true) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        button("2. Pilih keyboard") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        row(EditText(this).apply {
            hint = "Kolom uji: ketik di sini setelah keyboard dipilih"
            setTextColor(pal.text)
            setHintTextColor(pal.text2)
            minimumHeight = dpi(48f)
        })

        section("Tema dan tampilan", "Pilih tema, atur warna sendiri, atau pakai foto latar.")
        themePicker()
        text("Warna Custom: ketik kode hex (contoh #14002E); keyboard langsung berubah begitu kodenya valid. Teks yang kontrasnya terlalu rendah dikoreksi otomatis agar tetap terbaca.", 13f)
        colorField("Latar", prefs.customBg) { prefs.customBg = it }
        colorField("Tombol", prefs.customKey) { prefs.customKey = it }
        colorField("Teks", prefs.customText) { prefs.customText = it }
        colorField("Aksen", prefs.customAccent) { prefs.customAccent = it }
        button("Pilih foto latar") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) },
                reqImage
            )
        }
        button("Hapus foto latar", danger = true) {
            Themes.bgFile(this).delete()
            BackgroundCache.invalidate()
            prefs.useBgImage = false
            prefs.touchBackground()
        }
        seekRow("Gelapkan foto latar", 0, 90, "%", { prefs.bgDim }, { prefs.bgDim = it })
        seekRow("Kepekatan tombol", 10, 100, "%", { prefs.keyAlpha }, { prefs.keyAlpha = it })

        section("Tata letak")
        switchRow("Keyboard terpisah (split)", "Bagi keyboard menjadi kiri dan kanan agar nyaman dengan dua ibu jari.", { prefs.splitMode }, { prefs.splitMode = it })
        switchRow("Split otomatis di layar lebar", "Aktifkan split sendiri di tablet atau layar lebar.", { prefs.autoSplit }, { prefs.autoSplit = it })
        seekRow("Lebar celah split", 4, 30, "%", { prefs.splitGap }, { prefs.splitGap = it })
        switchRow("Simbol kecil di tombol", "Tahan tombol untuk mengetik simbol atau angka kecil di pojok kanan atas.", { prefs.hints }, { prefs.hints = it })
        switchRow("Baris angka di atas", null, { prefs.numberRow }, { prefs.numberRow = it })
        segmentRow("Susunan huruf", LetterArrangement.names, { prefs.letterLayout }, { prefs.letterLayout = it })
        text("Di layar pendek atau mode landscape, tinggi tombol dikecilkan otomatis agar kolom teks tetap terlihat.", 13f)

        section("Ukuran dan bentuk", "Semua perubahan langsung terlihat di pratinjau ini dan di keyboard yang sedang aktif. Di keyboard, tombol Ubah ukuran pada toolbar juga bisa dipakai.")
        val pv = KeyboardPreviewView(this)
        preview = pv
        val holder = LinearLayout(this).apply { setPadding(0, dpi(10f), 0, dpi(6f)) }
        holder.addView(pv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row(holder)
        subheading("Ukuran")
        seekRow("Tinggi tombol", KeyboardMetrics.KEY_HEIGHT_MIN, KeyboardMetrics.KEY_HEIGHT_MAX, "dp", { prefs.keyHeight }, { prefs.keyHeight = it })
        seekRow("Lebar keyboard", KeyboardMetrics.WIDTH_MIN, KeyboardMetrics.WIDTH_MAX, "%", { prefs.kbWidthPct }, { prefs.kbWidthPct = it })
        segmentRow("Posisi keyboard (untuk satu tangan)", listOf("Kiri", "Tengah", "Kanan"), { prefs.kbAlign }, { prefs.kbAlign = it })
        seekRow("Jarak dari bawah layar", 0, 48, "dp", { prefs.bottomOffset }, { prefs.bottomOffset = it })
        seekRow("Ukuran huruf tombol", 70, 140, "%", { prefs.fontScale }, { prefs.fontScale = it })
        button("Setel ulang ukuran") { prefs.resetSize() }
        subheading("Bentuk")
        segmentRow("Bentuk tombol", listOf("Kotak", "Membulat", "Kapsul"), { KeyboardMetrics.cornerPreset(prefs.keyCorner) },
            { prefs.keyCorner = KeyboardMetrics.cornerOfPreset(it) })
        seekRow("Kelengkungan sudut", 0, 100, "%", { prefs.keyCorner }, { prefs.keyCorner = it })
        seekRow("Jarak antartombol (mendatar)", 0, 14, "dp", { prefs.keyGapH }, { prefs.keyGapH = it })
        seekRow("Jarak antartombol (menurun)", 0, 16, "dp", { prefs.keyGapV }, { prefs.keyGapV = it })
        switchRow("Bayangan di bawah tombol", "Beri kesan tombol timbul.", { prefs.keyLip }, { prefs.keyLip = it })
        switchRow("Pratinjau tombol saat ditekan", "Huruf tampil besar di atas jari, dan simbol saat tombol ditahan.", { prefs.keyPopup }, { prefs.keyPopup = it })
        button("Setel ulang bentuk") { prefs.resetShape() }

        section("Mengetik")
        switchRow("Getar saat mengetik", null, { prefs.vibrate }, { prefs.vibrate = it })
        seekRow("Kekuatan getar", 0, 40, " ms", { prefs.vibrateMs }, { prefs.vibrateMs = it }, minLabel = "Ikuti sistem")
        switchRow("Suara saat mengetik", "Memakai bunyi ketukan bawaan Android dan mengikuti pengaturan Suara sentuh di sistem.", { prefs.keySound }, { prefs.keySound = it })
        seekRow("Volume suara ketukan", 10, 100, "%", { prefs.keyVolume }, { prefs.keyVolume = it })
        switchRow("Huruf kapital otomatis", "Awal kalimat diketik dengan huruf besar.", { prefs.autoCap }, { prefs.autoCap = it })
        switchRow("Spasi dua kali menjadi titik", null, { prefs.doubleSpace }, { prefs.doubleSpace = it })
        seekRow("Lama tekan untuk simbol", 200, 700, "ms", { prefs.longPressMs }, { prefs.longPressMs = it })
        switchRow("Ketik dengan geser (swipe)", "Geser jari melewati huruf untuk menulis satu kata. Lintasan tidak disimpan. Nonaktif otomatis di kolom sandi, email, dan URL.", { prefs.swipeTyping }, { prefs.swipeTyping = it })

        section("Toolbar", "Pilih ikon yang tampil di atas keyboard. Item Pengaturan selalu ada. Bila tidak muat, toolbar bisa digeser.")
        for (def in ToolbarItems.all) {
            if (!def.removable) continue
            switchRow(def.label, null,
                { ToolbarItems.isVisible(prefs.toolbarHidden, def.id) },
                { prefs.toolbarHidden = ToolbarItems.setVisible(prefs.toolbarHidden, def.id, it) })
        }

        section("Saran dan koreksi")
        switchRow("Tampilkan saran kata", "Bar saran menawarkan kata dan prediksi kata berikutnya.", { prefs.wordSuggest }, { prefs.wordSuggest = it })
        switchRow("Pelajari kata yang kamu ketik", "Kata baru disimpan hanya di perangkat ini, tidak pernah dikirim ke mana pun.", { prefs.learnWords }, { prefs.learnWords = it })
        switchRow("Koreksi otomatis", "Hanya memperbaiki salah ketik kecil pada kata yang dikenali. Tekan Hapus tepat setelahnya untuk membatalkan.", { prefs.autoCorrect }, { prefs.autoCorrect = it })

        section("Kamus pribadi", "Kata yang kamu ajarkan ke keyboard. Disimpan hanya di perangkat ini.")
        val dictInfo = text("", 14f, pal.text)
        bound += { dictInfo.text = "Kata Indonesia: ${words.count("id")}   |   Kata English: ${words.count("en")}" }
        button("Kelola kata Indonesia") { dictionaryDialog("id", "Kata Indonesia") }
        button("Kelola kata English") { dictionaryDialog("en", "Kata English") }
        button("Hapus semua kata yang dipelajari", danger = true) {
            confirm("Hapus semua kata yang dipelajari (Indonesia dan English)?") { words.clearAll(); syncAll() }
        }

        section("Pintasan teks", "Ketik pintasan lalu spasi, otomatis diganti teks yang lebih panjang. Tekan Hapus tepat setelahnya untuk membatalkan.")
        shortcutBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(shortcutBox)
        button("Tambah pintasan") { addShortcutDialog() }
        renderShortcuts()

        section("Clipboard dan email")
        switchRow("Riwayat clipboard", "Simpan teks yang kamu salin di perangkat agar bisa ditempel lagi.", { prefs.clipboardOn }, { prefs.clipboardOn = it })
        switchRow("Saran email", "Ketik beberapa huruf awal, akun lengkap muncul di bar saran. Tidak pernah dipelajari dari kolom sandi.", { prefs.emailSuggest }, { prefs.emailSuggest = it })
        switchRow("Simpan otomatis email yang diketik", null, { prefs.emailLearn }, { prefs.emailLearn = it })
        switchRow("Saran email di semua kolom teks", "Jika mati, saran email hanya muncul di kolom email.", { prefs.emailEverywhere }, { prefs.emailEverywhere = it })
        emailBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(emailBox)
        button("Tambah email manual") { addEmailDialog() }
        button("Tambah dari akun di perangkat") {
            @Suppress("DEPRECATION")
            val i = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), false, null, null, null, null)
            try { startActivityForResult(i, reqAccount) } catch (_: Exception) {
                Toast.makeText(this, "Tidak bisa membuka pemilih akun", Toast.LENGTH_SHORT).show()
            }
        }
        renderEmails()

        section("Privasi dan data")
        switchRow("Mode penyamaran", "Selama aktif, keyboard tidak mempelajari kata, tidak menyimpan email, dan tidak mencatat clipboard. Bisa juga dinyalakan dari ikon topi di toolbar keyboard.", { prefs.incognito }, { prefs.incognito = it })
        segmentRow("Hapus otomatis riwayat clipboard setelah", ClipPolicy.retentionLabels, { ClipPolicy.optionIndex(prefs.clipRetention) }, { prefs.clipRetention = ClipPolicy.retentionOptions[it] })
        text("Item clipboard yang disematkan tidak pernah dihapus otomatis.", 13f)
        button("Hapus riwayat clipboard sekarang", danger = true) {
            confirm("Hapus riwayat clipboard (kecuali yang disematkan)?") {
                clips.clearUnpinned()
                Toast.makeText(this, "Riwayat clipboard dihapus", Toast.LENGTH_SHORT).show()
            }
        }

        section("Cadangan dan setel ulang", "Cadangan hanya berisi pengaturan. Kata yang dipelajari, clipboard, email, dan foto latar tidak ikut.")
        button("Ekspor pengaturan ke berkas") { exportSettings() }
        button("Impor pengaturan dari berkas") { importSettings() }
        button("Setel ulang semua pengaturan", danger = true) {
            confirm("Kembalikan semua pengaturan ke bawaan? Kata yang dipelajari tidak terhapus.") { prefs.resetAll() }
        }
        button("Hapus semua data pribadi", danger = true) {
            confirm("Hapus kata yang dipelajari, pintasan teks, riwayat clipboard, dan email tersimpan? Pengaturan tidak berubah.") {
                words.clearAll(); shortcuts.clear(); clips.clearAll(); emails.clear()
                renderEmails(); renderShortcuts(); syncAll()
                Toast.makeText(this, "Data pribadi dihapus", Toast.LENGTH_SHORT).show()
            }
        }

        section("Tentang")
        text("Semua data (kata yang dipelajari, clipboard, email, pintasan) hanya disimpan di perangkat ini dan tidak ikut pencadangan otomatis. ShinKey tidak memakai telemetri dan tidak mengirim ketikan ke server. Terjemahan berjalan di perangkat; internet hanya dipakai sekali untuk mengunduh model bahasa.", 13f)
        text("Versi 0.5.0. Sumber dan lisensi kamus: DATA_LICENSES.md di repository.", 13f)
    }

    // ---------- dialog dan berkas ----------

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton("Ya") { _, _ -> action() }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun renderShortcuts() {
        shortcutBox.removeAllViews()
        val list = shortcuts.all()
        if (list.isEmpty()) {
            shortcutBox.addView(TextView(this).apply {
                text = "Belum ada pintasan. Contoh: ketik \"otw\" lalu spasi menjadi \"Otw, sampai sebentar lagi\"."
                textSize = 13f; setTextColor(pal.text2); setPadding(0, dpi(12f), 0, dpi(12f))
            })
            return
        }
        for ((k, v) in list) {
            val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(52f) }
            line.addView(titleDesc(k, v.replace('\n', ' ')), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(TextView(this).apply {
                text = "Hapus"; textSize = 14f; setTextColor(pal.danger); gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                minimumHeight = dpi(44f); minimumWidth = dpi(56f)
                isClickable = true
                contentDescription = "Hapus pintasan $k"
                setOnClickListener { shortcuts.remove(k); renderShortcuts() }
            })
            shortcutBox.addView(line)
        }
    }

    private fun addShortcutDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(20f), dpi(8f), dpi(20f), 0) }
        val key = EditText(this).apply {
            hint = "Pintasan (contoh: otw)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine()
        }
        val exp = EditText(this).apply {
            hint = "Diganti dengan (contoh: Otw, sampai sebentar lagi)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }
        box.addView(key)
        box.addView(exp)
        AlertDialog.Builder(this)
            .setTitle("Tambah pintasan teks")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                if (shortcuts.put(key.text.toString(), exp.text.toString())) renderShortcuts()
                else toast("Pintasan tidak valid: 2-20 huruf, dan teks pengganti tidak boleh kosong")
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Kelola kata yang dipelajari: cari, hapus satu per satu, atau tambah manual. */
    private fun dictionaryDialog(lang: String, title: String) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dpi(20f), dpi(8f), dpi(20f), 0) }
        val search = EditText(this).apply { hint = "Cari kata"; setSingleLine() }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        val add = EditText(this).apply { hint = "Tambah kata baru"; setSingleLine() }

        fun render() {
            list.removeAllViews()
            val items = words.list(lang, search.text.toString(), 100)
            if (items.isEmpty()) {
                list.addView(TextView(this).apply { text = "Tidak ada kata."; textSize = 14f; setPadding(0, dpi(12f), 0, dpi(12f)) })
                return
            }
            for ((w, n) in items) {
                val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(44f) }
                line.addView(TextView(this).apply { text = "$w  (${n}x)"; textSize = 15f },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                line.addView(TextView(this).apply {
                    text = "Hapus"; textSize = 14f; setTextColor(pal.danger); gravity = Gravity.CENTER
                    setTypeface(typeface, Typeface.BOLD)
                    minimumHeight = dpi(44f); minimumWidth = dpi(56f)
                    isClickable = true
                    contentDescription = "Hapus kata $w"
                    setOnClickListener { words.remove(lang, w); render(); syncAll() }
                })
                list.addView(line)
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = render()
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        box.addView(search)
        box.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(260f)))
        box.addView(add)
        render()
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Tambah") { _, _ ->
                val w = add.text.toString()
                if (w.isNotBlank()) {
                    if (words.add(lang, w)) syncAll()
                    else toast("Kata tidak valid: hanya huruf, apostrof, atau tanda hubung (2-40 karakter)")
                }
            }
            .setNegativeButton("Selesai", null)
            .show()
    }

    private fun exportSettings() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "shinkey-pengaturan.json")
        }
        try { startActivityForResult(i, reqExport) } catch (_: Exception) { toast("Tidak bisa membuka pemilih berkas") }
    }

    private fun importSettings() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try { startActivityForResult(i, reqImport) } catch (_: Exception) { toast("Tidak bisa membuka pemilih berkas") }
    }

    private fun writeExport(uri: Uri) {
        try {
            val json = SettingsBackup.toJson(prefs.exportAll())
            val out = contentResolver.openOutputStream(uri, "wt") ?: throw IllegalStateException("Berkas tujuan tidak bisa ditulis")
            out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            toast("Pengaturan diekspor")
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal mengekspor: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun readImport(uri: Uri) {
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Berkas tidak bisa dibaca")
            if (bytes.size > 65536) throw IllegalArgumentException("Berkas terlalu besar untuk cadangan pengaturan")
            val parsed = SettingsBackup.parse(String(bytes, Charsets.UTF_8))
            prefs.importAll(parsed.values)
            toast("${parsed.values.size} pengaturan diimpor" + if (parsed.skipped > 0) ", ${parsed.skipped} dilewati" else "")
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal mengimpor: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /** Kolom kode warna. Begitu kodenya valid, [onValid] dipanggil dan tema Custom dipakai: keyboard berubah seketika. */
    private fun colorField(label: String, value: String, onValid: (String) -> Unit): EditText {
        val f = EditText(this).apply {
            hint = label; setText(value); setSingleLine()
            setTextColor(pal.text); setHintTextColor(pal.text2)
            minimumHeight = dpi(48f)
            contentDescription = "Kode warna $label"
        }
        val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val chip = View(this)
        fun paintChip() {
            val c = runCatching { Color.parseColor(f.text.toString().trim()) }.getOrNull()
            chip.background = roundedBg(c ?: 0, dpi(8f).toFloat()).also { if (c == null) it.setStroke(dpi(2f), pal.danger) }
        }
        paintChip()
        f.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                paintChip()
                val t = s?.toString()?.trim().orEmpty()
                if (syncing || runCatching { Color.parseColor(t) }.isFailure) return
                onValid(t)
                prefs.themeIndex = 4
            }
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        })
        line.addView(TextView(this).apply { text = label; textSize = 14f; setTextColor(pal.text) },
            LinearLayout.LayoutParams(dpi(64f), ViewGroup.LayoutParams.WRAP_CONTENT))
        line.addView(f, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        line.addView(chip, LinearLayout.LayoutParams(dpi(32f), dpi(32f)).apply { leftMargin = dpi(8f) })
        row(line)
        return f
    }

    private fun renderEmails() {
        emailBox.removeAllViews()
        val list = emails.all()
        if (list.isEmpty()) {
            emailBox.addView(TextView(this).apply { text = "Belum ada email tersimpan."; textSize = 13f; setTextColor(pal.text2); setPadding(0, dpi(12f), 0, dpi(12f)) })
            return
        }
        for (e in list) {
            val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(48f) }
            line.addView(TextView(this).apply { text = e.address; textSize = 15f; setTextColor(pal.text) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(TextView(this).apply {
                text = "Hapus"; textSize = 14f; setTextColor(pal.danger); gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                minimumHeight = dpi(44f); minimumWidth = dpi(56f)
                isClickable = true
                contentDescription = "Hapus ${e.address}"
                setOnClickListener { emails.remove(e.address); renderEmails() }
            })
            emailBox.addView(line)
        }
    }

    private fun addEmailDialog() {
        val input = EditText(this).apply { hint = "nama@gmail.com"; setSingleLine() }
        AlertDialog.Builder(this)
            .setTitle("Tambah email")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                if (emails.bump(input.text.toString(), 5)) renderEmails()
                else Toast.makeText(this, "Format email tidak valid", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            reqImage -> data.data?.let { saveBackground(it) }
            reqExport -> data.data?.let { writeExport(it) }
            reqImport -> data.data?.let { readImport(it) }
            reqAccount -> {
                val name = data.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
                if (name != null && emails.bump(name, 5)) renderEmails()
            }
        }
    }

    private fun saveBackground(uri: Uri) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (bmp == null) {
                Toast.makeText(this, "Gambar tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                return
            }
            // tulis ke berkas sementara lalu ganti nama, supaya keyboard tidak pernah membaca foto yang setengah jadi
            val tmp = File(filesDir, "bg.tmp")
            FileOutputStream(tmp).use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
            val target = Themes.bgFile(this)
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            BackgroundCache.invalidate()
            prefs.useBgImage = true
            prefs.touchBackground()    // memicu keyboard aktif memuat foto baru walau use_bg_image sudah true
            Toast.makeText(this, "Foto latar disimpan", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal menyimpan foto: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
