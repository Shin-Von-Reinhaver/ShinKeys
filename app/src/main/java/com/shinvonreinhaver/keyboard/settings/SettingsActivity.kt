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
import android.graphics.drawable.Drawable
import android.graphics.drawable.StateListDrawable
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.shinvonreinhaver.keyboard.data.BlacklistStore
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
import com.shinvonreinhaver.keyboard.layout.QuickPlacement
import com.shinvonreinhaver.keyboard.theme.BackgroundCache
import com.shinvonreinhaver.keyboard.theme.Themes
import com.shinvonreinhaver.keyboard.view.Icon
import com.shinvonreinhaver.keyboard.view.IconDrawable
import com.shinvonreinhaver.keyboard.view.IconView
import com.shinvonreinhaver.keyboard.view.KeyboardPreviewView
import com.shinvonreinhaver.keyboard.view.PanelUi
import com.shinvonreinhaver.keyboard.view.ToggleView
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
    private lateinit var blacklist: BlacklistStore
    private var page: String? = null
    private lateinit var blacklistBox: LinearLayout
    private lateinit var actionsBox: LinearLayout
    private var statusTitle: TextView? = null
    private var statusAction: (() -> Unit)? = null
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
        blacklist = BlacklistStore.of(this)
        page = intent?.getStringExtra("page")
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        pal = SettingsPalette.forNight(night)

        val scroll = ScrollView(this).apply { setBackgroundColor(pal.bg); isFillViewport = true }
        // konten dipusatkan dan dibatasi lebarnya supaya nyaman di tablet dan layar landscape
        val outer = LinearLayout(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(20f), dpi(8f), dpi(20f), dpi(40f))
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
        refreshStatus()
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
        if (::actionsBox.isInitialized) renderActions()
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

    /** Judul kelompok: teks kecil berwarna aksen, seperti di SwiftKey/FUTO (tanpa kartu). */
    private fun section(title: String, desc: String? = null) {
        root.addView(TextView(this).apply {
            text = title
            textSize = 13f
            setTextColor(pal.accent)
            setPadding(dpi(12f), dpi(20f), 0, dpi(if (desc == null) 8f else 2f))
        })
        if (desc != null) root.addView(TextView(this).apply {
            text = desc
            textSize = 13f
            setTextColor(pal.text2)
            setPadding(0, 0, 0, dpi(6f))
        })
    }

    /** Menambah baris ke halaman. Baris datar tanpa garis pemisah, supaya terlihat ringkas. */
    private fun row(v: View) {
        root.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** Latar kartu satu baris; baris yang bisa diketuk berubah warna saat ditekan. */
    private fun cardBg(clickable: Boolean): Drawable {
        val r = dpi(18f).toFloat()
        if (!clickable) return roundedBg(pal.card, r)
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), roundedBg(Themes.mix(pal.card, pal.accent, 0.18f), r))
            addState(intArrayOf(), roundedBg(pal.card, r))
        }
    }

    /** Menambah satu baris sebagai kartu bulat tersendiri (gaya daftar pengaturan REX). */
    private fun cardRow(v: View) {
        v.background = cardBg(v.isClickable)
        v.setPadding(maxOf(v.paddingLeft, dpi(16f)), v.paddingTop, maxOf(v.paddingRight, dpi(16f)), v.paddingBottom)
        root.addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dpi(2f); bottomMargin = dpi(2f)
        })
    }

    /** Saklar Material 3 berwarna sesuai palet halaman. [onChange] hanya dipanggil oleh sentuhan pengguna. */
    private fun makeToggle(label: String, initial: Boolean, onChange: (Boolean) -> Unit): ToggleView = ToggleView(this).apply {
        trackOn = pal.accent
        thumbOn = if (Themes.isLight(pal.bg)) 0xFFFFFFFF.toInt() else Themes.mix(pal.accent, 0xFF000000.toInt(), 0.72f)
        iconOn = pal.accent
        trackOff = Themes.mix(pal.card, pal.text, 0.10f)
        outlineOff = pal.text2
        thumbOff = pal.text2
        iconOff = pal.card
        checked = initial
        contentDescription = label
        onToggle = onChange
    }

    /** Warna chip ikon tiap kategori di halaman utama (nuansa beragam seperti daftar pengaturan REX). */
    private fun categoryColor(id: String): Int = when (id) {
        "typing" -> 0xFF7DA7FF
        "predict" -> 0xFFC59BFF
        "layout" -> 0xFF5ED0C7
        "theme" -> 0xFFFFA8C5
        "actions" -> 0xFFF2C35B
        "clipboard" -> 0xFF8FD16B
        "emoji" -> 0xFFFFB86B
        "voice" -> 0xFFFF8A8A
        "sound" -> 0xFF6BC7F2
        "privacy" -> 0xFF9FA8FF
        else -> 0xFFB4B9C0
    }.toInt()

    private fun titleDesc(title: String, desc: String?): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(this@SettingsActivity).apply { text = title; textSize = 16f; setTypeface(typeface, Typeface.BOLD); setTextColor(pal.text) })
        if (desc != null) addView(TextView(this@SettingsActivity).apply {
            text = desc; textSize = 13f; setTextColor(pal.text2); setPadding(0, dpi(2f), 0, 0)
        })
    }

    private fun text(t: String, size: Float = 13f, color: Int = pal.text2): TextView {
        val v = TextView(this).apply { text = t; textSize = size; setTextColor(color); setPadding(0, dpi(10f), 0, dpi(10f)) }
        row(v)
        return v
    }

    /** Bar atas halaman: panah kembali dan judul. */
    private fun appBar(title: String, back: Boolean = true) {
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(64f) }
        if (back) bar.addView(IconView(this).apply {
            icon = Icon.BACK
            tint = pal.text
            pressedColor = withAlpha(pal.text, 30)
            iconDp = 22f
            background = roundedBg(withAlpha(pal.text, 22), dpi(20f).toFloat())     // tombol kembali bulat
            contentDescription = "Kembali"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dpi(40f), dpi(40f)))
        bar.addView(TextView(this).apply {
            text = title
            textSize = if (back) 22f else 28f
            setTextColor(pal.accent)
            if (!back) setPadding(0, dpi(8f), 0, 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (back) leftMargin = dpi(16f) })
        row(bar)
        this.title = title
    }

    /** Baris yang bisa diketuk (judul, keterangan): menuju halaman lain atau menjalankan aksi. */
    private fun linkRow(title: String, desc: String?, danger: Boolean = false, icon: Icon? = null, iconColor: Int? = null, onClick: () -> Unit): TextView {
        val box = titleDesc(title, desc)
        val titleView = box.getChildAt(0) as TextView
        if (danger) titleView.setTextColor(pal.danger)
        val line = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpi(12f), 0, dpi(12f))
            minimumHeight = dpi(56f)
            isClickable = true
            isFocusable = true
            contentDescription = if (desc != null) "$title. $desc" else title
            setOnClickListener { onClick() }
        }
        if (icon != null) {
            val tintColor = iconColor ?: if (danger) pal.danger else pal.accent
            line.setPadding(dpi(16f), dpi(10f), dpi(12f), dpi(10f))
            line.addView(ImageView(this).apply {
                setImageDrawable(IconDrawable(icon, tintColor, dpi(22f)))
                scaleType = ImageView.ScaleType.CENTER
                background = roundedBg(withAlpha(tintColor, 40), dpi(22f).toFloat())     // chip bulat
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dpi(44f), dpi(44f)).apply { rightMargin = dpi(16f) })
        }
        line.addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (icon != null) line.addView(ImageView(this).apply {
            setImageDrawable(IconDrawable(Icon.ARROW_RIGHT, pal.text2, dpi(18f)))
            scaleType = ImageView.ScaleType.CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dpi(24f), dpi(24f)))
        cardRow(line)
        return titleView
    }

    private fun open(p: String) {
        startActivity(Intent(this, SettingsActivity::class.java).putExtra("page", p))
    }

    /** Tombol isi (aksi utama atau berbahaya). Dipakai hemat; sebagian besar aksi memakai [linkRow]. */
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

    /** Baris saklar. [enabledIf] false = baris diredupkan dan tidak bisa diubah (mis. bergantung pada pengaturan lain). */
    private fun switchRow(label: String, desc: String?, get: () -> Boolean, set: (Boolean) -> Unit, enabledIf: () -> Boolean = { true }) {
        val line = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpi(12f), 0, dpi(12f))
            minimumHeight = dpi(56f)
        }
        val sw = makeToggle(label, get(), set)
        fun applyEnabled() {
            val on = enabledIf()
            line.alpha = if (on) 1f else 0.4f
            sw.isEnabled = on
            line.isClickable = on
        }
        bound += { sw.checked = get(); applyEnabled() }
        line.addView(titleDesc(label, desc), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dpi(12f) })
        line.addView(sw)
        line.isClickable = true
        line.setOnClickListener { sw.toggle() }
        applyEnabled()
        cardRow(line)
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
        cardRow(box)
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
                b.setTextColor(if (on) pal.onAccent else pal.text)
                b.background = roundedBg(if (on) pal.accent else withAlpha(pal.text, 22), dpi(22f).toFloat())      // pil, gaya segmen REX
                b.text = if (on) "\u2713  " + options[i] else options[i]
            }
        }
        paint()
        bound += { paint() }
        box.addView(line)
        cardRow(box)
    }

    /** Pilihan tunggal dari daftar panjang: baris berisi nilai saat ini, ketukan membuka dialog daftar pilihan. */
    private fun chooseRow(label: String, options: List<String>, get: () -> Int, onPick: (Int) -> Unit) {
        fun current() = options[get().coerceIn(0, options.size - 1)]
        val title = linkRow(label, current()) {
            AlertDialog.Builder(this)
                .setTitle(label)
                .setSingleChoiceItems(options.toTypedArray(), get().coerceIn(0, options.size - 1)) { d, which -> onPick(which); d.dismiss() }
                .setNegativeButton("Batal", null)
                .show()
        }
        val desc = (title.parent as LinearLayout).getChildAt(1) as TextView
        bound += { desc.text = current() }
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
            val t = Themes.forIndex(index, prefs, this@SettingsActivity)
            val d = resources.displayMetrics.density
            val selected = prefs.themeIndex == index
            r.set(2 * d, 2 * d, width - 2 * d, height - 2 * d)
            p.style = Paint.Style.FILL; p.color = t.bg
            p.shader = t.bgEnd?.let { android.graphics.LinearGradient(0f, r.top, 0f, r.bottom, t.bg, it, android.graphics.Shader.TileMode.CLAMP) }
            canvas.drawRoundRect(r, 12 * d, 12 * d, p)
            p.shader = null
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
        val perRow = 4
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
        when (page) {
            "typing" -> typingPage()
            "predict" -> predictPage()
            "layout" -> layoutPage()
            "resize" -> resizePage()
            "shape" -> shapePage()
            "theme" -> themePage()
            "colors" -> colorsPage()
            "background" -> backgroundPage()
            "actions" -> actionsPage()
            "clipboard" -> clipboardPage()
            "emoji" -> emojiPage()
            "voice" -> voicePage()
            "sound" -> soundPage()
            "privacy" -> privacyPage()
            "about" -> aboutPage()
            "shortcuts" -> shortcutsPage()
            "blacklist" -> blacklistPage()
            "emails" -> emailsPage()
            "test" -> testPage()
            else -> hub()
        }
    }

    // ---------- halaman utama: daftar kategori ----------

    private fun hub() {
        appBar("ShinKey", back = false)
        text("Keyboard cepat, ringkas, dan privat.")
        val search = EditText(this).apply {
            hint = "Cari pengaturan\u2026"
            textSize = 15f
            setSingleLine(true)
            setTextColor(pal.text)
            setHintTextColor(pal.text2)
            background = roundedBg(withAlpha(pal.text, 18), dpi(28f).toFloat())
            setPadding(dpi(18f), 0, dpi(18f), 0)
            setCompoundDrawablesRelativeWithIntrinsicBounds(IconDrawable(Icon.SEARCH, pal.text2, dpi(20f)), null, null, null)
            compoundDrawablePadding = dpi(12f)
            contentDescription = "Cari pengaturan"
        }
        root.addView(search, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(52f)).apply { topMargin = dpi(8f); bottomMargin = dpi(8f) })
        val title = linkRow("Aktifkan ShinKey", "x", icon = Icon.KEYBOARD, iconColor = pal.accent) { statusAction?.invoke() }
        statusTitle = title
        statusView = (title.parent as LinearLayout).getChildAt(1) as TextView
        refreshStatus()
        val categories = listOf(
            Triple("typing", "Mengetik", "Koreksi, huruf besar, spasi, input gerakan"),
            Triple("predict", "Prediksi & saran", "Saran kata, kamus pribadi, pintasan teks"),
            Triple("layout", "Tata letak & tombol", "Ukuran, susunan huruf, simbol, aksen"),
            Triple("theme", "Tema", "Warna, foto latar, tampilan tombol"),
            Triple("actions", "Toolbar & aksi", "Pilih tombol aksi dan atur urutannya"),
            Triple("clipboard", "Papan klip", "Riwayat, penyimpanan, saran tempel"),
            Triple("emoji", "Emoji", "Prediksi emoji dan tombol emoji"),
            Triple("voice", "Input suara", "Pengetikan suara dan izin mikrofon"),
            Triple("sound", "Suara & getar", "Getar dan suara ketukan"),
            Triple("privacy", "Privasi & data", "Mode penyamaran, cadangan, hapus data"),
            Triple("about", "Tentang", "Versi dan lisensi")
        )
        val keywords = mapOf(
            "typing" to "ketik koreksi otomatis huruf besar kapital spasi titik gerakan swipe geser autocorrect",
            "predict" to "prediksi saran kata kamus pintasan teks larangan",
            "layout" to "tata letak susunan qwerty qwertz azerty colemak workman norman ukuran tinggi split terpisah simbol aksen angka panah",
            "theme" to "tema warna gelap terang latar foto gradien bentuk tombol",
            "actions" to "toolbar aksi tombol urutan",
            "clipboard" to "papan klip salin tempel riwayat",
            "emoji" to "emoji prediksi",
            "voice" to "suara mikrofon dikte bicara",
            "sound" to "suara getar haptik ketukan",
            "privacy" to "privasi penyamaran incognito cadangan ekspor impor hapus data setel ulang",
            "about" to "tentang versi lisensi"
        )
        val entries = ArrayList<Pair<View, String>>()
        for ((id, t, d) in categories) {
            val tv = linkRow(t, d, icon = categoryIcon(id), iconColor = categoryColor(id)) { open(id) }
            entries += ((tv.parent as View).parent as View) to "$t $d ${keywords[id] ?: ""}".lowercase()
        }
        val empty = text("Tidak ada pengaturan yang cocok.")
        empty.visibility = View.GONE
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val words = s?.toString().orEmpty().trim().lowercase().split(' ').filter { it.isNotEmpty() }
                var shown = 0
                for ((v, hay) in entries) {
                    val ok = words.all { hay.contains(it) }
                    v.visibility = if (ok) View.VISIBLE else View.GONE
                    if (ok) shown++
                }
                empty.visibility = if (shown == 0) View.VISIBLE else View.GONE
            }
        })
        // jangan biarkan kolom pencarian merebut fokus (dan memunculkan keyboard) saat halaman dibuka
        root.isFocusableInTouchMode = true
        root.requestFocus()
    }

    private fun categoryIcon(id: String): Icon = when (id) {
        "typing" -> Icon.KEYBOARD
        "predict" -> Icon.SPARKLE
        "layout" -> Icon.LAYOUT
        "theme" -> Icon.PALETTE
        "actions" -> Icon.APPS
        "clipboard" -> Icon.CLIPBOARD
        "emoji" -> Icon.EMOJI
        "voice" -> Icon.MIC
        "sound" -> Icon.SOUND
        "privacy" -> Icon.SHIELD
        else -> Icon.INFO
    }

    private fun refreshStatus() {
        val title = statusTitle ?: return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        when {
            !enabled -> {
                title.text = "Aktifkan ShinKey"
                statusView.text = "Ketuk untuk menyalakan ShinKey di pengaturan perangkat"
                statusAction = { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            }
            current.startsWith(packageName) -> {
                title.text = "ShinKey aktif"
                statusView.text = "Ketuk untuk mencoba mengetik"
                statusAction = { open("test") }
            }
            else -> {
                title.text = "Pilih ShinKey sebagai keyboard"
                statusView.text = "Ketuk untuk memilih ShinKey dari daftar keyboard"
                statusAction = { (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }
            }
        }
    }

    private fun testPage() {
        appBar("Coba mengetik")
        text("Ketuk kolom di bawah. Perubahan pengaturan langsung terlihat di keyboard yang sedang tampil.")
        row(EditText(this).apply {
            hint = "Ketik di sini"
            setTextColor(pal.text)
            setHintTextColor(pal.text2)
            minimumHeight = dpi(56f)
            minLines = 3
            gravity = Gravity.TOP
        })
    }

    // ---------- Mengetik ----------

    private fun typingPage() {
        appBar("Mengetik")
        switchRow("Koreksi otomatis", "Memperbaiki salah ketik kecil pada kata yang dikenali", { prefs.autoCorrect }, { prefs.autoCorrect = it })
        switchRow("Batalkan koreksi otomatis pada backspace", "Backspace setelah koreksi otomatis mengembalikan teks asli", { prefs.undoAutocorrect }, { prefs.undoAutocorrect = it }) { prefs.autoCorrect }
        switchRow("Sisipan prediksi cepat", "Mengetuk spasi menyisipkan prediksi kata berikutnya, meskipun belum memulai kata", { prefs.quickInsert }, { prefs.quickInsert = it }) { prefs.wordSuggest }
        switchRow("Spasi setelah memilih saran", "Otomatis menambah spasi setelah saran dipilih", { prefs.spaceAfterSuggest }, { prefs.spaceAfterSuggest = it })
        switchRow("Titik cepat", "Mengetuk spasi dua kali menyisipkan titik", { prefs.doubleSpace }, { prefs.doubleSpace = it })
        switchRow("Huruf besar otomatis", "Otomatis huruf besar di awal kalimat", { prefs.autoCap }, { prefs.autoCap = it })
        switchRow("Otomatis spasi", "Menyisipkan spasi setelah tanda baca saat Anda lanjut mengetik huruf", { prefs.autoSpacePunct }, { prefs.autoSpacePunct = it })
        switchRow("Kontrol kursor", "Ketuk dan tahan spasi, lalu geser untuk menggerakkan kursor", { prefs.spaceCursor }, { prefs.spaceCursor = it })
        switchRow("Hapus cepat", "Geser dari tombol hapus ke kiri untuk memilih dan menghapus teks", { prefs.swipeDelete }, { prefs.swipeDelete = it })
        switchRow("Hapus teks tempel sekaligus", "Backspace tepat setelah menempel menghapus seluruh teks yang ditempel", { prefs.deletePasted }, { prefs.deletePasted = it })
        section("Input gerakan")
        switchRow("Input gerakan", "Geser jari melewati huruf untuk menulis satu kata. Nonaktif otomatis di kolom sandi, email, dan URL", { prefs.swipeTyping }, { prefs.swipeTyping = it })
        switchRow("Tambahkan spasi setelah input gerakan", "Spasi otomatis setelah kata hasil gerakan", { prefs.swipeSpace }, { prefs.swipeSpace = it }) { prefs.swipeTyping }
        switchRow("Tingkatkan sensitivitas", "Gerakan lebih mudah terdeteksi", { prefs.swipeSensitive }, { prefs.swipeSensitive = it }) { prefs.swipeTyping }
        section("Ketepatan")
        switchRow("Deteksi ketukan cerdas", "Memakai kamus untuk memilih huruf yang cocok saat ketukan jatuh di perbatasan dua tombol", { prefs.smartHit }, { prefs.smartHit = it })
        switchRow("Sembunyikan saat keyboard fisik terhubung", "Keyboard layar tidak muncul bila keyboard fisik atau USB terpasang", { prefs.hideOnHwKeyboard }, { prefs.hideOnHwKeyboard = it })
        section("Data")
        linkRow("Hapus data pengetikan", "Anda akan kehilangan kata yang telah Anda ajarkan ke ShinKey", danger = true) {
            confirm("Hapus semua kata yang dipelajari (Indonesia dan English)?") { words.clearAll(); toast("Data pengetikan dihapus") }
        }
    }

    // ---------- Prediksi & saran ----------

    private fun predictPage() {
        appBar("Prediksi & saran")
        switchRow("Tampilkan saran koreksi", "Tampilkan kata yang disarankan ketika mengetik", { prefs.wordSuggest }, { prefs.wordSuggest = it })
        switchRow("Saran hasil personalisasi", "Belajar dari kata yang Anda ketik untuk meningkatkan saran. Hanya disimpan di perangkat ini", { prefs.learnWords }, { prefs.learnWords = it })
        segmentRow("Jumlah saran di bar", listOf("2 alternatif", "3 alternatif"), { prefs.suggestCount - 2 }, { prefs.suggestCount = it + 2 })
        section("Kamus pribadi")
        val dictId = linkRow("Kata Indonesia", "") { dictionaryDialog("id", "Kata Indonesia") }
        val dictEn = linkRow("Kata English", "") { dictionaryDialog("en", "Kata English") }
        bound += {
            ((dictId.parent as LinearLayout).getChildAt(1) as? TextView)?.text = "${words.count("id")} kata dipelajari"
            ((dictEn.parent as LinearLayout).getChildAt(1) as? TextView)?.text = "${words.count("en")} kata dipelajari"
        }
        linkRow("Pintasan teks", "Ketik pintasan lalu spasi, diganti teks yang lebih panjang") { open("shortcuts") }
        linkRow("Daftar kata terlarang", "Kata yang tidak pernah disarankan atau dipakai untuk koreksi") { open("blacklist") }
        section("Email")
        switchRow("Saran email", "Ketik beberapa huruf awal, akun lengkap muncul di bar saran. Tidak pernah dipelajari dari kolom sandi", { prefs.emailSuggest }, { prefs.emailSuggest = it })
        switchRow("Simpan otomatis email yang diketik", null, { prefs.emailLearn }, { prefs.emailLearn = it }) { prefs.emailSuggest }
        switchRow("Saran email di semua kolom teks", "Jika mati, saran email hanya muncul di kolom email", { prefs.emailEverywhere }, { prefs.emailEverywhere = it }) { prefs.emailSuggest }
        linkRow("Email tersimpan", "Tambah atau hapus akun email untuk saran") { open("emails") }
    }

    private fun shortcutsPage() {
        appBar("Pintasan teks")
        text("Ketik pintasan lalu spasi, otomatis diganti teks yang lebih panjang. Tekan Hapus tepat setelahnya untuk membatalkan.")
        shortcutBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(shortcutBox)
        linkRow("Tambah pintasan", null) { addShortcutDialog() }
        renderShortcuts()
    }

    private fun blacklistPage() {
        appBar("Daftar kata terlarang")
        text("Kata di daftar ini tidak akan disarankan, tidak dipakai untuk koreksi otomatis, dan tidak muncul dari input gerakan.")
        blacklistBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(blacklistBox)
        linkRow("Tambah kata", null) { addBlacklistDialog() }
        renderBlacklist()
    }

    private fun emailsPage() {
        appBar("Email tersimpan")
        emailBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(emailBox)
        linkRow("Tambah email manual", null) { addEmailDialog() }
        linkRow("Tambah dari akun di perangkat", null) {
            @Suppress("DEPRECATION")
            val i = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), false, null, null, null, null)
            try { startActivityForResult(i, reqAccount) } catch (_: Exception) {
                Toast.makeText(this, "Tidak bisa membuka pemilih akun", Toast.LENGTH_SHORT).show()
            }
        }
        renderEmails()
    }

    // ---------- Tata letak & tombol ----------

    private fun layoutPage() {
        appBar("Tata letak & tombol")
        linkRow("Ubah ukuran", "Anda dapat mengubah ukuran keyboard, membuatnya satu tangan, atau terpisah") { open("resize") }
        linkRow("Bentuk tombol", "Sudut, jarak antartombol, dan bayangan") { open("shape") }
        switchRow("Baris angka", "Selalu tampilkan baris angka di bagian atas keyboard Anda", { prefs.numberRow }, { prefs.numberRow = it })
        switchRow("Tombol panah", "Menampilkan baris tombol panah di bawah keyboard", { prefs.arrowKeys }, { prefs.arrowKeys = it })
        switchRow("Tata letak diperluas", "Menampilkan tombol panah kiri dan kanan di samping spasi", { prefs.extendedLayout }, { prefs.extendedLayout = it })
        quickKeyRows()
        chooseRow("Susunan huruf", LetterArrangement.names, { prefs.letterLayout }, { prefs.letterLayout = it })
        switchRow("Simbol tekan lama", "Selalu tampilkan simbol tekan lama pada keyboard", { prefs.hints }, { prefs.hints = it })
        switchRow("Karakter beraksen", "Tekan lama untuk melihat semua aksen yang tersedia", { prefs.accents }, { prefs.accents = it })
        switchRow("Titik cepat pada tombol titik", "Tekan lama titik atau koma untuk tanda baca lain", { prefs.quickPeriod }, { prefs.quickPeriod = it })
        switchRow("Pop-up tombol", "Menampilkan pop-up ketika mengetuk tombol di keyboard", { prefs.keyPopup }, { prefs.keyPopup = it })
        switchRow("Teks tombol besar", "Tampilkan teks yang lebih besar pada tombol keyboard", { prefs.bigText }, { prefs.bigText = it })
        switchRow("Tampilkan toolbar aksi", "Baris ikon aksi di atas keyboard. Bisa juga disembunyikan dengan panah di bar saran", { prefs.showToolbar }, { prefs.showToolbar = it })
        switchRow("Tampilkan bar saran", "Bar yang berisi saran kata. Disarankan tetap diaktifkan", { prefs.showSuggestBar }, { prefs.showSuggestBar = it })
        seekRow("Durasi penekanan lama", 150, 800, " md", { prefs.longPressMs }, { prefs.longPressMs = it })
        section("Keyboard terpisah")
        switchRow("Keyboard terpisah", "Bagi keyboard menjadi kiri dan kanan agar nyaman dengan dua ibu jari", { prefs.splitMode }, { prefs.splitMode = it })
        switchRow("Split otomatis di layar lebar", "Aktifkan sendiri di tablet atau layar lebar", { prefs.autoSplit }, { prefs.autoSplit = it })
        seekRow("Lebar celah", 4, 30, "%", { prefs.splitGap }, { prefs.splitGap = it })
    }

    /**
     * Penempatan tombol Bahasa dan Emoji di baris bawah. Tombol bisa ditambah di kiri/kanan spasi atau menggantikan
     * koma/titik. Dua tombol tidak boleh mengganti tempat yang sama: bila bentrok, tombol yang dipilih lebih dulu
     * dipindah ke kiri spasi dan pengguna diberi tahu (pilihan tidak diam-diam dibuang).
     */
    private fun quickKeyRows() {
        fun isReplace(p: Int) = p == QuickPlacement.REPLACE_COMMA || p == QuickPlacement.REPLACE_PERIOD
        chooseRow("Tombol bahasa", QuickPlacement.names, { prefs.langPlace }) { p ->
            if (isReplace(p) && prefs.emojiPlace == p) {
                prefs.emojiPlace = QuickPlacement.LEFT
                Toast.makeText(this, "Tombol emoji dipindah ke kiri spasi karena tempatnya dipakai tombol bahasa", Toast.LENGTH_LONG).show()
            }
            prefs.langPlace = p
        }
        chooseRow("Tombol emoji", QuickPlacement.names, { prefs.emojiPlace }) { p ->
            if (isReplace(p) && prefs.langPlace == p) {
                prefs.langPlace = QuickPlacement.LEFT
                Toast.makeText(this, "Tombol bahasa dipindah ke kiri spasi karena tempatnya dipakai tombol emoji", Toast.LENGTH_LONG).show()
            }
            prefs.emojiPlace = p
        }
        row(TextView(this).apply {
            text = "Spasi selalu di tengah baris. \"Ganti\" memakai tempat koma/titik tanpa menyempitkan spasi (di kolom email/URL koma tidak diganti). Tanpa tombol bahasa, pilih keyboard lain lewat ikon pemilih keyboard Android."
            textSize = 12f
            setTextColor(pal.text2)
            setPadding(0, dpi(4f), 0, dpi(8f))
        })
    }

    private fun addPreview() {
        val pv = KeyboardPreviewView(this)
        preview = pv
        val holder = LinearLayout(this).apply { setPadding(0, dpi(10f), 0, dpi(6f)) }
        holder.addView(pv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row(holder)
    }

    private fun resizePage() {
        appBar("Ubah ukuran")
        text("Perubahan langsung terlihat di pratinjau ini dan di keyboard yang sedang aktif. Tombol Ubah ukuran di toolbar juga bisa dipakai.")
        addPreview()
        segmentRow("Mode", listOf("Normal", "Satu tangan kiri", "Satu tangan kanan"), {
            when {
                prefs.kbWidthPct >= 100 -> 0
                prefs.kbAlign == 0 -> 1
                prefs.kbAlign == 2 -> 2
                else -> -1
            }
        }, {
            when (it) {
                0 -> { prefs.kbWidthPct = 100; prefs.kbAlign = 1 }
                1 -> { prefs.kbWidthPct = 75; prefs.kbAlign = 0 }
                else -> { prefs.kbWidthPct = 75; prefs.kbAlign = 2 }
            }
        })
        seekRow("Tinggi tombol", KeyboardMetrics.KEY_HEIGHT_MIN, KeyboardMetrics.KEY_HEIGHT_MAX, "dp", { prefs.keyHeight }, { prefs.keyHeight = it })
        seekRow("Lebar keyboard", KeyboardMetrics.WIDTH_MIN, KeyboardMetrics.WIDTH_MAX, "%", { prefs.kbWidthPct }, { prefs.kbWidthPct = it })
        segmentRow("Posisi keyboard", listOf("Kiri", "Tengah", "Kanan"), { prefs.kbAlign }, { prefs.kbAlign = it })
        seekRow("Jarak dari bawah layar", 0, 48, "dp", { prefs.bottomOffset }, { prefs.bottomOffset = it })
        seekRow("Ukuran huruf tombol", 70, 140, "%", { prefs.fontScale }, { prefs.fontScale = it })
        text("Di layar pendek atau mode landscape, tinggi tombol dikecilkan otomatis agar kolom teks tetap terlihat.")
        linkRow("Setel ulang ukuran", null, danger = true) { prefs.resetSize() }
    }

    private fun shapePage() {
        appBar("Bentuk tombol")
        addPreview()
        segmentRow("Bentuk", listOf("Kotak", "Membulat", "Kapsul"), { KeyboardMetrics.cornerPreset(prefs.keyCorner) }, { prefs.keyCorner = KeyboardMetrics.cornerOfPreset(it) })
        seekRow("Kelengkungan sudut", 0, 100, "%", { prefs.keyCorner }, { prefs.keyCorner = it })
        seekRow("Jarak antartombol (mendatar)", 0, 14, "dp", { prefs.keyGapH }, { prefs.keyGapH = it })
        seekRow("Jarak antartombol (menurun)", 0, 16, "dp", { prefs.keyGapV }, { prefs.keyGapV = it })
        switchRow("Bayangan di bawah tombol", "Beri kesan tombol timbul", { prefs.keyLip }, { prefs.keyLip = it })
        linkRow("Setel ulang bentuk", null, danger = true) { prefs.resetShape() }
    }

    // ---------- Tema ----------

    private fun themePage() {
        appBar("Tema")
        themePicker()
        seekRow("Kepekatan tombol", 10, 100, "%", { prefs.keyAlpha }, { prefs.keyAlpha = it })
        seekRow("Kepekatan latar", 30, 100, "%", { prefs.bgOpacity }, { prefs.bgOpacity = it })
        text("Kepekatan latar di bawah 100% membuat latar keyboard tembus pandang. Seberapa jelas isi aplikasi di belakangnya terlihat bergantung pada aplikasi dan perangkat; batas bawah 30% menjaga tulisan tetap terbaca. Geser ke 100% untuk mengembalikan.")
        linkRow("Warna kustom", "Atur warna latar, tombol, teks, dan aksen sendiri") { open("colors") }
        linkRow("Foto latar", "Pakai fotomu sebagai latar keyboard") { open("background") }
    }

    private fun colorsPage() {
        appBar("Warna kustom")
        text("Ketik kode hex (contoh #14002E). Keyboard langsung berubah begitu kodenya valid. Teks yang kontrasnya terlalu rendah dikoreksi otomatis agar tetap terbaca.")
        colorField("Latar", prefs.customBg) { prefs.customBg = it }
        colorField("Tombol", prefs.customKey) { prefs.customKey = it }
        colorField("Teks", prefs.customText) { prefs.customText = it }
        colorField("Aksen", prefs.customAccent) { prefs.customAccent = it }
    }

    private fun backgroundPage() {
        appBar("Foto latar")
        linkRow("Pilih foto latar", "Foto dipakai sebagai latar keyboard") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) },
                reqImage
            )
        }
        seekRow("Gelapkan foto latar", 0, 90, "%", { prefs.bgDim }, { prefs.bgDim = it })
        linkRow("Hapus foto latar", null, danger = true) {
            Themes.bgFile(this).delete()
            BackgroundCache.invalidate()
            prefs.useBgImage = false
            prefs.touchBackground()
        }
    }

    // ---------- Toolbar & aksi ----------

    private fun actionsPage() {
        appBar("Toolbar & aksi")
        text("Pilih aksi yang tampil di toolbar dan atur urutannya. Semua aksi, termasuk yang disembunyikan, tetap ada di tombol titik tiga paling kiri.")
        actionsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row(actionsBox)
        linkRow("Setel ulang toolbar", "Kembalikan urutan dan pilihan aksi ke bawaan", danger = true) {
            prefs.toolbarOrder = ""
            prefs.toolbarHidden = ToolbarItems.DEFAULT_HIDDEN
        }
        renderActions()
    }

    private fun renderActions() {
        actionsBox.removeAllViews()
        val ordered = ToolbarItems.ordered(prefs.toolbarOrder)
        ordered.forEachIndexed { idx, def ->
            val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(52f) }
            line.addView(TextView(this).apply { text = def.label; textSize = 16f; setTextColor(pal.text) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            fun arrow(symbol: String, desc: String, enabled: Boolean, delta: Int) {
                line.addView(TextView(this).apply {
                    text = symbol
                    textSize = 16f
                    gravity = Gravity.CENTER
                    setTextColor(if (enabled) pal.accent else withAlpha(pal.text2, 90))
                    minimumWidth = dpi(44f)
                    minimumHeight = dpi(44f)
                    isClickable = enabled
                    isFocusable = enabled
                    contentDescription = "$desc ${def.label}"
                    setOnClickListener { prefs.toolbarOrder = ToolbarItems.move(prefs.toolbarOrder, def.id, delta) }
                })
            }
            arrow("\u25B2", "Naikkan", idx > 0, -1)
            arrow("\u25BC", "Turunkan", idx < ordered.size - 1, 1)
            if (def.removable) {
                line.addView(makeToggle("Tampilkan ${def.label} di toolbar", ToolbarItems.isVisible(prefs.toolbarHidden, def.id)) { v ->
                    prefs.toolbarHidden = ToolbarItems.setVisible(prefs.toolbarHidden, def.id, v)
                })
            } else {
                line.addView(View(this), LinearLayout.LayoutParams(dpi(52f), 1))      // sejajar dengan baris lain
            }
            actionsBox.addView(line)
        }
    }

    // ---------- Papan klip ----------

    private fun clipboardPage() {
        appBar("Papan klip")
        switchRow("Riwayat papan klip", "Simpan teks yang Anda salin di perangkat agar bisa ditempel lagi", { prefs.clipboardOn }, { prefs.clipboardOn = it })
        switchRow("Tampilkan teks yang baru disalin di bar saran", "Muncul sebagai saran Tempel selama 2 menit", { prefs.clipSuggest }, { prefs.clipSuggest = it }) { prefs.clipboardOn }
        seekRow("Jumlah klip tanpa sematan yang disimpan", 5, 100, "", { prefs.clipMax }, { prefs.clipMax = it })
        seekRow("Jam menyimpan klip tanpa sematan", 0, 168, " jam", { prefs.clipRetention / 60 }, { prefs.clipRetention = it * 60 }, minLabel = "Selamanya")
        switchRow("Simpan klip sensitif", "Bila aktif, item dari pengelola sandi dan sejenisnya ikut disimpan", { prefs.clipSensitive }, { prefs.clipSensitive = it })
        switchRow("Pertahankan klip yang disematkan di atas", null, { prefs.clipPinnedTop }, { prefs.clipPinnedTop = it })
        text("Item yang disematkan tidak pernah dihapus otomatis.")
        linkRow("Hapus riwayat papan klip", "Item yang disematkan tetap disimpan", danger = true) {
            confirm("Hapus riwayat papan klip (kecuali yang disematkan)?") {
                clips.clearUnpinned()
                toast("Riwayat papan klip dihapus")
            }
        }
    }

    // ---------- Emoji, suara, getar ----------

    private fun emojiPage() {
        appBar("Emoji")
        switchRow("Prediksi emoji", "Emoji akan disarankan pada bilah prediksi", { prefs.emojiSuggest }, { prefs.emojiSuggest = it })
        quickKeyRows()
    }

    private fun voicePage() {
        appBar("Input suara")
        switchRow("Pengetikan suara", "Tampilkan tombol mikrofon di bar saran", { prefs.voiceInput }, { prefs.voiceInput = it })
        switchRow("Utamakan pengenalan offline", "Meminta model suara di perangkat bila tersedia", { prefs.voiceOffline }, { prefs.voiceOffline = it }) { prefs.voiceInput }
        linkRow("Izin mikrofon", "Minta izin agar pengetikan suara bisa dipakai") {
            startActivity(Intent(this, com.shinvonreinhaver.keyboard.ime.VoicePermissionActivity::class.java))
        }
        text("Pengenalan suara dikerjakan oleh layanan pengenal suara bawaan perangkat (mis. dari Google). ShinKey tidak menyimpan atau mengirim audio sendiri. Bila perangkat tidak punya layanan itu, tombol mikrofon akan memberi tahu.")
    }

    private fun soundPage() {
        appBar("Suara & getar")
        switchRow("Getar jika tombol ditekan", null, { prefs.vibrate }, { prefs.vibrate = it })
        seekRow("Kekuatan getar", 0, 40, " ms", { prefs.vibrateMs }, { prefs.vibrateMs = it }, minLabel = "Ikuti sistem")
        switchRow("Berbunyi jika tombol ditekan", "Memakai bunyi ketukan bawaan Android dan mengikuti pengaturan Suara sentuh di sistem", { prefs.keySound }, { prefs.keySound = it })
        seekRow("Volume suara ketukan", 10, 100, "%", { prefs.keyVolume }, { prefs.keyVolume = it })
    }

    // ---------- Privasi & data, tentang ----------

    private fun privacyPage() {
        appBar("Privasi & data")
        switchRow("Mode penyamaran", "Selama aktif, keyboard tidak mempelajari kata, tidak menyimpan email, dan tidak mencatat papan klip. Bisa juga dinyalakan dari ikon topi di toolbar", { prefs.incognito }, { prefs.incognito = it })
        section("Cadangan dan setel ulang", "Cadangan hanya berisi pengaturan. Kata yang dipelajari, papan klip, email, dan foto latar tidak ikut.")
        linkRow("Ekspor pengaturan ke berkas", null) { exportSettings() }
        linkRow("Impor pengaturan dari berkas", null) { importSettings() }
        linkRow("Setel ulang semua pengaturan", "Kata yang dipelajari tidak terhapus", danger = true) {
            confirm("Kembalikan semua pengaturan ke bawaan?") { prefs.resetAll() }
        }
        linkRow("Hapus semua data pribadi", "Kata yang dipelajari, pintasan, kata terlarang, papan klip, dan email tersimpan", danger = true) {
            confirm("Hapus kata yang dipelajari, pintasan teks, daftar kata terlarang, riwayat papan klip, dan email tersimpan? Pengaturan tidak berubah.") {
                words.clearAll(); shortcuts.clear(); blacklist.clear(); clips.clearAll(); emails.clear()
                toast("Data pribadi dihapus")
            }
        }
    }

    private fun aboutPage() {
        appBar("Tentang")
        text("Semua data (kata yang dipelajari, papan klip, email, pintasan) hanya disimpan di perangkat ini dan tidak ikut pencadangan otomatis. ShinKey tidak memakai telemetri dan tidak mengirim ketikan ke server. Terjemahan berjalan di perangkat; internet hanya dipakai sekali untuk mengunduh model bahasa.", 14f)
        text("Versi 0.6.0. Sumber dan lisensi kamus: DATA_LICENSES.md di repository.", 14f)
    }

    private fun renderBlacklist() {
        blacklistBox.removeAllViews()
        val list = blacklist.list(limit = 500)
        if (list.isEmpty()) {
            blacklistBox.addView(TextView(this).apply { text = "Belum ada kata terlarang."; textSize = 13f; setTextColor(pal.text2); setPadding(0, dpi(12f), 0, dpi(12f)) })
            return
        }
        for (w in list) {
            val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = dpi(48f) }
            line.addView(TextView(this).apply { text = w; textSize = 16f; setTextColor(pal.text) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(TextView(this).apply {
                text = "Hapus"; textSize = 14f; setTextColor(pal.danger); gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                minimumHeight = dpi(44f); minimumWidth = dpi(56f)
                isClickable = true
                contentDescription = "Hapus $w dari daftar terlarang"
                setOnClickListener { blacklist.remove(w); renderBlacklist() }
            })
            blacklistBox.addView(line)
        }
    }

    private fun addBlacklistDialog() {
        val input = EditText(this).apply { hint = "Kata"; setSingleLine() }
        AlertDialog.Builder(this)
            .setTitle("Tambah kata terlarang")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                if (blacklist.add(input.text.toString())) renderBlacklist()
                else toast("Kata tidak valid: hanya huruf, apostrof, atau tanda hubung (2-40 karakter)")
            }
            .setNegativeButton("Batal", null)
            .show()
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
