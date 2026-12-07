package com.shinvonreinhaver.keyboard.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import com.shinvonreinhaver.keyboard.layout.Key
import com.shinvonreinhaver.keyboard.layout.KeyType
import com.shinvonreinhaver.keyboard.layout.Layout
import com.shinvonreinhaver.keyboard.layout.Layouts
import com.shinvonreinhaver.keyboard.layout.FieldKind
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

    private var layout: Layout = Layouts.letters(FieldKind.NORMAL, false, "\u23CE")
    private var theme: KbTheme = Themes.resolve(com.shinvonreinhaver.keyboard.data.Prefs(context))
    private var split = false
    private var gapPercent = 12
    private var showHints = true
    private var keyAlphaPct = 85
    private var longPressMs = 350L
    private var shiftState = 0
    private var lettersLayer = true
    private var spaceLabel = ""

    private val rects = ArrayList<KeyRect>()
    private val presses = SparseArray<Press>()
    private val uiHandler = Handler(Looper.getMainLooper())

    private val d = resources.displayMetrics.density
    private fun dp(v: Float) = v * d
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT }

    fun configure(
        layout: Layout, theme: KbTheme, split: Boolean, gapPercent: Int, showHints: Boolean,
        keyAlphaPct: Int, longPressMs: Int, lettersLayer: Boolean, shiftState: Int, spaceLabel: String
    ) {
        this.layout = layout
        this.theme = theme
        this.split = split
        this.gapPercent = gapPercent
        this.showHints = showHints
        this.keyAlphaPct = keyAlphaPct
        this.longPressMs = longPressMs.toLong()
        this.lettersLayer = lettersLayer
        this.shiftState = shiftState
        this.spaceLabel = spaceLabel
        cancelAll()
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
        val rowH = (h - 2 * vPad()) / rows.size

        for ((ri, row) in rows.withIndex()) {
            val top = vPad() + ri * rowH
            val bottom = top + rowH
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
        if (ws.isNotEmpty()) tracker.minDistance = ws[ws.size / 2] * 0.9f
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

    private fun withAlpha(color: Int, pct: Int): Int =
        Color.argb((pct.coerceIn(0, 100) * 255) / 100, Color.red(color), Color.green(color), Color.blue(color))

    override fun onDraw(canvas: Canvas) {
        val pressedRects = HashSet<KeyRect>()
        for (i in 0 until presses.size()) if (!presses.valueAt(i).swipeMode) pressedRects += presses.valueAt(i).kr

        for (kr in rects) {
            val k = kr.key
            val rr = RectF(kr.r)
            rr.inset(dp(2.5f), dp(3f))
            val pressed = pressedRects.contains(kr)

            var base = when {
                k.type == KeyType.ENTER -> theme.accent
                k.type == KeyType.SHIFT && shiftState > 0 -> Themes.mix(theme.keySpecial, theme.accent, 0.6f)
                k.special -> theme.keySpecial
                else -> theme.key
            }
            if (pressed) base = Themes.mix(base, theme.accent, 0.55f)
            fill.color = if (k.type == KeyType.ENTER || pressed) base else withAlpha(base, keyAlphaPct)
            canvas.drawRoundRect(rr, dp(8f), dp(8f), fill)

            val textColor = if (k.type == KeyType.ENTER) Themes.onColor(theme.accent) else theme.text
            labelPaint.color = textColor

            when (k.type) {
                KeyType.SPACE -> {
                    labelPaint.textSize = sp(13f)
                    labelPaint.color = theme.hint
                    canvas.drawText(spaceLabel, rr.centerX(), rr.centerY() + sp(13f) / 3f, labelPaint)
                }
                else -> {
                    val shifted = lettersLayer && shiftState > 0 && k.type == KeyType.CHAR
                    val text = if (shifted) k.label.uppercase() else k.label
                    val big = k.type == KeyType.CHAR && text.length == 1
                    labelPaint.textSize = if (big) sp(21f) else sp(15f)
                    val label = if (k.type == KeyType.SHIFT && shiftState == 2) "\u21EA" else text
                    canvas.drawText(label, rr.centerX(), rr.centerY() + labelPaint.textSize / 3f, labelPaint)
                }
            }

            if (showHints && lettersLayer && k.hint != null && k.type == KeyType.CHAR) {
                hintPaint.color = theme.hint
                hintPaint.textSize = sp(10f)
                canvas.drawText(k.hint, rr.right - dp(5f), rr.top + dp(13f), hintPaint)
            }
        }
        drawTrail(canvas)
    }

    /** Jejak swipe ringan; hanya selama gesture dan hilang saat jari diangkat. */
    private fun drawTrail(canvas: Canvas) {
        if (swipePointer < 0 || !tracker.isSwipe || tracker.pointCount < 2) return
        trailPath.rewind()
        trailPath.moveTo(tracker.x(0), tracker.y(0))
        for (i in 1 until tracker.pointCount) trailPath.lineTo(tracker.x(i), tracker.y(i))
        trailPaint.color = withAlpha(theme.accent, 70)
        trailPaint.strokeWidth = dp(9f)
        canvas.drawPath(trailPath, trailPaint)
        trailPaint.color = withAlpha(theme.accent, 200)
        trailPaint.strokeWidth = dp(3.5f)
        canvas.drawPath(trailPath, trailPaint)
    }

    // ---------- sentuhan ----------

    private inner class Press(val kr: KeyRect, val downX: Float) {
        var longFired = false
        var swiped = false
        var swipeMode = false
        var lastSteps = 0
        val longPress = Runnable {
            longFired = true
            listener?.onKey(kr.key, true)
            invalidate()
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

    private fun findKey(x: Float, y: Float): KeyRect? {
        val yy = y.coerceIn(vPad() + 1f, height - vPad() - 1f)
        return rects.firstOrNull { it.r.contains(x, yy) }
    }

    private fun down(id: Int, x: Float, y: Float) {
        val kr = findKey(x, y) ?: return
        val p = Press(kr, x)
        presses.put(id, p)
        if (swipeEnabled && lettersLayer && swipePointer == -1 && isLetterKey(kr.key)) {
            swipePointer = id
            tracker.start(x, y, kr.key.label[0])
        }
        listener?.onKeyDown(kr.key)
        when (kr.key.type) {
            KeyType.BACKSPACE -> {
                listener?.onKey(kr.key, false)
                p.longFired = true
                uiHandler.postDelayed(p.startRepeat, 400)
            }
            KeyType.CHAR -> if (showHints && lettersLayer && kr.key.hint != null) {
                uiHandler.postDelayed(p.longPress, longPressMs)
            }
            KeyType.GLOBE -> uiHandler.postDelayed(p.longPress, 500)
            else -> {}
        }
        invalidate()
    }

    private fun move(id: Int, x: Float, y: Float) {
        val p = presses.get(id) ?: return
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
        if (p.kr.key.type != KeyType.SPACE) return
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
        if (!p.longFired && !p.swiped) listener?.onKey(p.kr.key, false)
        invalidate()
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
                invalidate()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }
}
