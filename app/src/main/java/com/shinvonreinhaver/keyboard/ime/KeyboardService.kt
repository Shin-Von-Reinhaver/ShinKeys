package com.shinvonreinhaver.keyboard.ime

import android.content.ClipboardManager
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import com.shinvonreinhaver.keyboard.data.BlacklistStore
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
import com.shinvonreinhaver.keyboard.suggest.EditTarget
import com.shinvonreinhaver.keyboard.suggest.EmailSuggester
import com.shinvonreinhaver.keyboard.suggest.EmojiSuggest
import com.shinvonreinhaver.keyboard.suggest.Suggestion
import com.shinvonreinhaver.keyboard.suggest.SuggestionEdit
import com.shinvonreinhaver.keyboard.suggest.WordContext
import com.shinvonreinhaver.keyboard.text.TextStyles
import com.shinvonreinhaver.keyboard.view.ActionsPanelView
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

/** Tinggi strip terjemahan di atas keyboard (dp). */
private const val STRIP_DP = 176f

class KeyboardService : InputMethodService(), KeyboardView.Listener,
    EditPanelView.Host, EmojiPanelView.Host, ClipboardPanelView.Host, TranslatePanelView.Host,
    ResizeOverlayView.Host, ActionsPanelView.Host {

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

    // fitur mengetik
    private var pendingAutoSpace = false            // spasi otomatis setelah tanda baca (bila diaktifkan)
    private var lastBlock: String? = null           // teks yang baru ditempel/disisipkan, untuk "hapus teks tempel"
    private var deleteSwipeWords = 0                // kata terpilih oleh geser dari tombol hapus
    private var recentClip: String? = null          // saran "Tempel" dari clipboard terbaru
    private var recentClipAt = 0L
    @Volatile private var emojiData: EmojiSuggest = EmojiSuggest.EMPTY
    private lateinit var blacklist: BlacklistStore

    // bar saran: panah (tampil/sembunyi toolbar), saran, dan mikrofon
    private var chevron: IconView? = null
    private var mic: IconView? = null
    private var listening = false
    private var voice: VoiceInput? = null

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

    // seleksi terakhir yang dilaporkan editor, dan sidik jari teks saat saran terakhir dihitung
    private var selStart = 0
    private var selEnd = 0
    private var suggestionSig: String? = null
    private var translateStrip: TranslatePanelView? = null
    private val recent = ArrayList<String>()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!prefs.clipboardOn || prefs.incognito) return@OnPrimaryClipChangedListener
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip ?: return@OnPrimaryClipChangedListener
            val sensitiveClip = clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true
            if (sensitiveClip && !prefs.clipSensitive) return@OnPrimaryClipChangedListener
            val text = clip.getItemAt(0)?.coerceToText(this)?.toString()
            if (!text.isNullOrBlank()) {
                clips.add(text)
                if (!sensitiveClip) {                        // isi sensitif tidak pernah ditawarkan di bar saran
                    recentClip = text
                    recentClipAt = SystemClock.uptimeMillis()
                    updateSuggestions()
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        emails = EmailStore(this)
        words = WordStore.of(this)          // satu instance bersama layar pengaturan (tidak ada cache ganda)
        shortcuts = ShortcutStore.of(this)
        blacklist = BlacklistStore.of(this)
        worker.execute {
            try {
                assets.open("emoji_keywords.txt").bufferedReader().useLines { emojiData = EmojiSuggest.parse(it) }
            } catch (_: Exception) {
            }
        }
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
        voice?.stop()
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .removePrimaryClipChangedListener(clipListener)
        words.flush()
        worker.shutdown()
        super.onDestroy()
    }

    // Tanpa mode layar penuh di landscape, supaya keyboard split tetap kelihatan normal.
    override fun onEvaluateFullscreenMode(): Boolean = false

    /** Sembunyikan keyboard layar saat keyboard fisik/USB terpasang (bila diaktifkan di pengaturan). */
    override fun onEvaluateInputViewShown(): Boolean {
        val show = super.onEvaluateInputViewShown()
        if (!::prefs.isInitialized || !prefs.hideOnHwKeyboard) return show
        val c = resources.configuration
        val hardware = c.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS &&
            c.hardKeyboardHidden != android.content.res.Configuration.HARDKEYBOARDHIDDEN_YES
        return if (hardware) false else show
    }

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
        val chev = IconView(this).apply {
            icon = Icon.ARROW_UP
            iconDp = 18f
            setOnClickListener { haptic(); prefs.showToolbar = !prefs.showToolbar }
        }
        sb.addView(chev, LinearLayout.LayoutParams(dpi(36f), ViewGroup.LayoutParams.MATCH_PARENT))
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
        val micView = IconView(this).apply {
            icon = Icon.MIC
            iconDp = 20f
            setOnClickListener { haptic(); toggleVoice() }
        }
        sb.addView(micView, LinearLayout.LayoutParams(dpi(40f), ViewGroup.LayoutParams.MATCH_PARENT))
        chevron = chev
        mic = micView
        r.addView(sb, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(KeyboardMetrics.SUGGEST_DP)))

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
        selStart = info.initialSelStart
        selEnd = info.initialSelEnd
        suggestionSig = null
        closeTranslateStrip()
        showKeyboardPanel()
        applyAll()
        autoCap()
        updateSuggestions()
    }

    /**
     * Kursor atau seleksi bisa dipindah dari luar keyboard (mengetuk di editor); saran harus mengikuti teks di sekitar
     * kursor yang baru. Bila teksnya sama dengan yang baru dihitung (mis. akibat ketikan kita sendiri), tidak dihitung ulang.
     */
    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        selStart = newSelStart
        selEnd = newSelEnd
        translateStrip?.onEditorChanged()
        if (currentInputConnection != null && isInputViewShown) updateSuggestions(onlyIfChanged = true)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        voice?.stop()
        currentInputConnection?.let { learnLastToken(it) }
        words.flush()
        super.onFinishInputView(finishingInput)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // panel yang terbuka dibangun untuk ukuran lama; kembali ke keyboard agar tidak terpotong setelah rotasi
        if (activePanel != null) showKeyboardPanel()
        applyAll()
        updateInputViewShown()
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
        theme = Themes.resolve(prefs, this)
        r.background = BackgroundDrawable(theme.bg, Themes.loadBackground(this, prefs), prefs.bgDim, theme.bgEnd, prefs.bgOpacity)

        kv.swipeEnabled = prefs.swipeTyping && !sensitive && fieldKind == FieldKind.NORMAL && layer == Layer.LETTERS
        ensureLoaded(prefs.lang)

        // tinggi area tombol (dibatasi ~56% tinggi layar agar kolom teks tetap terlihat)
        container?.layoutParams?.height = dpi(KeyboardSetup.gridHeightDp(this, prefs))
        container?.requestLayout()
        applyInsets()

        rebuildToolbar()
        refreshSuggestionColors()
        toolbarScroll?.visibility = if (prefs.showToolbar) View.VISIBLE else View.GONE
        suggestionBar?.visibility = if (prefs.showSuggestBar) View.VISIBLE else View.GONE
        slots.getOrNull(2)?.visibility = if (prefs.suggestCount >= 3) View.VISIBLE else View.GONE

        kv.configure(
            KeyboardSetup.layout(prefs, layer, fieldKind, enterIcon()),
            KeyboardSetup.style(this, prefs, theme),
            layer == Layer.LETTERS, shift, KeyboardSetup.spaceLabel(prefs)
        )
        // strip terjemahan ikut tema/pengaturan baru; dibangun ulang (kembali memuat teks sumber dari editor)
        if (translateStrip != null) { closeTranslateStrip(); openTranslateStrip() }
    }

    private fun refreshKeyboard() = applyAll()

    /** Menerapkan perubahan pengaturan ke keyboard yang sedang aktif. Dipanggil sekali per kumpulan perubahan. */
    private fun onPrefsChanged(keys: Set<String?>) {
        val effects = SettingEffects.effectsOf(keys)
        if (Effect.VISUAL in effects) applyAll()
        if (Effect.PANEL in effects) rebuildActivePanel()
        if (Effect.CAPS in effects) autoCap()
        if (Effect.WINDOW in effects) updateInputViewShown()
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

    /** Semua aksi yang tersedia, menurut urutan pilihan pengguna (yang disembunyikan tetap ada di panel "Semua aksi"). */
    private fun allActions(): List<ToolItem> {
        val split = prefs.effectiveSplit(this)
        val byId = listOf(
            ToolItem("emoji", Icon.EMOJI, "Emoji", false) { showPanel { EmojiPanelView(this, this) } },
            ToolItem("selectall", Icon.SELECT_ALL, "Pilih semua", false) { selectAll() },
            ToolItem("clipboard", Icon.CLIPBOARD, "Papan klip", false) { showPanel { ClipboardPanelView(this, this, clips) } },
            ToolItem("edit", Icon.EDIT, "Editor teks", false) { showPanel { EditPanelView(this, this) } },
            ToolItem("translate", Icon.TRANSLATE, "Terjemahkan", translateStrip != null) { toggleTranslateStrip() },
            ToolItem("undo", Icon.UNDO, "Urungkan", false) { sendCtrl(KeyEvent.KEYCODE_Z, false) },
            ToolItem("redo", Icon.REDO, "Ulangi", false) { sendCtrl(KeyEvent.KEYCODE_Z, true) },
            ToolItem("copy", Icon.COPY, "Salin", false) { copy() },
            ToolItem("cut", Icon.CUT, "Potong", false) { cut() },
            ToolItem("paste", Icon.PASTE, "Tempel", false) { paste() },
            ToolItem("voice", Icon.MIC, "Pengetikan suara", listening) { toggleVoice() },
            ToolItem("split", Icon.SPLIT, if (split) "Matikan keyboard terpisah" else "Nyalakan keyboard terpisah", split) {
                prefs.splitMode = !prefs.splitMode
            },
            ToolItem("resize", Icon.RESIZE, "Ubah ukuran", false) {
                showPanel(overKeyboard = true) { ResizeOverlayView(this, this, prefs) }
            },
            ToolItem("incognito", Icon.INCOGNITO, if (prefs.incognito) "Matikan mode penyamaran" else "Nyalakan mode penyamaran", prefs.incognito) {
                prefs.incognito = !prefs.incognito
            },
            ToolItem("theme", Icon.PALETTE, "Ganti tema", false) { cycleTheme() },
            ToolItem("wordstyle", Icon.TEXT_STYLE, "Gaya teks", false) { applyWordStyle() },
            ToolItem("left", Icon.ARROW_LEFT, "Panah kiri", false) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) },
            ToolItem("right", Icon.ARROW_RIGHT, "Panah kanan", false) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT) },
            ToolItem("up", Icon.ARROW_UP, "Panah atas", false) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP) },
            ToolItem("down", Icon.ARROW_DOWN, "Panah bawah", false) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN) },
            ToolItem("settings", Icon.SETTINGS, "Pengaturan ShinKey", false) {
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        ).associateBy { it.id }
        return ToolbarItems.ordered(prefs.toolbarOrder).mapNotNull { byId[it.id] }
    }

    private fun rebuildToolbar() {
        val tb = toolbar ?: return
        tb.removeAllViews()
        val everything = allActions()
        val visible = ToolbarItems.visible(prefs.toolbarOrder, prefs.toolbarHidden).toSet()
        val more = ToolItem("more", Icon.MORE, "Semua aksi", false) {
            showPanel {
                ActionsPanelView(this, this, everything.map { item ->
                    ActionsPanelView.Entry(item.icon, item.desc) { close(); item.action() }
                })
            }
        }
        val items = listOf(more) + everything.filter { it.id in visible }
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

    private fun cycleTheme() {
        val order = Themes.order
        prefs.themeIndex = order[(order.indexOf(prefs.themeIndex) + 1) % order.size]
    }

    /** Ganti gaya teks terpilih (atau kata terakhir sebelum kursor): Biasa, Tebal, Miring, dst. */
    private fun applyWordStyle() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)?.toString()
        if (!sel.isNullOrEmpty()) {
            val out = TextStyles.cycle(sel).second
            ic.commitText(out, 1)
            // pilih lagi hasilnya supaya ketukan berikutnya langsung berganti ke gaya selanjutnya
            val end = ic.getExtractedText(android.view.inputmethod.ExtractedTextRequest(), 0)?.selectionStart
            if (end != null && end >= out.length) ic.setSelection(end - out.length, end)
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        val m = Regex("[\\p{L}\\p{N}]+$").find(before)
        if (m == null) {
            toast("Pilih teks atau ketik kata dulu")
            return
        }
        val out = TextStyles.cycle(m.value).second
        ic.beginBatchEdit()
        ic.deleteSurroundingText(m.value.length, 0)
        ic.commitText(out, 1)
        ic.endBatchEdit()
    }

    // ---------- pengetikan suara ----------

    private val voiceCallbacks = object : VoiceInput.Callbacks {
        override fun onListening(on: Boolean) {
            listening = on
            refreshSuggestionColors()
            rebuildToolbar()
            if (on) {
                showSuggestionTexts(emptyList())
                slots.getOrNull(1)?.text = "Mendengarkan..."
            } else {
                updateSuggestions()
            }
        }

        override fun onPartial(text: String) {
            slots.getOrNull(1)?.text = text
        }

        override fun onFinal(text: String) {
            val ic = currentInputConnection ?: return
            val tail = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
            val lead = if (tail.isNotEmpty() && !tail.last().isWhitespace()) " " else ""
            ic.commitText("$lead$text ", 1)
            autoCap()
            updateSuggestions()
        }

        override fun onError(message: String) {
            toast(message)
            updateSuggestions()
        }
    }

    private fun toggleVoice() {
        if (!prefs.voiceInput) return
        val v = voice ?: VoiceInput(this, voiceCallbacks).also { voice = it }
        if (v.active) {
            v.stop()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, VoicePermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            toast("Izinkan mikrofon, lalu ketuk mikrofon lagi")
            return
        }
        if (!v.isAvailable()) {
            toast("Pengenal suara tidak tersedia di perangkat ini")
            return
        }
        v.start(if (prefs.lang == "id") "id-ID" else "en-US", prefs.voiceOffline)
    }

    private fun refreshSuggestionColors() {
        chevron?.apply {
            icon = if (prefs.showToolbar) Icon.ARROW_UP else Icon.ARROW_DOWN
            tint = theme.text
            pressedColor = withAlpha(theme.text, 28)
            contentDescription = if (prefs.showToolbar) "Sembunyikan toolbar" else "Tampilkan toolbar"
        }
        mic?.apply {
            visibility = if (prefs.voiceInput) View.VISIBLE else View.GONE
            tint = if (listening) theme.accent else theme.text
            pressedColor = withAlpha(theme.text, 28)
            contentDescription = if (listening) "Hentikan pengetikan suara" else "Pengetikan suara"
        }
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
            val sug = list.getOrNull(i)
            val text = sug?.display ?: sug?.text.orEmpty()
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

    /**
     * Terjemahan tampil sebagai strip di atas keyboard (keyboard tetap terlihat): teks sumber diedit langsung dengan
     * mengetik di editor, dan strip mengikutinya. Tidak tersedia di kolom sandi/sensitif.
     */
    private fun toggleTranslateStrip() {
        if (translateStrip != null) { closeTranslateStrip(); return }
        if (sensitive) { toast("Terjemahan tidak tersedia di kolom sandi"); return }
        openTranslateStrip()
    }

    private fun openTranslateStrip() {
        val r = root ?: return
        val c = container ?: return
        closeTranslateStrip()
        showKeyboardPanel()
        val strip = TranslatePanelView(this, this, prefs, compact = true)
        r.addView(strip, r.indexOfChild(c), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(STRIP_DP)))
        translateStrip = strip
        rebuildToolbar()
    }

    private fun closeTranslateStrip() {
        val strip = translateStrip ?: return
        translateStrip = null
        (strip.parent as? ViewGroup)?.removeView(strip)
        rebuildToolbar()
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

    override fun gridRows(): Float = KeyboardSetup.rows(prefs)

    override fun close() {
        closeTranslateStrip()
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
        val wantSpace = pendingAutoSpace
        pendingAutoSpace = false
        if (key.type != KeyType.BACKSPACE) { lastCorrection = null; lastSwipe = null; lastBlock = null }
        when (key.type) {
            KeyType.CHAR -> {
                val text = if (viaHint) (key.hint ?: return)
                else if (layer == Layer.LETTERS && shift > 0) key.label.uppercase() else key.label
                if (text.length == 1 && text[0] in ".,!?;:") {
                    tryAutoCorrect(ic, text)
                    if (text[0] != '.') learnLastToken(ic)
                } else if (!isLetterOrDigitStart(text)) learnLastToken(ic)
                // "Otomatis spasi": huruf/angka yang diketik tepat setelah tanda baca diberi spasi di depannya
                if (wantSpace && prefs.autoSpacePunct && fieldKind == FieldKind.NORMAL && !sensitive &&
                    text.isNotEmpty() && text[0].isLetterOrDigit()) {
                    val last = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
                    if (last.length == 1 && last[0] in ",.!?;:") ic.commitText(" ", 1)
                }
                typeText(ic, text)
                if (text.length == 1 && text[0] in ",.!?;:") pendingAutoSpace = prefs.autoSpacePunct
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
            KeyType.EMOJI -> { showPanel { EmojiPanelView(this, this) }; return }
            KeyType.ARROW_LEFT -> { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT); updateSuggestions(); return }
            KeyType.ARROW_RIGHT -> { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT); updateSuggestions(); return }
            KeyType.ARROW_UP -> { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP); updateSuggestions(); return }
            KeyType.ARROW_DOWN -> { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN); updateSuggestions(); return }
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
        // "Sisipan prediksi cepat": spasi menyisipkan prediksi kata berikutnya walau belum mulai mengetik kata
        if (prefs.quickInsert && !sensitive && fieldKind == FieldKind.NORMAL) {
            val s = suggestions.firstOrNull()
            val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
            if (s != null && s.replaceLen == 0 && s.display == null && !s.isEmail && before.isNotEmpty() && before.last() == ' ') {
                applySuggestion(0)
                return
            }
        }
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
        // "Hapus teks tempel": satu kali hapus tepat setelah menempel/menyisipkan menghapus seluruh teks itu
        val block = lastBlock
        lastBlock = null
        if (prefs.deletePasted && block != null && block.isNotEmpty()) {
            val b = ic.getTextBeforeCursor(block.length, 0)?.toString()
            if (b == block) {
                ic.deleteSurroundingText(block.length, 0)
                return
            }
        }
        if (undoSwipe(ic)) return
        if (prefs.undoAutocorrect && undoCorrection(ic)) return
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

    /** Geser dari tombol hapus: pilih kata demi kata ke kiri (Ctrl+Shift+Kiri/Kanan). Selesai: hapus pilihan. */
    override fun onDeleteSwipe(words: Int) {
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON
        var cur = deleteSwipeWords
        while (cur < words) { sendKeyMeta(KeyEvent.KEYCODE_DPAD_LEFT, meta); cur++ }
        while (cur > words) { sendKeyMeta(KeyEvent.KEYCODE_DPAD_RIGHT, meta); cur-- }
        deleteSwipeWords = words
    }

    override fun onDeleteSwipeEnd() {
        val ic = currentInputConnection
        if (ic != null && deleteSwipeWords > 0 && !ic.getSelectedText(0).isNullOrEmpty()) ic.commitText("", 1)
        deleteSwipeWords = 0
        autoCap()
        updateSuggestions()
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
        if (selectionActive(ic)) return
        // kursor di tengah kata: yang ada di depan kursor hanya sebagian kata, jangan dikoreksi
        if (cursorInsideWord(ic)) return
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
        // kata dari daftar terlarang tidak pernah dipakai sebagai hasil koreksi (pintasan teks pengguna dikecualikan)
        if (shortcuts.lookup(word) == null && blacklist.contains(replacement)) return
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

    private fun commitSwipe(candidates: List<String>, shiftState: Int) {
        val found = candidates.filterNot { blacklist.contains(it) }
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
        val trail = if (prefs.swipeSpace) " " else ""
        val text = "$lead$best$trail"
        ic.commitText(text, 1)                       // tepat satu kali
        lastSwipe = text
        if (shift == 1) { shift = 0; keyboardView?.setShiftState(0) }
        autoCap()
        // kandidat alternatif di bar saran; memilihnya mengganti kata hasil swipe
        suggestions = found.map { Suggestion(cased(it), best.length + trail.length, prefs.swipeSpace, false) }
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

    private fun updateSuggestions(onlyIfChanged: Boolean = false) {
        val ic = currentInputConnection
        val out = ArrayList<Suggestion>()
        val limit = prefs.suggestCount
        var prefix = ""
        if (ic != null && !sensitive && activePanel == null) {
            val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: ""
            val after = ic.getTextAfterCursor(SuggestionEdit.AFTER_WINDOW, 0)?.toString() ?: ""
            val selecting = selStart != selEnd
            val sig = before + '\u0001' + after + '\u0001' + selecting
            if (onlyIfChanged && sig == suggestionSig) return
            suggestionSig = sig

            val token = tokenRegex.find(before)?.value ?: ""
            val ctx = WordContext(before, after)
            val word = ctx.prefix
            val suffix = ctx.suffix
            if (token == word) prefix = word
            // Saran mengganti kata di sekitar kursor. Tidak ditawarkan saat ada teks terpilih, atau bila sisa kata di
            // sesudah kursor terlalu panjang untuk dibaca utuh (lebih baik tanpa saran daripada meninggalkan sisa kata).
            val editing = !selecting && suffix.length < SuggestionEdit.AFTER_WINDOW
            // kursor menempel pada teks non-spasi berikutnya (mis. di tengah alamat email): token tidak diganti
            val midToken = after.isNotEmpty() && !after[0].isWhitespace()

            if (editing && !midToken && prefs.emailSuggest) {
                val wantEmail = fieldKind == FieldKind.EMAIL || token.contains('@') ||
                    (prefs.emailEverywhere && token.length >= 3)
                if (wantEmail) {
                    emailSuggester.suggest(token, emails.all(), fieldKind == FieldKind.EMAIL, 3).forEach {
                        out += Suggestion(it, token.length, false, true, expectBefore = token)
                    }
                }
            }
            // teks yang baru disalin tampil sebagai saran "Tempel" selama 2 menit, sampai mulai mengetik
            val clip = recentClip
            if (prefs.clipSuggest && !prefs.incognito && clip != null && token.isEmpty() &&
                SystemClock.uptimeMillis() - recentClipAt < 120_000L) {
                val oneLine = clip.replace('\n', ' ').trim()
                out += Suggestion(clip, 0, false, false, "Tempel: " + oneLine.take(18) + if (oneLine.length > 18) "..." else "")
            }
            // pintasan teks yang sedang diketik utuh: tawarkan hasilnya di posisi pertama
            if (editing && fieldKind == FieldKind.NORMAL && word.isNotEmpty() && token == word && suffix.isEmpty()) {
                shortcuts.lookup(word)?.let { out += Suggestion(it, word.length, true, false, expectBefore = word) }
            }
            if (editing && out.size < limit && prefs.wordSuggest && fieldKind == FieldKind.NORMAL && !token.contains('@')) {
                val needSpaceFirst = word.isEmpty() && before.isNotEmpty() && !before.last().isWhitespace()
                // kursor di tengah kata yang sudah berupa kata sah: tidak ada yang perlu disarankan
                val midWordKnown = word.isNotEmpty() && suffix.isNotEmpty() && isKnownWord(word + suffix)
                if (!needSpaceFirst && !midWordKnown) {
                    val prev = previousWord(before, word.length)
                    val want = limit - out.size
                    // minta lebih banyak lalu buang kata terlarang, supaya slot tetap terisi
                    val found = data()?.suggester?.suggest(word, words.get(prefs.lang), want + 3, prev)
                        ?.filterNot { blacklist.contains(it) }?.take(want).orEmpty()
                    out += SuggestionEdit.wordSuggestions(ctx, found, capitalizeFirst = word.isEmpty() && prev == "<s>")
                }
            }
            // prediksi emoji untuk kata yang sedang diketik (menggantikan kata itu bila dipilih)
            if (editing && prefs.emojiSuggest && fieldKind == FieldKind.NORMAL && word.length >= 2 && token == word && suffix.isEmpty()) {
                emojiData.suggest(word).firstOrNull()?.let { e ->
                    while (out.size >= limit) out.removeAt(out.size - 1)
                    out += Suggestion(e, word.length, true, false, expectBefore = word)
                }
            }
        } else {
            suggestionSig = null
        }
        updateSmartHit(prefix)
        suggestions = out.take(limit)
        showSuggestionTexts(suggestions)
    }

    private fun isKnownWord(w: String): Boolean {
        val lw = w.lowercase()
        return data()?.lexicon?.contains(lw) == true || words.get(prefs.lang).containsKey(lw)
    }

    /** "Smart key-hit": beri tahu keyboard huruf mana yang masih bisa melanjutkan kata yang sedang diketik. */
    private fun updateSmartHit(prefix: String) {
        val kv = keyboardView ?: return
        val d = data()
        if (!prefs.smartHit || d == null || prefix.length < 1 || layer != Layer.LETTERS || sensitive || fieldKind != FieldKind.NORMAL) {
            kv.letterOk = null
            return
        }
        val base = prefix.lowercase()
        val learned = words.get(prefs.lang)
        kv.letterOk = { c ->
            val p = base + c.lowercaseChar()
            !d.lexicon.prefixRange(p).isEmpty() || learned.keys.any { it.startsWith(p) }
        }
    }

    private fun applySuggestion(index: Int) {
        val s = suggestions.getOrNull(index) ?: return
        val ic = currentInputConnection ?: return
        haptic()
        val isClip = s.display != null
        // Ganti seluruh rentang kata (sebelum dan sesudah kursor). Bila editor sudah berubah sejak saran dibuat,
        // teks tidak diubah dan saran disegarkan.
        if (!SuggestionEdit.apply(editTarget(ic), s, prefs.spaceAfterSuggest)) {
            updateSuggestions()
            return
        }
        if (isClip) {
            recentClip = null
            lastBlock = s.text
        } else if (!prefs.incognito) {
            if (s.isEmail) emails.bump(s.text) else if (prefs.learnWords && !sensitive) words.learn(prefs.lang, s.text.lowercase())
        }
        if (shift == 1) { shift = 0; keyboardView?.setShiftState(0) }
        autoCap()
        updateSuggestions()
    }

    /** Huruf/apostrof tepat sebelum dan sesudah kursor: kursor ada di tengah kata. */
    private fun cursorInsideWord(ic: InputConnection): Boolean {
        val next = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
        if (next.isEmpty() || !(next[0].isLetter() || next[0] == '\'')) return false
        val prev = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        return prev.isNotEmpty() && (prev[0].isLetter() || prev[0] == '\'')
    }

    private fun editTarget(ic: InputConnection) = object : EditTarget {
        override fun textBefore(n: Int) = ic.getTextBeforeCursor(n, 0)?.toString().orEmpty()
        override fun textAfter(n: Int) = ic.getTextAfterCursor(n, 0)?.toString().orEmpty()
        override fun hasSelection() = selectionActive(ic)
        override fun finishComposing() { ic.finishComposingText() }
        override fun beginBatch() { ic.beginBatchEdit() }
        override fun endBatch() { ic.endBatchEdit() }
        override fun deleteAround(before: Int, after: Int) { ic.deleteSurroundingText(before, after) }
        override fun commit(text: String) { ic.commitText(text, 1) }
    }

    /** Pelajari kata atau akun email yang baru selesai diketik (tidak pernah di kolom sandi). */
    private fun learnLastToken(ic: InputConnection) {
        if (sensitive || prefs.incognito) return
        if (cursorInsideWord(ic)) return          // potongan kata di depan kursor tidak dipelajari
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
        lastBlock = try {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        } catch (_: Exception) {
            null
        }
        toast("Ditempel")
        updateSuggestions()
    }

    private fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun hasSelection(): Boolean = currentInputConnection?.let { selectionActive(it) } == true

    /**
     * Ada teks terpilih? Memakai posisi seleksi yang dilaporkan editor lebih dulu: getSelectedText menyalin SELURUH
     * teks terpilih lewat IPC, mahal bila yang dipilih satu dokumen panjang. Bila laporan menyatakan tidak ada seleksi,
     * dicek sekali lagi lewat IPC (murah saat memang kosong) untuk editor yang jarang melapor.
     */
    private fun selectionActive(ic: InputConnection): Boolean =
        selStart != selEnd || !ic.getSelectedText(0).isNullOrEmpty()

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
        lastBlock = text
        close()
    }
}
