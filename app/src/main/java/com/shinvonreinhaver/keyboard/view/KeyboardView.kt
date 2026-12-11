package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import com.shinvonreinhaver.keyboard.layout.Accents
import com.shinvonreinhaver.keyboard.layout.Key
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layout
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.layout.FieldKind
import com.shinvonreinhaver.keyboard.layout.KeyDescriptions
import com.shinvonreinhaver.keyboard.layout.KeyboardStyle
import com.shinvonreinhaver.keyboard.swipe.SmartHit
import com.shinvonreinhaver.keyboard.swipe.SwipeKey
import com.shinvonreinhaver.keyboard.swipe.SwipeTracker
import com.shinvonreinhaver.keyboard.theme.KbTheme
import com.shinvonreinhaver.keyboard.theme.Themes
import kotlin.math.abs

/**
 * Keyboard yang digambar sendiri dengan Canvas. Mendukung mode normal dan split
 * (dua belah dengan celah di tengah dan tombol "mirror", mis. g dan v di kedua sisi).
 */
class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onKeyDown(key: Key)
        fun onKey(key: Key, viaHint: Boolean)
        fun onSpaceSwipe(steps: Int)
        /** Geser dari tombol hapus ke kiri: [words] = jumlah kata yang kini terpilih (0 = batal). */
        fun onDeleteSwipe(words: Int)
        /** Jari diangkat setelah geser hapus: hapus teks yang terpilih. */
        fun onDeleteSwipeEnd()
        /** Swipe typing selesai: [path] = x0,y0,x1,y1,... dalam piksel view; [keys] = posisi tombol huruf aktual. */
        fun onSwipe(path: FloatArray, keys: List<SwipeKey>)
    }

    var listener: Listener? = null

    /** Diatur service: false di kolom sandi/email/URL, layer simbol, atau bila swipe dimatikan di pengaturan. */
    var swipeEnabled = false
        set(v) { field = v; if (!v) { tracker.reset(); swipePointer = -1; invalidate() } }

    private val tracker = SwipeTracker(minDistance = 40f)
    private var swipePointer = -1
    private val trailPath = android.graphics.Path()
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private class KeyRect(val key: Key, val r: RectF)

    private var layout: Layout = Layouts.letters(FieldKind.NORMAL, false, Icon.ENTER)
    private var theme: KbTheme = Themes.builtin(2)!!
    private var split = false
    private var gapPercent = 12
    private var showHints = true
    private var keyAlphaPct = 85
    private var longPressMs = 350L
    private var shiftState = 0
    private var lettersLayer = true
    private var spaceLabel = ""
    private var cornerPct = 42
    private var gapHDp = 5f
    private var gapVDp = 7f
    private var lip = true
    private var fontScale = 1f
    private var popupOn = true
    private var accentsOn = true
    private var quickPeriodOn = true
    private var spaceCursorOn = true
    private var swipeDeleteOn = true
    private var swipeSensitive = false
    private var optionsDirty = false

    /** Diatur service ("Smart key-hit"): apakah huruf ini masih bisa melanjutkan kata yang sedang diketik. */
    var letterOk: ((Char) -> Boolean)? = null

    init { contentDescription = "Keyboard ShinKey" }

    private val rects = ArrayList<KeyRect>()
    private val presses = SparseArray<Press>()
    private val uiHandler = Handler(Looper.getMainLooper())

    private val d = resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPainter = IconPainter()
    private val faceRect = RectF()
    private val lipRect = RectF()
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }

    /**
     * Terapkan susunan tombol dan gaya. Aman dipanggil kapan saja (mis. saat slider pengaturan digeser):
     * sentuhan yang sedang berlangsung hanya dibatalkan bila susunan tombol benar-benar berubah.
     */
    fun configure(layout: Layout, style: KeyboardStyle, lettersLayer: Boolean, shiftState: Int, spaceLabel: String) {
        val sameKeys = this.layout.signature == layout.signature && this.split == style.split
        this.layout = layout
        this.theme = style.theme
        this.split = style.split
        this.gapPercent = style.splitGapPct
        this.showHints = style.showHints
        this.keyAlphaPct = style.keyAlphaPct
        this.longPressMs = style.longPressMs.toLong()
        this.cornerPct = style.cornerPct
        this.gapHDp = style.gapHDp
        this.gapVDp = style.gapVDp
        this.lip = style.lip
        this.fontScale = style.fontScale
        this.popupOn = style.popup
        this.accentsOn = style.accents
        this.quickPeriodOn = style.quickPeriod
        this.spaceCursorOn = style.spaceCursor
        this.swipeDeleteOn = style.swipeDelete
        this.swipeSensitive = style.swipeSensitive
        this.lettersLayer = lettersLayer
        this.shiftState = shiftState
        this.spaceLabel = spaceLabel
        if (!sameKeys) cancelAll()
        rebuild()
        invalidate()
    }

    fun setShiftState(state: Int) {
        shiftState = state
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED)
            dp(50f * 4 + 8).toInt() else MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuild()
    }

    private fun vPad() = dp(4f)

    private fun rebuild() {
        rects.clear()
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val rows = layout.rows
        // tinggi baris proporsional: baris panah lebih pendek daripada baris huruf
        val totalFactor = rows.sumOf { it.height.toDouble() }.toFloat().coerceAtLeast(0.1f)
        val avail = h - 2 * vPad()
        var rowTop = vPad()

        for (row in rows) {
            val top = rowTop
            val bottom = top + avail * row.height / totalFactor
            rowTop = bottom
            if (!split) {
                val total = row.keys.sumOf { it.weight.toDouble() }.toFloat() + row.indent * 2
                val unit = w / total
                var x = row.indent * unit
                for (k in row.keys) {
                    val kw = k.weight * unit
                    rects += KeyRect(k, RectF(x, top, x + kw, bottom))
                    x += kw
                }
            } else {
                val gap = w * gapPercent / 100f
                val half = (w - gap) / 2f
                val spaceIdx = row.keys.indexOfFirst { it.type == KeyType.SPACE }
                if (spaceIdx >= 0) {
                    val left = row.keys.subList(0, spaceIdx)
                    val right = row.keys.subList(spaceIdx + 1, row.keys.size)
                    val u = half / 5f
                    var x = 0f
                    for (k in left) {
                        val kw = k.weight * u
                        rects += KeyRect(k, RectF(x, top, x + kw, bottom)); x += kw
                    }
                    val rightW = right.sumOf { it.weight.toDouble() }.toFloat() * u
                    rects += KeyRect(row.keys[spaceIdx], RectF(x, top, w - rightW, bottom))
                    x = w - rightW
                    for (k in right) {
                        val kw = k.weight * u
                        rects += KeyRect(k, RectF(x, top, x + kw, bottom)); x += kw
                    }
                } else {
                    val leftKeys = row.keys.subList(0, row.splitAfter)
                    val rightKeys = ArrayList<Key>()
                    val lastLeft = leftKeys.lastOrNull()
                    if (lastLeft != null && lastLeft.mirror) rightKeys += lastLeft
                    rightKeys += row.keys.subList(row.splitAfter, row.keys.size)
                    placeGroup(leftKeys, 0f, half, top, bottom)
                    placeGroup(rightKeys, half + gap, half, top, bottom)
                }
            }
        }
        updateSwipeThreshold()
    }

    private fun isLetterKey(k: Key) = k.type == KeyType.CHAR && k.label.length == 1 && k.label[0] in 'a'..'z'

    private fun updateSwipeThreshold() {
        val ws = rects.filter { isLetterKey(it.key) }.map { it.r.width() }.sorted()
        if (ws.isNotEmpty()) tracker.minDistance = ws[ws.size / 2] * (if (swipeSensitive) 0.55f else 0.9f)
    }

    /** Posisi tombol huruf yang sedang tampil (dipakai decoder swipe; mengikuti split/landscape/ukuran). */
    private fun swipeKeys(): List<SwipeKey> = rects.filter { isLetterKey(it.key) }.map {
        SwipeKey(it.key.label[0], it.r.centerX(), it.r.centerY(), it.r.width(), it.r.height())
    }

    private fun letterAt(x: Float, y: Float): Char? =
        findKey(x, y)?.key?.takeIf { isLetterKey(it) }?.label?.get(0)

    private fun placeGroup(keys: List<Key>, startX: Float, width: Float, top: Float, bottom: Float) {
        val total = keys.sumOf { it.weight.toDouble() }.toFloat()
        if (total <= 0f) return
        val unit = width / total
        var x = startX
        for (k in keys) {
            val kw = k.weight * unit
            rects += KeyRect(k, RectF(x, top, x + kw, bottom))
            x += kw
        }
    }

    // ---------- gambar ----------

    private fun isKeyPressed(kr: KeyRect): Boolean {
        for (i in 0 until presses.size()) {
            val p = presses.valueAt(i)
            if (p.kr === kr && !p.swipeMode) return true
        }
        return false
    }

    /** Pusat vertikal teks berdasarkan metrik font (lebih tepat daripada tebakan tinggi/3). */
    private fun baseline(paint: Paint, cy: Float): Float {
        val fm = paint.fontMetrics
        return cy - (fm.ascent + fm.descent) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        val lipPx = if (lip) dp(1.6f) else 0f
        for (kr in rects) {
            val k = kr.key
            faceRect.set(kr.r)
            faceRect.inset(dp(gapHDp) / 2f, dp(gapVDp) / 2f)
            if (faceRect.width() <= 0f || faceRect.height() <= 0f) continue
            // kelengkungan relatif terhadap tinggi tombol: 100% = kapsul, 0% = kotak
            val radius = minOf(faceRect.height() / 2f * cornerPct / 100f, faceRect.width() / 2f)
            val pressed = isKeyPressed(kr)
            val shiftActive = k.type == KeyType.SHIFT && shiftState > 0

            var base = when {
                k.type == KeyType.ENTER -> theme.accent
                shiftActive -> Themes.mix(theme.keySpecial, theme.accent, 0.6f)
                k.special -> theme.keySpecial
                else -> theme.key
            }
            if (pressed) base = Themes.mix(base, theme.accent, 0.55f)
            val faceColor = if (k.type == KeyType.ENTER || pressed) base else withAlphaPct(base, keyAlphaPct)

            // elevasi tipis: bibir gelap di bawah tombol; saat ditekan tombol turun sedikit
            if (!pressed) {
                if (lip) {
                    lipRect.set(faceRect.left, faceRect.top + lipPx, faceRect.right, faceRect.bottom + lipPx)
                    fill.color = withAlphaPct(Themes.shade(base, 0.35f), minOf(keyAlphaPct + 10, 100))
                    canvas.drawRoundRect(lipRect, radius, radius, fill)
                }
            } else {
                faceRect.offset(0f, lipPx * 0.6f)
            }
            fill.color = faceColor
            canvas.drawRoundRect(faceRect, radius, radius, fill)

            val fg = when {
                k.type == KeyType.ENTER -> Themes.onColor(theme.accent)
                shiftActive || pressed -> Themes.onColor(base)
                else -> theme.text
            }
            val cx = faceRect.centerX()
            val cy = faceRect.centerY()
            val maxH = faceRect.height()

            if (k.icon != null) {
                val ic = if (k.type == KeyType.SHIFT && shiftState == 2) Icon.CAPS else k.icon
                val size = minOf(dp(24f), minOf(faceRect.width(), maxH) * 0.62f)
                iconPainter.draw(canvas, ic, cx, cy, size, fg, filled = k.type == KeyType.SHIFT && shiftState == 1)
            } else if (k.type == KeyType.SPACE) {
                labelPaint.typeface = Typeface.DEFAULT
                labelPaint.color = theme.hint
                labelPaint.textSize = minOf(sp(12f) * fontScale, maxH * 0.3f)
                canvas.drawText(spaceLabel, cx, baseline(labelPaint, cy), labelPaint)
            } else {
                val shifted = lettersLayer && shiftState > 0 && k.type == KeyType.CHAR
                val text = if (shifted) k.label.uppercase() else k.label
                val single = k.type == KeyType.CHAR && text.codePointCount(0, text.length) == 1
                labelPaint.typeface = if (single) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
                labelPaint.color = fg
                // ukuran dibatasi tinggi tombol supaya tidak terpotong saat font sistem diperbesar
                labelPaint.textSize = if (single) minOf(sp(22f) * fontScale, maxH * 0.48f) else minOf(sp(14f) * fontScale, maxH * 0.34f)
                canvas.drawText(text, cx, baseline(labelPaint, cy), labelPaint)
            }

            if (showHints && lettersLayer && k.hint != null && k.type == KeyType.CHAR) {
                hintPaint.color = theme.hint
                hintPaint.textSize = minOf(minOf(sp(10f), dp(11f)) * fontScale, maxH * 0.22f)
                canvas.drawText(k.hint, faceRect.right - dp(4.5f), faceRect.top + dp(12f), hintPaint)
            }
        }
        if (popupOn) drawPopups(canvas)
        drawOptions(canvas)
        drawTrail(canvas)
    }

    private val popupRect = RectF()

    /**
     * Pratinjau tombol: huruf yang ditekan tampil besar di atas jari (seperti Gboard). Tombol baris paling atas
     * menggambar sedikit di luar batas view; service mematikan clipChildren pada induknya agar tetap terlihat.
     */
    private fun drawPopups(canvas: Canvas) {
        for (i in 0 until presses.size()) {
            val id = presses.keyAt(i)
            val p = presses.valueAt(i)
            val k = p.kr.key
            if (k.type != KeyType.CHAR || p.swipeMode || p.options != null || (id == swipePointer && tracker.isSwipe)) continue
            val shifted = lettersLayer && shiftState > 0
            val text = when {
                p.longFired && k.hint != null -> k.hint        // tahan lama: tampilkan simbol yang akan diketik
                shifted -> k.label.uppercase()
                else -> k.label
            }
            if (text.isBlank()) continue
            faceRect.set(p.kr.r)
            faceRect.inset(dp(gapHDp) / 2f, dp(gapVDp) / 2f)
            val w = maxOf(faceRect.width() + dp(10f), dp(52f))
            val h = maxOf(faceRect.height() * 1.15f, dp(58f))
            val left = (faceRect.centerX() - w / 2f).coerceIn(dp(2f), maxOf(width - w - dp(2f), dp(2f)))
            val bottom = faceRect.top + dp(6f)
            popupRect.set(left, bottom - h, left + w, bottom)
            val body = Themes.mix(theme.key, theme.accent, 0.25f)
            val r = dp(12f)
            popupRect.offset(0f, dp(1.5f))
            fill.color = withAlphaPct(Themes.shade(body, 0.45f), 70)
            canvas.drawRoundRect(popupRect, r, r, fill)
            popupRect.offset(0f, -dp(1.5f))
            fill.color = body
            canvas.drawRoundRect(popupRect, r, r, fill)
            labelPaint.typeface = Typeface.DEFAULT
            labelPaint.color = Themes.ensureContrast(theme.text, body, 4.5)
            labelPaint.textSize = minOf(sp(30f) * fontScale, h * 0.55f)
            canvas.drawText(text, popupRect.centerX(), baseline(labelPaint, popupRect.centerY()), labelPaint)
        }
    }

    /** Gambar ulang view; bila popup aktif, gambar ulang juga area di luar batas view tempat popup muncul. */
    private fun refresh() {
        invalidate()
        var any = false
        for (i in 0 until presses.size()) if (presses.valueAt(i).options != null) any = true
        if (popupOn || any || optionsDirty) rootView?.invalidate()
        optionsDirty = any     // sekali lagi setelah popup hilang, supaya sisa gambar di luar batas view terhapus
    }

    private val optRect = RectF()

    /** Popup pilihan karakter (aksen, tanda baca, simbol) di atas tombol yang ditahan. */
    private fun drawOptions(canvas: Canvas) {
        for (i in 0 until presses.size()) {
            val p = presses.valueAt(i)
            val opts = p.options ?: continue
            val n = opts.size
            faceRect.set(p.kr.r)
            faceRect.inset(dp(gapHDp) / 2f, dp(gapVDp) / 2f)
            val cellH = dp(50f)
            val top = faceRect.top - cellH + dp(2f)
            val left = if (p.optDir > 0) p.optStart else p.optStart - p.optCell * n
            val body = Themes.mix(theme.key, theme.accent, 0.2f)
            val r = dp(12f)
            popupRect.set(left, top, left + p.optCell * n, top + cellH)
            popupRect.offset(0f, dp(1.5f))
            fill.color = withAlphaPct(Themes.shade(body, 0.45f), 70)
            canvas.drawRoundRect(popupRect, r, r, fill)
            popupRect.offset(0f, -dp(1.5f))
            fill.color = body
            canvas.drawRoundRect(popupRect, r, r, fill)
            labelPaint.typeface = Typeface.DEFAULT
            labelPaint.textSize = minOf(sp(22f) * fontScale, cellH * 0.5f)
            for (j in 0 until n) {
                val cl = if (p.optDir > 0) p.optStart + j * p.optCell else p.optStart - (j + 1) * p.optCell
                val selected = j == p.optionIndex
                if (selected) {
                    optRect.set(cl + dp(2f), top + dp(3f), cl + p.optCell - dp(2f), top + cellH - dp(3f))
                    fill.color = theme.accent
                    canvas.drawRoundRect(optRect, r * 0.7f, r * 0.7f, fill)
                }
                labelPaint.color = if (selected) Themes.onColor(theme.accent) else Themes.ensureContrast(theme.text, body, 4.5)
                canvas.drawText(opts[j], cl + p.optCell / 2f, baseline(labelPaint, top + cellH / 2f), labelPaint)
            }
        }
    }

    private fun optionsFor(k: Key): List<String> =
        Accents.options(k.label, k.hint, showHints, accentsOn, quickPeriodOn, lettersLayer && shiftState > 0)

    /** Hitung letak popup: pilihan pertama tepat di atas tombol, memanjang ke kanan (atau ke kiri di dekat tepi kanan). */
    private fun layoutOptions(p: Press) {
        val n = p.options?.size ?: return
        faceRect.set(p.kr.r)
        faceRect.inset(dp(gapHDp) / 2f, dp(gapVDp) / 2f)
        var cell = maxOf(dp(40f), faceRect.width())
        val maxTotal = width - dp(4f)
        if (cell * n > maxTotal) cell = maxTotal / n
        val total = cell * n
        val cx = faceRect.centerX()
        if (cx - cell / 2f + total <= width - dp(2f)) {
            p.optDir = 1
            p.optStart = maxOf(cx - cell / 2f, dp(2f))
        } else {
            p.optDir = -1
            p.optStart = minOf(cx + cell / 2f, width - dp(2f))
        }
        p.optCell = cell
    }

    private fun updateOption(p: Press, x: Float) {
        val n = p.options?.size ?: return
        val idx = kotlin.math.floor(((x - p.optStart) * p.optDir) / p.optCell).toInt().coerceIn(0, n - 1)
        if (idx != p.optionIndex) {
            p.optionIndex = idx
            refresh()
        }
    }

    /** Geser dari tombol hapus ke kiri memilih kata demi kata; jari diangkat menghapusnya. */
    private fun handleDeleteSwipe(p: Press, x: Float) {
        val step = dp(26f)
        val back = p.downX - x
        if (!p.swiped && back <= step * 0.8f) return
        if (!p.swiped) {
            p.swiped = true
            uiHandler.removeCallbacks(p.startRepeat)
            uiHandler.removeCallbacks(p.repeater)
        }
        val words = if (back < step * 0.5f) 0 else (back / step + 0.2f).toInt().coerceAtLeast(1)
        if (words != p.lastSteps) {
            p.lastSteps = words
            listener?.onDeleteSwipe(words)
        }
    }

    /** Jejak swipe ringan; hanya selama gesture dan hilang saat jari diangkat. */
    private fun drawTrail(canvas: Canvas) {
        if (swipePointer < 0 || !tracker.isSwipe || tracker.pointCount < 2) return
        trailPath.rewind()
        trailPath.moveTo(tracker.x(0), tracker.y(0))
        for (i in 1 until tracker.pointCount) trailPath.lineTo(tracker.x(i), tracker.y(i))
        trailPaint.color = withAlphaPct(theme.accent, 27)
        trailPaint.strokeWidth = dp(9f)
        canvas.drawPath(trailPath, trailPaint)
        trailPaint.color = withAlphaPct(theme.accent, 80)
        trailPaint.strokeWidth = dp(3.5f)
        canvas.drawPath(trailPath, trailPaint)
    }

    // ---------- sentuhan ----------

    private inner class Press(val kr: KeyRect, val downX: Float) {
        var longFired = false
        var swiped = false
        var swipeMode = false
        var lastSteps = 0
        var options: List<String>? = null
        var optionIndex = 0
        var optStart = 0f
        var optCell = 0f
        var optDir = 1
        val longPress = Runnable {
            longFired = true
            val opts = optionsFor(kr.key)
            if (opts.size > 1) {
                options = opts            // popup pilihan: dipilih dengan menggeser jari, diketik saat jari diangkat
                optionIndex = 0
                layoutOptions(this)
            } else {
                listener?.onKey(kr.key, true)   // satu simbol saja: langsung diketik
            }
            refresh()
        }
        val repeater: Runnable = object : Runnable {
            override fun run() {
                listener?.onKey(kr.key, false)
                uiHandler.postDelayed(this, 45)
            }
        }
        val startRepeat = Runnable { repeater.run() }
        fun cancel() {
            uiHandler.removeCallbacks(longPress)
            uiHandler.removeCallbacks(repeater)
            uiHandler.removeCallbacks(startRepeat)
        }
    }

    /**
     * Tombol di titik (x, y). Sentuhan di tepi kiri/kanan baris (mis. indent baris kedua atau pinggir layar)
     * dipetakan ke tombol terluar baris itu, supaya tidak ada area mati; celah split tengah tetap tidak aktif.
     */
    private fun findKey(x: Float, y: Float): KeyRect? {
        val yy = y.coerceIn(vPad() + 1f, height - vPad() - 1f)
        var leftmost: KeyRect? = null
        var rightmost: KeyRect? = null
        for (kr in rects) {
            if (kr.r.contains(x, yy)) return kr
            if (yy >= kr.r.top && yy <= kr.r.bottom) {
                if (leftmost == null || kr.r.left < leftmost.r.left) leftmost = kr
                if (rightmost == null || kr.r.right > rightmost.r.right) rightmost = kr
            }
        }
        if (leftmost != null && x < leftmost.r.left) return leftmost
        if (rightmost != null && x > rightmost.r.right) return rightmost
        return null
    }

    /** Pencarian tombol dengan "Smart key-hit": di perbatasan huruf, pilih yang cocok dengan kamus. */
    private fun findKeySmart(x: Float, y: Float): KeyRect? {
        val kr = findKey(x, y) ?: return null
        val ok = letterOk ?: return kr
        if (!lettersLayer || !isLetterKey(kr.key)) return kr
        val cands = ArrayList<SmartHit.Candidate>()
        for (r in rects) {
            if (!isLetterKey(r.key)) continue
            val dist = kotlin.math.hypot(x - r.r.centerX(), y - r.r.centerY())
            if (dist <= r.r.width() * 1.3f) cands += SmartHit.Candidate(r.key.label[0], dist)
        }
        val letter = SmartHit.pick(cands, kr.r.width() * 0.35f, ok) ?: return kr
        if (letter == kr.key.label[0]) return kr
        return rects.filter { isLetterKey(it.key) && it.key.label[0] == letter }
            .minByOrNull { kotlin.math.hypot(x - it.r.centerX(), y - it.r.centerY()) } ?: kr
    }

    private fun down(id: Int, x: Float, y: Float) {
        val kr = findKeySmart(x, y) ?: return
        val p = Press(kr, x)
        presses.put(id, p)
        if (swipeEnabled && lettersLayer && swipePointer == -1 && isLetterKey(kr.key)) {
            swipePointer = id
            tracker.start(x, y, kr.key.label[0])
        }
        listener?.onKeyDown(kr.key)
        when (kr.key.type) {
            // tombol hapus dan panah: satu aksi langsung, lalu berulang bila ditahan
            KeyType.BACKSPACE, KeyType.ARROW_LEFT, KeyType.ARROW_RIGHT, KeyType.ARROW_UP, KeyType.ARROW_DOWN -> {
                listener?.onKey(kr.key, false)
                p.longFired = true
                uiHandler.postDelayed(p.startRepeat, 400)
            }
            KeyType.CHAR -> if (lettersLayer && optionsFor(kr.key).isNotEmpty()) {
                uiHandler.postDelayed(p.longPress, longPressMs)
            }
            KeyType.GLOBE -> uiHandler.postDelayed(p.longPress, 500)
            else -> {}
        }
        refresh()
    }

    private fun move(id: Int, x: Float, y: Float) {
        val p = presses.get(id) ?: return
        if (p.options != null) {                 // popup pilihan karakter aktif: jari memilih, bukan menggeser kursor/swipe
            updateOption(p, x)
            return
        }
        if (id == swipePointer) {
            if (p.longFired) tracker.cancel()   // long-press hint sudah aktif: bukan swipe
            if (tracker.move(x, y, letterAt(x, y))) {
                p.swipeMode = true
                p.cancel()                      // batalkan long-press yang tertunda
            }
            if (p.swipeMode) {
                invalidate()
                return
            }
        }
        if (!p.longFired && findKey(x, y) !== p.kr) uiHandler.removeCallbacks(p.longPress)  // jari keluar dari tombol
        if (p.kr.key.type == KeyType.BACKSPACE && swipeDeleteOn) {
            handleDeleteSwipe(p, x)
            return
        }
        if (p.kr.key.type != KeyType.SPACE || !spaceCursorOn) return
        val step = dp(18f)
        val dx = x - p.downX
        if (abs(dx) > step * 0.8f) p.swiped = true
        if (p.swiped) {
            val steps = (dx / step).toInt()
            if (steps != p.lastSteps) {
                listener?.onSpaceSwipe(steps - p.lastSteps)
                p.lastSteps = steps
            }
        }
    }

    private fun up(id: Int) {
        val p = presses.get(id) ?: return
        p.cancel()
        presses.remove(id)
        if (id == swipePointer) {
            swipePointer = -1
            if (p.swipeMode) {
                val path = tracker.path()
                tracker.reset()
                invalidate()
                if (path != null) listener?.onSwipe(path, swipeKeys())
                return
            }
            tracker.reset()
        }
        val opts = p.options
        if (opts != null) {                      // jari diangkat di atas pilihan: ketik karakter itu
            opts.getOrNull(p.optionIndex)?.let { listener?.onKey(Key(it, KeyType.CHAR, it), true) }
            refresh()
            return
        }
        if (p.kr.key.type == KeyType.BACKSPACE && p.swiped) {
            listener?.onDeleteSwipeEnd()
            refresh()
            return
        }
        if (!p.longFired && !p.swiped) listener?.onKey(p.kr.key, false)
        refresh()
    }

    private fun cancelAll() {
        for (i in 0 until presses.size()) presses.valueAt(i).cancel()
        presses.clear()
        tracker.reset()
        swipePointer = -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) move(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> up(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> {
                cancelAll()
                refresh()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }

    // ---------- aksesibilitas (TalkBack): setiap tombol menjadi simpul sendiri ----------

    private val a11y = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            if (virtualViewId == View.NO_ID) {
                val info = AccessibilityNodeInfo.obtain(this@KeyboardView)
                this@KeyboardView.onInitializeAccessibilityNodeInfo(info)
                for (i in rects.indices) info.addChild(this@KeyboardView, i)
                return info
            }
            val kr = rects.getOrNull(virtualViewId) ?: return null
            val info = AccessibilityNodeInfo.obtain(this@KeyboardView, virtualViewId)
            info.setParent(this@KeyboardView)
            info.packageName = context.packageName
            info.className = "android.widget.Button"
            info.contentDescription = KeyDescriptions.describe(kr.key, shiftState, lettersLayer)
            val inParent = Rect(kr.r.left.toInt(), kr.r.top.toInt(), kr.r.right.toInt(), kr.r.bottom.toInt())
            @Suppress("DEPRECATION")
            info.setBoundsInParent(inParent)
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            info.setBoundsInScreen(Rect(inParent).apply { offset(loc[0], loc[1]) })
            info.isEnabled = true
            info.isClickable = true
            info.isFocusable = true
            info.isVisibleToUser = true
            info.addAction(AccessibilityNodeInfo.ACTION_CLICK)
            info.addAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
            return info
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: android.os.Bundle?): Boolean {
            if (virtualViewId == View.NO_ID) return this@KeyboardView.performAccessibilityAction(action, arguments)
            val kr = rects.getOrNull(virtualViewId) ?: return false
            return when (action) {
                AccessibilityNodeInfo.ACTION_CLICK -> {
                    listener?.onKeyDown(kr.key)
                    listener?.onKey(kr.key, false)
                    true
                }
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                    announce(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                    true
                }
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                    announce(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                    true
                }
                else -> false
            }
        }
    }

    private fun announce(virtualViewId: Int, type: Int) {
        val kr = rects.getOrNull(virtualViewId) ?: return
        @Suppress("DEPRECATION")
        val ev = AccessibilityEvent.obtain(type)
        ev.setSource(this, virtualViewId)
        ev.packageName = context.packageName
        ev.className = "android.widget.Button"
        ev.contentDescription = KeyDescriptions.describe(kr.key, shiftState, lettersLayer)
        parent?.requestSendAccessibilityEvent(this, ev)
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = a11y
}
