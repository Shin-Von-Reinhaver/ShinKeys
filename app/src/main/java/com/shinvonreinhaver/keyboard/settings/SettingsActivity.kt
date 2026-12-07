package com.shinvonreinhaver.keyboard.settings

import android.accounts.AccountManager
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.shinvonreinhaver.keyboard.data.EmailStore
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.data.WordStore
import com.shinvonreinhaver.keyboard.theme.Themes
import com.shinvonreinhaver.keyboard.view.dpi
import java.io.FileOutputStream
import kotlin.math.max

/** Layar pengaturan + panduan aktivasi. UI dibuat lewat kode agar tanpa dependensi tambahan. */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var emails: EmailStore
    private lateinit var words: WordStore
    private lateinit var root: LinearLayout
    private lateinit var statusView: TextView
    private lateinit var emailBox: LinearLayout
    private lateinit var themeInfo: TextView

    private val reqImage = 11
    private val reqAccount = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        emails = EmailStore(this)
        words = WordStore(this)

        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16f), dpi(16f), dpi(16f), dpi(32f))
        }
        scroll.addView(root)
        setContentView(scroll)
        build()
    }

    override fun onResume() {
        super.onResume()
        if (::statusView.isInitialized) statusView.text = statusText()
    }

    private fun statusText(): String {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        return when {
            !enabled -> "Status: belum diaktifkan. Langkah 1: aktifkan keyboard."
            current.startsWith(packageName) -> "Status: aktif dan sedang dipakai."
            else -> "Status: sudah diaktifkan, tapi belum dipilih. Langkah 2: pilih keyboard."
        }
    }

    // ---------- komponen UI ----------

    private fun section(title: String) {
        root.addView(TextView(this).apply {
            text = title
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#4B2BD6"))
            setPadding(0, dpi(22f), 0, dpi(6f))
        })
    }

    private fun text(t: String, size: Float = 14f): TextView {
        val v = TextView(this).apply { text = t; textSize = size; setPadding(0, dpi(4f), 0, dpi(4f)) }
        root.addView(v)
        return v
    }

    private fun button(label: String, onClick: () -> Unit): Button {
        val b = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { onClick() } }
        root.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return b
    }

    private fun switchRow(label: String, get: () -> Boolean, set: (Boolean) -> Unit) {
        root.addView(Switch(this).apply {
            text = label
            textSize = 15f
            isChecked = get()
            setPadding(0, dpi(8f), 0, dpi(8f))
            setOnCheckedChangeListener { _, v -> set(v) }
        })
    }

    private fun seekRow(label: String, min: Int, maxV: Int, unit: String, get: () -> Int, set: (Int) -> Unit) {
        val title = TextView(this).apply { textSize = 15f; setPadding(0, dpi(8f), 0, 0) }
        fun show(v: Int) { title.text = "$label: $v$unit" }
        show(get())
        root.addView(title)
        root.addView(SeekBar(this).apply {
            max = maxV - min
            progress = get() - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    val v = p + min
                    show(v)
                    if (fromUser) set(v)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        })
    }

    private fun build() {
        root.addView(TextView(this).apply {
            text = "ShinKey"
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
        })

        section("Aktivasi")
        statusView = text(statusText())
        button("1. Aktifkan keyboard") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        button("2. Pilih keyboard") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        text("Kolom uji (ketik di sini setelah keyboard dipilih):")
        root.addView(EditText(this).apply { hint = "Coba ketik di sini" })

        section("Tata letak")
        switchRow("Keyboard terpisah (split) kiri dan kanan", { prefs.splitMode }, { prefs.splitMode = it })
        switchRow("Split otomatis di tablet / layar lebar", { prefs.autoSplit }, { prefs.autoSplit = it })
        seekRow("Lebar celah split", 4, 30, "%", { prefs.splitGap }, { prefs.splitGap = it })
        switchRow("Tampilkan simbol kecil di tombol (tahan untuk mengetik simbol)", { prefs.hints }, { prefs.hints = it })
        switchRow("Baris angka tambahan di atas", { prefs.numberRow }, { prefs.numberRow = it })
        seekRow("Tinggi tombol", 40, 70, "dp", { prefs.keyHeight }, { prefs.keyHeight = it })
        seekRow("Lama tekan untuk simbol", 200, 700, "ms", { prefs.longPressMs }, { prefs.longPressMs = it })

        section("Tema")
        themeInfo = text("Tema aktif: " + Themes.names[prefs.themeIndex.coerceIn(0, Themes.names.size - 1)])
        for ((i, name) in Themes.names.withIndex()) {
            button(name) {
                prefs.themeIndex = i
                themeInfo.text = "Tema aktif: $name"
            }
        }
        text("Warna Custom (kode hex, contoh #14002E):")
        val bg = colorField("Latar", prefs.customBg)
        val key = colorField("Tombol", prefs.customKey)
        val txt = colorField("Teks", prefs.customText)
        val acc = colorField("Aksen", prefs.customAccent)
        button("Terapkan warna custom") {
            val fields = listOf(bg, key, txt, acc)
            if (fields.any { runCatching { Color.parseColor(it.text.toString().trim()) }.isFailure }) {
                Toast.makeText(this, "Ada kode warna yang tidak valid", Toast.LENGTH_SHORT).show()
            } else {
                prefs.customBg = bg.text.toString().trim()
                prefs.customKey = key.text.toString().trim()
                prefs.customText = txt.text.toString().trim()
                prefs.customAccent = acc.text.toString().trim()
                prefs.themeIndex = 4
                themeInfo.text = "Tema aktif: Custom"
            }
        }
        button("Pilih foto latar") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) },
                reqImage
            )
        }
        button("Hapus foto latar") {
            prefs.useBgImage = false
            Themes.bgFile(this).delete()
        }
        seekRow("Gelapkan foto latar", 0, 90, "%", { prefs.bgDim }, { prefs.bgDim = it })
        seekRow("Kepekatan tombol", 10, 100, "%", { prefs.keyAlpha }, { prefs.keyAlpha = it })

        section("Perilaku")
        switchRow("Getar saat mengetik", { prefs.vibrate }, { prefs.vibrate = it })
        switchRow("Huruf kapital otomatis", { prefs.autoCap }, { prefs.autoCap = it })
        switchRow("Spasi dua kali menjadi titik", { prefs.doubleSpace }, { prefs.doubleSpace = it })
        switchRow("Simpan riwayat clipboard", { prefs.clipboardOn }, { prefs.clipboardOn = it })

        section("Saran kata")
        switchRow("Tampilkan saran kata", { prefs.wordSuggest }, { prefs.wordSuggest = it })
        switchRow("Pelajari kata yang kamu ketik", { prefs.learnWords }, { prefs.learnWords = it })
        switchRow("Ketik dengan geser (swipe typing)", { prefs.swipeTyping }, { prefs.swipeTyping = it })
        text("Geser jari melewati huruf-huruf untuk menulis satu kata. Lintasan tidak disimpan. Nonaktif otomatis di kolom sandi, email, dan URL.", 13f)
        switchRow("Koreksi otomatis (hati-hati, bisa dibatalkan dengan hapus)", { prefs.autoCorrect }, { prefs.autoCorrect = it })
        text("Koreksi otomatis hanya memperbaiki salah ketik kecil pada kata yang ada di kamus bawaan. Kata yang tidak dikenal dibiarkan apa adanya.", 13f)
        button("Hapus kata yang dipelajari") { words.clearAll(); Toast.makeText(this, "Dihapus", Toast.LENGTH_SHORT).show() }

        section("Saran akun email (seperti Gmail)")
        text("Ketik beberapa huruf awal, akun lengkap muncul di bar saran. Ketik nama@ untuk melengkapi domain. Tidak pernah dipelajari dari kolom sandi.", 13f)
        switchRow("Aktifkan saran email", { prefs.emailSuggest }, { prefs.emailSuggest = it })
        switchRow("Simpan otomatis email yang kamu ketik", { prefs.emailLearn }, { prefs.emailLearn = it })
        switchRow("Tampilkan saran email di semua kolom teks", { prefs.emailEverywhere }, { prefs.emailEverywhere = it })
        emailBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(emailBox)
        button("Tambah email manual") { addEmailDialog() }
        button("Tambah dari akun di perangkat") {
            @Suppress("DEPRECATION")
            val i = AccountManager.newChooseAccountIntent(null, null, arrayOf("com.google"), false, null, null, null, null)
            try { startActivityForResult(i, reqAccount) } catch (_: Exception) {
                Toast.makeText(this, "Tidak bisa membuka pemilih akun", Toast.LENGTH_SHORT).show()
            }
        }
        renderEmails()

        section("Tentang")
        text("Versi 0.3.0. Sumber dan lisensi kamus: lihat DATA_LICENSES.md di repository.", 13f)
    }

    private fun colorField(label: String, value: String): EditText {
        val f = EditText(this).apply { hint = label; setText(value); setSingleLine() }
        root.addView(TextView(this).apply { text = label; textSize = 13f })
        root.addView(f)
        return f
    }

    private fun renderEmails() {
        emailBox.removeAllViews()
        val list = emails.all()
        if (list.isEmpty()) {
            emailBox.addView(TextView(this).apply { text = "Belum ada email tersimpan."; textSize = 13f })
            return
        }
        for (e in list) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply { text = e.address; textSize = 15f },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "Hapus"; isAllCaps = false
                setOnClickListener { emails.remove(e.address); renderEmails() }
            })
            emailBox.addView(row)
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
            FileOutputStream(Themes.bgFile(this)).use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
            prefs.useBgImage = true
            Toast.makeText(this, "Foto latar disimpan", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal menyimpan foto: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
