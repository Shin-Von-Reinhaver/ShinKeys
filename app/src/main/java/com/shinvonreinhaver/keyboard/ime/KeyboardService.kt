package com.shinvonreinhaver.keyboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.shinvonreinhaver.keyboard.data.ChangeBatcher
import com.shinvonreinhaver.keyboard.data.ClipboardStore
import com.shinvonreinhaver.keyboard.data.Effect
import com.shinvonreinhaver.keyboard.data.EmailStore
import com.shinvonreinhaver.keyboard.data.Prefs
import com.shinvonreinhaver.keyboard.data.ShortcutStore
import com.shinvonreinhaver.keyboard.data.SettingEffects
import com.shinvonreinhaver.keyboard.data.ToolbarItems
import com.shinvonreinhaver.keyboard.data.WordStore
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.Key
import com.shinvonreinhaver.keyboard.layout.KeyboardMetrics
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layer
import com.shinvonreinhaver.keyboard.settings.SettingsActivity
import com.shinvonreinhaver.keyboard.lexicon.LanguageData
import com.shinvonreinhaver.keyboard.suggest.EmailSuggester
import com.shinvonreinhaver.keyboard.suggest.Suggestion
import com.shinvonreinhaver.keyboard.swipe.SwipeKey
import com.shinvonreinhaver.keyboard.theme.BackgroundDrawable
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes
import com.shinvonreinhaver.keyboard.view.ClipboardPanelView
import com.shinvonreinhaver.keyboard.view.EditPanelView
import com.shinvonreinhaver.keyboard.view.Icon
import com.shinvonreinhaver.keyboard.view.IconView
import com.shinvonreinhaver.keyboard.view.roundedBg
import com.shinvonreinhaver.keyboard.view.setCappedSp
import com.shinvonreinhaver.keyboard.view.withAlpha
import com.shinvonreinhaver.keyboard.view.EmojiPanelView
import com.shinvonreinhaver.keyboard.view.KeyboardSetup
import com.shinvonreinhaver.keyboard.view.KeyboardView
import com.shinvonreinhaver.keyboard.view.ResizeOverlayView
import com.shinvonreinhaver.keyboard.view.TranslatePanelView
import com.shinvonreinhaver.keyboard.view.dpi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class KeyboardService : InputMethodService(), KeyboardView.Listener,
    EditPanelView.Host, EmojiPanelView.Host, ClipboardPanelView.Host, TranslatePanelView.Host,
    ResizeOverlayView.Host {

    private lateinit var prefs: Prefs
    private lateinit var emails: EmailStore
    private lateinit var words: WordStore
    private lateinit var shortcuts: ShortcutStore
    private lateinit var clips: ClipboardStore
    private val emailSuggester = EmailSuggester()

    // Model bahasa (kamus + bigram) dimuat dari aset di thread latar; sampai siap, saran/koreksi/swipe nonaktif.
    private val models = ConcurrentHashMap<String, LanguageData>()
    private val loading = HashSet<String>()
    private val failed = HashSet<String>()
    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var swipeSeq = 0

    /** Teks hasil swipe terakhir (untuk hapus satu kali = hapus seluruh kata). */
    private var lastSwipe: String? = null

    /** Koreksi terakhir, untuk dibatalkan dengan satu kali hapus. */
    private class Undo(val original: String, val corrected: String, val trailing: String)
    private var lastCorrection: Undo? = null

    // Pantau perubahan pengaturan: perubahan beruntun digabung, lalu keyboard aktif diperbarui seketika (tanpa restart).
    private var prefsSub: Prefs.Subscription? = null
    private val changes = ChangeBatcher({ mainHandler.post(it) }, { keys -> onPrefsChanged(keys) })
    private var panelFactory: (() -> View)? = null
    private var panelOverKeyboard = false

    private var root: LinearLayout? = null
    private var toolbar: LinearLayout? = null
    private var toolbarScroll: HorizontalScrollView? = null
    private var suggestionBar: LinearLayout? = null
    private val slots = ArrayList<TextView>()
    private var container: FrameLayout? = null
    private var keyboardView: KeyboardView? = null
    private var activePanel: View? = null

    override var theme: KbTheme = KbTheme("", 0, 0, 0, 0xFFFFFFFF.toInt(), 0, 0)
        private set

    private var layer = Layer.LETTERS
    private var shift = 0 // 0 = mati, 1 = sekali, 2 = caps lock
    private var lastShiftTap = 0L
    private var fieldKind = FieldKind.NORMAL
    private var sensitive = false
    private var suggestions: List<Suggestion> = emptyList()
    private val recent = ArrayList<String>()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!prefs.clipboardOn || prefs.incognito) return@OnPrimaryClipChangedListener
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip ?: return@OnPrimaryClipChangedListener
            if (clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) {
                return@OnPrimaryClipChangedListener
            }
            val text = clip.getItemAt(0)?.coerceToText(this)?.toString()
            if (!text.isNullOrBlank()) clips.add(text)
        } catch (_: Exception) {
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        emails = EmailStore(this)
        words = WordStore.of(this)          // satu instance bersama layar pengaturan (tidak ada cache ganda)
        shortcuts = ShortcutStore.of(this)
        clips = ClipboardStore(this)
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .addPrimaryClipChangedListener(clipListener)
        ensureLoaded(prefs.lang)
        prefsSub = prefs.observe { key -> mainHandler.post { changes.offer(key) } }
    }

    override fun onDestroy() {
        prefsSub?.close()
        prefsSub = null
        changes.cancel()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .removePrimaryClipChangedListener(clipListener)
        words.flush()
        worker.shutdown()
        super.onDestroy()
    }

    // Tanpa mode layar penuh di landscape, supaya keyboard split tetap kelihatan normal.
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val r = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // toolbar: ikon custom berbobot sama, tanpa scroll (semua aksi terlihat)
        val tb = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        // bila semua ikon tidak muat (layar sempit / keyboard dipersempit), toolbar bisa digeser
        val tbScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
        }
        tbScroll.addView(tb, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        r.addView(tbScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(KeyboardMetrics.TOOLBAR_DP)))

        val sb = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(4f), 0, dpi(4f), 0)
        }
        slots.clear()
        repeat(3) { i ->
            val t = TextView(this).apply {
                setCappedSp(16f)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dpi(8f), 0, dpi(8f), 0)
                setOnClickListener { applySuggestion(i) }
            }
            slots += t
            sb.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(dpi(2f), dpi(3f), dpi(2f), dpi(3f))
            })
        }
        r.addView(sb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(40f)))

        val cont = FrameLayout(this)
        val kv = KeyboardView(this).also { it.listener = this }
        cont.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        r.addView(cont, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(212f)))

        // pratinjau tombol (popup) di baris atas digambar sedikit di luar batas view tombol
        r.clipChildren = false
        cont.clipChildren = false
        root = r; toolbar = tb; toolbarScroll = tbScroll; suggestionBar = sb; container = cont; keyboardView = kv
        // lebar sebenarnya baru diketahui setelah layout: sesuaikan posisi keyboard dan toolbar
        r.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) r.post { applyInsets(); rebuildToolbar() }
        }
        applyAll()
        return r
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        fieldKind = when {
            cls == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS) -> FieldKind.EMAIL
            cls == InputType.TYPE_CLASS_TEXT && variation == InputType.TYPE_TEXT_VARIATION_URI -> FieldKind.URL
            else -> FieldKind.NORMAL
        }
        sensitive = (cls == InputType.TYPE_CLASS_TEXT && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
            (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        layer = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE ||
            cls == InputType.TYPE_CLASS_DATETIME) Layer.SYMBOLS1 else Layer.LETTERS
        shift = 0
        showKeyboardPanel()
        applyAll()
        autoCap()
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        currentInputConnection?.let { learnLastToken(it) }
        words.flush()
        super.onFinishInputView(finishingInput)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // panel yang terbuka dibangun untuk ukuran lama; kembali ke keyboard agar tidak terpotong setelah rotasi
        if (activePanel != null) showKeyboardPanel()
        applyAll()
    }

    // ---------- tampilan ----------

    private fun enterIcon(): Icon {
        val info = currentInputEditorInfo ?: return Icon.ENTER
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return Icon.ENTER
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> Icon.SEARCH
            EditorInfo.IME_ACTION_SEND -> Icon.SEND
            EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> Icon.NEXT
            EditorInfo.IME_ACTION_DONE -> Icon.CHECK
            else -> Icon.ENTER
        }
    }

    private fun applyAll() {
        val kv = keyboardView ?: return
        val r = root ?: return
        theme = Themes.resolve(prefs)
        r.background = BackgroundDrawable(theme.bg, Themes.loadBackground(this, prefs), prefs.bgDim)

        kv.swipeEnabled = prefs.swipeTyping && !sensitive && fieldKind == FieldKind.NORMAL && layer == Layer.LETTERS
        ensureLoaded(prefs.lang)

        // tinggi area tombol (dibatasi ~56% tinggi layar agar kolom teks tetap terlihat)
        container?.layoutParams?.height = dpi(KeyboardSetup.gridHeightDp(this, prefs))
        container?.requestLayout()
        applyInsets()

        rebuildToolbar()
        refreshSuggestionColors()

        kv.configure(
            KeyboardSetup.layout(prefs, layer, fieldKind, enterIcon()),
            KeyboardSetup.style(this, prefs, theme),
            layer == Layer.LETTERS, shift, KeyboardSetup.spaceLabel(prefs)
        )
    }

    private fun refreshKeyboard() = applyAll()

    /** Menerapkan perubahan pengaturan ke keyboard yang sedang aktif. Dipanggil sekali per kumpulan perubahan. */
    private fun onPrefsChanged(keys: Set<String?>) {
        val effects = SettingEffects.effectsOf(keys)
        if (Effect.VISUAL in effects) applyAll()
        if (Effect.PANEL in effects) rebuildActivePanel()
        if (Effect.CAPS in effects) autoCap()
        if (Effect.SUGGEST in effects || Effect.VISUAL in effects) updateSuggestions()
    }

    private fun rebuildActivePanel() {
        val factory = panelFactory ?: return
        if (activePanel == null) return
        showPanel(panelOverKeyboard, factory)
    }

    private fun totalWidthPx(): Int {
        val r = root
        return if (r != null && r.width > 0) r.width else resources.displayMetrics.widthPixels
    }

    /** Lebar dan posisi keyboard (mode satu tangan) serta jarak dari bawah layar. */
    private fun applyInsets() {
        val r = root ?: return
        val (left, right) = KeyboardMetrics.horizontalInsets(totalWidthPx(), prefs.kbWidthPct, prefs.kbAlign)
        val bottom = dpi(prefs.bottomOffset.toFloat())
        if (r.paddingLeft != left || r.paddingRight != right || r.paddingBottom != bottom) r.setPadding(left, 0, right, bottom)
    }

    private class ToolItem(val id: String, val icon: Icon, val desc: String, val active: Boolean, val action: () -> Unit)

    private fun rebuildToolbar() {
        val tb = toolbar ?: return
        tb.removeAllViews()
        val split = prefs.effectiveSplit(this)
        val visible = ToolbarItems.visible(prefs.toolbarHidden)
        val items = listOf(
            ToolItem("emoji", Icon.EMOJI, "Emoji", false) { showPanel { EmojiPanelView(this, this) } },
            ToolItem("clipboard", Icon.CLIPBOARD, "Riwayat clipboard", false) { showPanel { ClipboardPanelView(this, this, clips) } },
            ToolItem("edit", Icon.EDIT, "Pengeditan teks", false) { showPanel { EditPanelView(this, this) } },
            ToolItem("translate", Icon.TRANSLATE, "Terjemahkan", false) { showPanel { TranslatePanelView(this, this, prefs) } },
            ToolItem("split", Icon.SPLIT, if (split) "Matikan keyboard terpisah" else "Nyalakan keyboard terpisah", split) {
                prefs.splitMode = !prefs.splitMode
            },
            ToolItem("resize", Icon.RESIZE, "Ubah ukuran keyboard", false) {
                showPanel(overKeyboard = true) { ResizeOverlayView(this, this, prefs) }
            },
            ToolItem("incognito", Icon.INCOGNITO, if (prefs.incognito) "Matikan mode penyamaran" else "Nyalakan mode penyamaran", prefs.incognito) {
                prefs.incognito = !prefs.incognito
            },
            ToolItem("undo", Icon.UNDO, "Urungkan", false) { sendCtrl(KeyEvent.KEYCODE_Z, false) },
            ToolItem("redo", Icon.REDO, "Ulangi", false) { sendCtrl(KeyEvent.KEYCODE_Z, true) },
            ToolItem("settings", Icon.SETTINGS, "Pengaturan ShinKey", false) {
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        ).filter { it.id in visible }
        val minItem = dpi(44f)
        val (l, rt) = KeyboardMetrics.horizontalInsets(totalWidthPx(), prefs.kbWidthPct, prefs.kbAlign)
        val fits = items.size * minItem <= totalWidthPx() - l - rt
        for (item in items) {
            tb.addView(IconView(this).apply {
                icon = item.icon
                tint = if (item.active) theme.accent else theme.text
                pressedColor = withAlpha(theme.text, 28)
                iconDp = 22f
                contentDescription = item.desc
                setOnClickListener { haptic(); item.action() }
            }, if (fits) LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            else LinearLayout.LayoutParams(minItem, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        if (fits) toolbarScroll?.scrollTo(0, 0)
    }

    private fun refreshSuggestionColors() {
        slots.forEachIndexed { i, t ->
            t.setTextColor(theme.text)
            t.typeface = if (i == 0) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            t.background = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), roundedBg(withAlpha(theme.text, 26), dpi(9f).toFloat()))
                addState(intArrayOf(), android.graphics.drawable.ColorDrawable(0))
            }
        }
    }

    private fun showSuggestionTexts(list: List<Suggestion>) {
        slots.forEachIndexed { i, t ->
            val text = list.getOrNull(i)?.text.orEmpty()
            t.text = text
            t.isClickable = text.isNotEmpty()
            t.contentDescription = if (text.isEmpty()) null else "Saran: $text"
        }
    }

    /**
     * Tampilkan panel di area tombol. [factory] disimpan agar panel bisa dibangun ulang saat tema berubah.
     * Dengan [overKeyboard] keyboard tetap terlihat di bawah panel (dipakai mode ubah ukuran).
     */
    private fun showPanel(overKeyboard: Boolean = false, factory: () -> View) {
        val c = container ?: return
        val kv = keyboardView ?: return
        panelFactory = factory
        panelOverKeyboard = overKeyboard
        val panel = factory()
        c.removeAllViews()
        if (overKeyboard) c.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        c.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        activePanel = panel
    }

    private fun showKeyboardPanel() {
        val c = container ?: return
        val kv = keyboardView ?: return
        if (activePanel == null && kv.parent === c) return
        c.removeAllViews()
        c.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        activePanel = null
        panelFactory = null
        panelOverKeyboard = false
    }

    override fun gridRows(): Int = KeyboardSetup.rows(prefs)

    override fun close() {
        showKeyboardPanel()
        updateSuggestions()
    }

    private var vibrator: Vibrator? = null
    private var audio: AudioManager? = null

    /** Getar tombol. 0 ms = ikuti getaran sistem (tanpa izin); selain itu memakai Vibrator dengan durasi pilihan pengguna. */
    @Suppress("DEPRECATION")
    private fun haptic() {
        if (!prefs.vibrate) return
        val ms = prefs.vibrateMs
        if (ms <= 0) {
            keyboardView?.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
            )
            return
        }
        val v = vibrator ?: (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.also { vibrator = it } ?: return
        try {
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms.toLong(), VibrationEffect.DEFAULT_AMPLITUDE))
            else v.vibrate(ms.toLong())
        } catch (_: SecurityException) {
            // izin getar dicabut: abaikan
        }
    }

    /** Suara ketukan memakai efek bawaan sistem; mengikuti pengaturan "Suara sentuh" Android. */
    private fun clickSound(key: Key) {
        if (!prefs.keySound) return
        val am = audio ?: (getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also { audio = it } ?: return
        val fx = when (key.type) {
            KeyType.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
            KeyType.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
            KeyType.ENTER -> AudioManager.FX_KEYPRESS_RETURN
            else -> AudioManager.FX_KEYPRESS_STANDARD
        }
        am.playSoundEffect(fx, prefs.keyVolume / 100f)
    }

    // ---------- tombol ----------

    override fun onKeyDown(key: Key) {
        haptic()
        clickSound(key)
    }

    override fun onKey(key: Key, viaHint: Boolean) {
        val ic = currentInputConnection ?: return
        swipeSeq++
        if (key.type != KeyType.BACKSPACE) { lastCorrection = null; lastSwipe = null }
        when (key.type) {
            KeyType.CHAR -> {
                val text = if (viaHint) (key.hint ?: return)
                else if (layer == Layer.LETTERS && shift > 0) key.label.uppercase() else key.label
                if (text.length == 1 && text[0] in ".,!?;:") {
                    tryAutoCorrect(ic, text)
                    if (text[0] != '.') learnLastToken(ic)
                } else if (!isLetterOrDigitStart(text)) learnLastToken(ic)
                typeText(ic, text)
            }
            KeyType.SPACE -> space(ic)
            KeyType.BACKSPACE -> backspace(ic)
            KeyType.ENTER -> enter(ic)
            KeyType.SHIFT -> {
                val now = SystemClock.uptimeMillis()
                shift = when {
                    shift == 2 -> 0
                    shift == 1 && now - lastShiftTap < 350 -> 2
                    shift == 1 -> 0
                    else -> 1
                }
                lastShiftTap = now
                keyboardView?.setShiftState(shift)
                return
            }
            KeyType.SYMBOLS -> { layer = Layer.SYMBOLS1; applyAll(); return }
            KeyType.SYMBOLS2 -> { layer = Layer.SYMBOLS2; applyAll(); return }
            KeyType.LETTERS -> { layer = Layer.LETTERS; applyAll(); return }
            KeyType.GLOBE -> {
                if (viaHint) {
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
                } else {
                    prefs.lang = if (prefs.lang == "id") "en" else "id"   // observer menyegarkan label dan saran
                }
                return
            }
        }
        autoCap()
        updateSuggestions()
    }

    private fun isLetterOrDigitStart(s: String) = s.isNotEmpty() && (s[0].isLetterOrDigit() || s[0] == '\'' || s[0] == '@' || s[0] == '.' || s[0] == '_' || s[0] == '-' || s[0] == '+')

    private fun typeText(ic: InputConnection, text: String) {
        ic.commitText(text, 1)
        if (shift == 1) {
            shift = 0
            keyboardView?.setShiftState(0)
        }
    }

    private fun space(ic: InputConnection) {
        tryAutoCorrect(ic, " ")
        learnLastToken(ic)
        if (prefs.doubleSpace && !sensitive && fieldKind == FieldKind.NORMAL) {
            val b = ic.getTextBeforeCursor(2, 0)?.toString()
            if (b != null && b.length == 2 && b[1] == ' ' && b[0].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                return
            }
        }
        typeText(ic, " ")
    }

    private fun backspace(ic: InputConnection) {
        if (undoSwipe(ic)) return
        if (undoCorrection(ic)) return
        val sel = ic.getSelectedText(0)
        if (!sel.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        // hapus satu "karakter" utuh: urutan emoji (ZWJ, bendera, warna kulit, keycap) tidak boleh menyisakan fragmen
        val before = ic.getTextBeforeCursor(64, 0)
        if (before.isNullOrEmpty()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        else ic.deleteSurroundingText(com.shinvonreinhaver.keyboard.text.Graphemes.backspaceLength(before), 0)
    }

    private fun enter(ic: InputConnection) {
        tryAutoCorrect(ic, "\n")
        learnLastToken(ic)
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noAction = info != null && (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    override fun onSpaceSwipe(steps: Int) {
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
        updateSuggestions()
    }

    private fun autoCap() {
        if (!prefs.autoCap || layer != Layer.LETTERS || shift == 2) return
        val info = currentInputEditorInfo ?: return
        val ic = currentInputConnection ?: return
        if (info.inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return
        val newShift = if (ic.getCursorCapsMode(info.inputType) != 0) 1 else 0
        if (newShift != shift) {
            shift = newShift
            keyboardView?.setShiftState(shift)
        }
    }

    // ---------- koreksi otomatis ----------

    /** Model bahasa aktif, atau null bila belum selesai dimuat (pemuatan dimulai bila belum berjalan). */
    private fun data(): LanguageData? = models[prefs.lang] ?: run { ensureLoaded(prefs.lang); null }

    private fun ensureLoaded(lang: String) {
        if (models.containsKey(lang) || lang in failed || !loading.add(lang)) return
        worker.execute {
            try {
                fun lines(name: String): Sequence<String> =
                    assets.open(name).bufferedReader().readLines().asSequence()
                models[lang] = LanguageData.fromLines(lang, lines("lexicon_$lang.txt"), lines("bigram_$lang.txt"))
            } catch (e: Exception) {
                android.util.Log.w("ShinKey", "Gagal memuat model bahasa $lang", e)
                mainHandler.post { failed.add(lang) }
            }
            mainHandler.post {
                loading.remove(lang)
                updateSuggestions()
            }
        }
    }

    /**
     * Dipanggil sebelum spasi/tanda baca/enter diketik. Pertama pintasan teks milik pengguna (selalu aktif bila ada),
     * lalu koreksi otomatis yang konservatif. Keduanya bisa dibatalkan dengan satu kali Hapus.
     */
    private fun tryAutoCorrect(ic: InputConnection, trailing: String) {
        lastCorrection = null
        if (sensitive || fieldKind != FieldKind.NORMAL) return
        if (!ic.getSelectedText(0).isNullOrEmpty()) return
        val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: return
        val token = tokenRegex.find(before)?.value ?: return
        val word = wordRegex.find(before)?.value ?: return
        // hanya jika kata berdiri sendiri (bukan bagian email, URL, atau angka)
        if (token != word) return
        var fixed: String? = shortcuts.lookup(word)
        if (fixed == null && prefs.autoCorrect) {
            val d = data() ?: return
            // huruf kapital di tengah kalimat dianggap nama: tidak dikoreksi
            val sentenceStart = previousWord(before, word.length) == "<s>"
            fixed = d.corrector.correct(word, words.get(prefs.lang), allowCapitalized = sentenceStart)
        }
        val replacement = fixed ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(replacement, 1)
        ic.endBatchEdit()
        lastCorrection = Undo(word, replacement, trailing)
    }

    /** Satu kali hapus tepat setelah koreksi mengembalikan kata asli dan mencegah koreksi ulang. */
    private fun undoCorrection(ic: InputConnection): Boolean {
        val u = lastCorrection ?: return false
        lastCorrection = null
        val expected = u.corrected + u.trailing
        val before = ic.getTextBeforeCursor(expected.length, 0)?.toString()
        if (before != expected) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(expected.length, 0)
        ic.commitText(u.original + u.trailing, 1)
        ic.endBatchEdit()
        if (prefs.learnWords && !prefs.incognito && shortcuts.lookup(u.original) == null) words.learn(prefs.lang, u.original.lowercase())
        updateSuggestions()
        return true
    }

    // ---------- swipe typing ----------

    override fun onSwipe(path: FloatArray, keys: List<SwipeKey>) {
        val d = data() ?: return
        val ic = currentInputConnection ?: return
        if (sensitive || fieldKind != FieldKind.NORMAL || !prefs.swipeTyping) return
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: ""
        val prev = previousWord(before, 0)
        val learned = HashMap(words.get(prefs.lang))   // salinan: decoding berjalan di thread latar
        val seq = ++swipeSeq
        val shiftNow = shift
        worker.execute {
            val found = try {
                d.decoder.decode(path, keys, prev, learned, 3).map { it.word }
            } catch (e: Exception) {
                emptyList()
            }
            mainHandler.post { if (seq == swipeSeq) commitSwipe(found, shiftNow) }
        }
    }

    private fun commitSwipe(found: List<String>, shiftState: Int) {
        if (found.isEmpty()) return
        val ic = currentInputConnection ?: return
        fun cased(w: String) = when (shiftState) {
            2 -> w.uppercase()
            1 -> w.replaceFirstChar { it.uppercase() }
            else -> w
        }
        learnLastToken(ic)
        lastCorrection = null
        val tail = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val lead = if (tail.isNotEmpty() && (tail.last().isLetterOrDigit() || tail.last() in ",.;:!?")) " " else ""
        val best = cased(found[0])
        val text = "$lead$best "
        ic.commitText(text, 1)                       // tepat satu kali
        lastSwipe = text
        if (shift == 1) { shift = 0; keyboardView?.setShiftState(0) }
        autoCap()
        // kandidat alternatif di bar saran; memilihnya mengganti kata hasil swipe
        suggestions = found.map { Suggestion(cased(it), best.length + 1, true, false) }
        showSuggestionTexts(suggestions)
    }

    /** Hapus tepat setelah swipe menghapus seluruh kata hasil swipe. */
    private fun undoSwipe(ic: InputConnection): Boolean {
        val s = lastSwipe ?: return false
        lastSwipe = null
        val before = ic.getTextBeforeCursor(s.length, 0)?.toString()
        if (before != s) return false
        ic.deleteSurroundingText(s.length, 0)
        autoCap()
        updateSuggestions()
        return true
    }

    // ---------- saran ----------

    /**
     * Kata sebelum kata yang sedang diketik, sebagai konteks bigram. "<s>" = awal kalimat/baris;
     * null bila tidak ada konteks yang bisa dipakai (mis. setelah koma atau di tengah token).
     */
    private fun previousWord(before: String, currentWordLen: Int): String? {
        val head = before.substring(0, before.length - currentWordLen)
        if (currentWordLen > 0 && head.isNotEmpty() && !head.last().isWhitespace()) return null
        val t = head.trimEnd(' ', '\t')
        if (t.isEmpty() || t.endsWith('\n')) return "<s>"
        val last = t.last()
        if (last == '.' || last == '!' || last == '?') return "<s>"
        if (!last.isLetter()) return null
        return wordRegex.find(t)?.value?.lowercase()
    }

    private val wordRegex = Regex("[\\p{L}']+$")
    private val tokenRegex = Regex("[^\\s]+$")

    private fun updateSuggestions() {
        val ic = currentInputConnection
        val out = ArrayList<Suggestion>()
        if (ic != null && !sensitive && activePanel == null) {
            val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: ""
            val token = tokenRegex.find(before)?.value ?: ""
            val word = wordRegex.find(before)?.value ?: ""

            if (prefs.emailSuggest) {
                val wantEmail = fieldKind == FieldKind.EMAIL || token.contains('@') ||
                    (prefs.emailEverywhere && token.length >= 3)
                if (wantEmail) {
                    emailSuggester.suggest(token, emails.all(), fieldKind == FieldKind.EMAIL, 3).forEach {
                        out += Suggestion(it, token.length, false, true)
                    }
                }
            }
            // pintasan teks yang sedang diketik utuh: tawarkan hasilnya di posisi pertama
            if (fieldKind == FieldKind.NORMAL && word.isNotEmpty() && token == word) {
                shortcuts.lookup(word)?.let { out += Suggestion(it, word.length, true, false) }
            }
            if (out.size < 3 && prefs.wordSuggest && fieldKind == FieldKind.NORMAL && !token.contains('@')) {
                val needSpaceFirst = word.isEmpty() && before.isNotEmpty() && !before.last().isWhitespace()
                if (!needSpaceFirst) {
                    val prev = previousWord(before, word.length)
                    data()?.suggester?.suggest(word, words.get(prefs.lang), 3 - out.size, prev)?.forEach {
                        val text = if (word.isEmpty() && prev == "<s>") it.replaceFirstChar { c -> c.uppercase() } else it
                        out += Suggestion(text, word.length, true, false)
                    }
                }
            }
        }
        suggestions = out
        showSuggestionTexts(out)
    }

    private fun applySuggestion(index: Int) {
        val s = suggestions.getOrNull(index) ?: return
        val ic = currentInputConnection ?: return
        haptic()
        ic.beginBatchEdit()
        if (s.replaceLen > 0) ic.deleteSurroundingText(s.replaceLen, 0)
        ic.commitText(s.text + if (s.appendSpace) " " else "", 1)
        ic.endBatchEdit()
        if (!prefs.incognito) {
            if (s.isEmail) emails.bump(s.text) else if (prefs.learnWords && !sensitive) words.learn(prefs.lang, s.text.lowercase())
        }
        if (shift == 1) { shift = 0; keyboardView?.setShiftState(0) }
        autoCap()
        updateSuggestions()
    }

    /** Pelajari kata atau akun email yang baru selesai diketik (tidak pernah di kolom sandi). */
    private fun learnLastToken(ic: InputConnection) {
        if (sensitive || prefs.incognito) return
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: return
        if (prefs.emailLearn) {
            val t = tokenRegex.find(before)?.value
            if (t != null && EmailSuggester.isValid(t)) emails.bump(t)
        }
        if (prefs.learnWords && fieldKind == FieldKind.NORMAL) {
            val m = wordRegex.find(before) ?: return
            val prev = before.getOrNull(m.range.first - 1)
            if (m.value.length >= 2 && prev != '@' && prev != '.') words.learn(prefs.lang, m.value.lowercase())
        }
    }

    // ---------- Host: panel edit teks, emoji, clipboard ----------

    private fun sendKeyMeta(code: Int, meta: Int) {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    private fun sendCtrl(code: Int, shiftToo: Boolean) {
        val meta = KeyEvent.META_CTRL_ON or (if (shiftToo) KeyEvent.META_SHIFT_ON else 0)
        sendKeyMeta(code, meta)
    }

    override fun move(code: Int, select: Boolean) {
        val ic = currentInputConnection ?: return
        if (select) {
            val now = SystemClock.uptimeMillis()
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, KeyEvent.META_SHIFT_ON))
            sendKeyMeta(code, KeyEvent.META_SHIFT_ON)
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, 0))
        } else {
            sendKeyMeta(code, 0)
        }
    }

    override fun backspace() {
        currentInputConnection?.let { backspace(it) }
    }

    override fun selectAll() {
        currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
    }

    override fun copy() {
        val ic = currentInputConnection ?: return
        if (!hasSelection()) return
        ic.performContextMenuAction(android.R.id.copy)
        toast("Disalin")
    }

    override fun cut() {
        val ic = currentInputConnection ?: return
        if (!hasSelection()) return
        ic.performContextMenuAction(android.R.id.cut)
        toast("Dipotong")
    }

    override fun paste() {
        val ic = currentInputConnection ?: return
        if (!hasClip()) {
            toast("Clipboard kosong")
            return
        }
        ic.performContextMenuAction(android.R.id.paste)
        toast("Ditempel")
        updateSuggestions()
    }

    private fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun hasSelection(): Boolean =
        currentInputConnection?.getSelectedText(0)?.isNotEmpty() == true

    override fun hasClip(): Boolean = try {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).hasPrimaryClip()
    } catch (_: Exception) {
        false
    }

    override fun commitEmoji(emoji: String) {
        currentInputConnection?.commitText(emoji, 1)
        recent.remove(emoji)
        recent.add(0, emoji)
        while (recent.size > 24) recent.removeAt(recent.size - 1)
    }

    override fun recentEmoji(): List<String> = recent.toList()

    override fun translationSource(): Pair<String, Boolean> {
        val ic = currentInputConnection ?: return "" to false
        val sel = ic.getSelectedText(0)?.toString()
        if (!sel.isNullOrEmpty()) return sel to false
        val before = ic.getTextBeforeCursor(2000, 0)?.toString() ?: ""
        val after = ic.getTextAfterCursor(2000, 0)?.toString() ?: ""
        return (before + after) to true
    }

    override fun commitTranslation(text: String, replaceAll: Boolean) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        if (replaceAll) ic.performContextMenuAction(android.R.id.selectAll)
        ic.commitText(text, 1)
        ic.endBatchEdit()
    }

    override fun commitClip(text: String) {
        currentInputConnection?.commitText(text, 1)
        close()
    }
}
