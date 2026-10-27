package dev.ntweaks.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorResolver
import dev.ntweaks.clock.DateStyle
import dev.ntweaks.clock.DateText
import dev.ntweaks.clock.EditorGeometry
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.hidesWidgets
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The lock screen at full display size, fitted to the window: wallpaper, date, clock and subject cut-out with
 * SystemUI's layering and geometry, plus a selection box and page dots. Drag moves the clock, a corner handle or a
 * pinch resizes it, double-tap resets, a horizontal fling elsewhere changes face. Edits go to [draft]; the in-app
 * clock hooks apply them to the clock view.
 */
class PreviewView(context: Context) : FrameLayout(context) {
    /** Display-sized; the root the in-app Depth hook measures the subject in. */
    val screen = FrameLayout(context)
    private val wallpaper = ImageView(context)
    private val clockSlot = FrameLayout(context)
    private val date = TextView(context).apply { gravity = Gravity.CENTER; setTextColor(Color.WHITE) }
    private val subject = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_XY }
    private val overlay = Overlay()
    private val displayW: Int
    private val displayH: Int
    private val dp = resources.displayMetrics.density
    private var fit = 1f

    var draft: DraftPrefs? = null
    var face: String? = null
    var clock: View? = null
        private set
    /** Whether the clock region is dark (light text); the date's "same as clock" colour follows it. */
    var dark = true
    var onSwipe: (dir: Int) -> Unit = {}
    var onClockTap: () -> Unit = {}
    var onDateTap: () -> Unit = {}
    var onBackgroundTap: () -> Unit = {}
    private var selected = false
    private var snappedX = false
    private var snappedY = false

    init {
        val b = context.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
        displayW = b.width()
        displayH = b.height()
        screen.addView(wallpaper, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        // Nothing's date row: 173..251 of 2412 px on the Phone (2), centred, right above the large clock.
        screen.addView(date, LayoutParams(LayoutParams.MATCH_PARENT, clockTop() - dateTop()).apply { topMargin = dateTop() })
        screen.addView(clockSlot, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        screen.addView(subject, LayoutParams(0, 0))
        screen.setBackgroundColor(0xFF202020.toInt())
        screen.pivotX = 0f
        screen.pivotY = 0f
        addView(screen, LayoutParams(displayW, displayH))
        addView(overlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        setBackgroundColor(Color.BLACK)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        fit = minOf(w / displayW.toFloat(), h / displayH.toFloat())
        screen.scaleX = fit
        screen.scaleY = fit
        screen.translationX = (w - displayW * fit) / 2
        screen.translationY = (h - displayH * fit) / 2
    }

    fun setWallpaper(bmp: Bitmap?) {
        // Android shows a wallpaper at least as big as the screen at 1:1, centred (the depth cut-out lines up with
        // that); smaller ones are scaled up to cover.
        wallpaper.scaleType = if (bmp != null && bmp.width >= displayW && bmp.height >= displayH) ImageView.ScaleType.CENTER
        else ImageView.ScaleType.CENTER_CROP
        wallpaper.setImageBitmap(bmp)
    }

    /** Shows the cut-out where SystemUI puts it (bitmap size, centred, FIT_XY) and returns that rect in display px. */
    fun setSubject(bmp: Bitmap?, visible: Boolean): Rect {
        subject.setImageBitmap(bmp)
        subject.visibility = if (bmp != null && visible) VISIBLE else GONE
        if (bmp == null) return Rect()
        val r = Rect((displayW - bmp.width) / 2, (displayH - bmp.height) / 2, 0, 0).apply { right = left + bmp.width; bottom = top + bmp.height }
        subject.layoutParams = LayoutParams(bmp.width, bmp.height)
        subject.translationX = r.left.toFloat()
        subject.translationY = r.top.toFloat()
        return r
    }

    fun setClock(view: View?, faceId: String?) {
        clockSlot.removeAllViews()
        clock = view
        face = faceId
        selected = false
        view ?: return
        clockSlot.addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = clockTop() })
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> overlay.invalidate() }
    }

    // ponytail: where Nothing's large clock starts, measured on the Phone (2) (251 of 2412 px); read it from
    // SystemUI if other devices differ.
    private fun clockTop() = (displayH * 0.104f).toInt()
    private fun dateTop() = (displayH * 0.0717f).toInt()

    /** The clock's rect in this view's coordinates, for placing the capsule under it. */
    fun clockBounds(): RectF? = clockRect()?.let {
        RectF(screen.translationX + it.left * fit, screen.translationY + it.top * fit, screen.translationX + it.right * fit, screen.translationY + it.bottom * fit)
    }

    private var dateFont: Pair<Any, Typeface?>? = null

    /** The date line as the lock screen would show it with the draft's date settings. */
    private fun showDate() {
        val all = draft?.all ?: emptyMap<String, Any>()
        val s = DateStyle.read(all)
        val locale = Locale.getDefault()
        val stock = DateFormat.format(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), Date())
        date.text = DateText.text(s, stock, Date(), locale)
        date.visibility = if (s.show) VISIBLE else INVISIBLE
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * s.sizePct / 100f)
        date.typeface = if (s.font == "clock") {
            val c = ClockStyle.read(all, face)
            val key = c.font to c.weight
            dateFont?.takeIf { it.first == key }?.second ?: FontImport.typeface(context, c.font, c.weight).also { dateFont = key to it }
        } else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        date.setTextColor(when (s.colorMode) {
            "custom" -> s.color
            "clock" -> ColorResolver.ink(ColorPrefs.read(all), Color.WHITE, dark, false) { d ->
                context.getColor(if (d) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            }.color
            else -> Color.WHITE
        })
    }

    private fun dateRect() = RectF(0f, dateTop().toFloat(), displayW.toFloat(), clockTop().toFloat())

    /** The clock's rect in display px, after the hooks' scale and offset. */
    private fun clockRect(): RectF? {
        val v = clock?.takeIf { it.width > 0 } ?: return null
        return RectF(0f, 0f, v.width.toFloat(), v.height.toFloat()).also { v.matrix.mapRect(it); it.offset(v.left.toFloat(), v.top.toFloat()) }
    }

    private fun allowed() = EditorGeometry.Area(0, (displayH * 0.05f).toInt(), displayW, (displayH * 0.85f).toInt())

    private fun style() = ClockStyle.read(draft?.all ?: emptyMap<String, Any>(), face)

    private fun write(block: android.content.SharedPreferences.Editor.() -> Unit) {
        draft?.edit()?.apply(block)?.apply()
        refresh()
    }

    /** After a draft change: the hooks apply it on the clock's next frame; redraw the box after that. */
    fun refresh() {
        showDate()
        postOnAnimation { overlay.invalidate() }
    }

    // ---- touch ---------------------------------------------------------------------------------------------

    private enum class Mode { NONE, MOVE, RESIZE }
    private var mode = Mode.NONE
    private var downX = 0f
    private var downY = 0f
    private var startDx = 0f
    private var startDy = 0f
    private var startScale = 1f
    private var startDist = 1f
    private var startRect: RectF? = null

    private fun sx(x: Float) = (x - screen.translationX) / fit
    private fun sy(y: Float) = (y - screen.translationY) / fit

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            selected = clockRect()?.contains(sx(e.x), sy(e.y)) == true
            overlay.invalidate()
            when {
                selected -> onClockTap()
                dateRect().contains(sx(e.x), sy(e.y)) -> onDateTap()
                else -> onBackgroundTap()
            }
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            val from = e1 ?: return false
            if (clockRect()?.contains(sx(from.x), sy(from.y)) == true || abs(vx) < 600 * dp || abs(vx) < abs(vy)) return false
            onSwipe(if (vx < 0) 1 else -1)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (clockRect()?.contains(sx(e.x), sy(e.y)) != true) return false
            write { remove(Keys.CLOCK_SCALE); remove(Keys.CLOCK_DX); remove(Keys.CLOCK_DY) }
            performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            return true
        }
    })

    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(d: ScaleGestureDetector): Boolean {
            if (clock == null) return false
            selected = true
            mode = Mode.NONE // a pinch replaces any drag in progress
            return true
        }

        override fun onScale(d: ScaleGestureDetector): Boolean {
            val s = scaled(style().scale, d.scaleFactor)
            write { putFloat(Keys.CLOCK_SCALE, s) }
            return true
        }
    })

    override fun onInterceptTouchEvent(e: MotionEvent) = true // the clock view must not take the gestures

    override fun onTouchEvent(e: MotionEvent): Boolean {
        pinch.onTouchEvent(e)
        gestures.onTouchEvent(e)
        if (pinch.isInProgress) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> start(e)
            MotionEvent.ACTION_MOVE -> when (mode) {
                Mode.MOVE -> move(e)
                Mode.RESIZE -> resize(e)
                Mode.NONE -> {}
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                mode = Mode.NONE
                snappedX = false
                snappedY = false
                overlay.invalidate()
            }
        }
        return true
    }

    private fun start(e: MotionEvent) {
        val r = clockRect() ?: return
        val x = sx(e.x)
        val y = sy(e.y)
        val st = style()
        downX = x; downY = y
        startDx = st.dx; startDy = st.dy; startScale = st.scale
        startRect = RectF(r)
        val handle = 28 * dp / fit
        mode = when {
            selected && corners(r).any { hypot(it.first - x, it.second - y) < handle } -> Mode.RESIZE
            r.contains(x, y) -> Mode.MOVE
            else -> Mode.NONE
        }
        startDist = hypot(x - r.centerX(), y - r.top).coerceAtLeast(1f)
        if (mode != Mode.NONE) { selected = true; parent?.requestDisallowInterceptTouchEvent(true) }
        overlay.invalidate()
    }

    private fun move(e: MotionEvent) {
        val r = startRect ?: return
        val area = EditorGeometry.Area(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
        var (dx, dy) = EditorGeometry.drag(sx(e.x) - downX, sy(e.y) - downY, area, allowed(), displayW, displayH, startDx, startDy)
        val threshold = 8 * dp / fit
        val (snapX, onX) = EditorGeometry.snap(dx, 0f, threshold, displayW.toFloat())
        val (snapY, onY) = EditorGeometry.snap(dy, 0f, threshold, displayH.toFloat())
        if ((onX && !snappedX) || (onY && !snappedY)) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        snappedX = onX; snappedY = onY
        dx = snapX; dy = snapY
        write { putFloat(Keys.CLOCK_DX, dx); putFloat(Keys.CLOCK_DY, dy) }
    }

    private fun resize(e: MotionEvent) {
        val r = clockRect() ?: return
        val dist = hypot(sx(e.x) - r.centerX(), sy(e.y) - r.top)
        write { putFloat(Keys.CLOCK_SCALE, scaled(startScale, dist / startDist)) }
    }

    /** [cur] x [factor], kept so the clock's bottom stays in the allowed area (Depth: at most 60% of the screen). */
    private fun scaled(cur: Float, factor: Float): Float {
        val r = clockRect() ?: return EditorGeometry.scale(cur, factor)
        val base = (r.height() / style().scale).toInt()
        val cap = if (face == FaceList.DEPTH) minOf(3f, displayH * 0.6f / base.coerceAtLeast(1)) else 3f
        return EditorGeometry.scale(cur, factor, max = EditorGeometry.maxScale(r.top.toInt(), base, allowed().bottom, cap))
    }

    private fun corners(r: RectF) = listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)

    // ---- selection box, guides, widgets hint -------------------------------------------------------------------

    private inner class Overlay : View(context) {
        private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = 0xFFFFFFFF.toInt()
            pathEffect = DashPathEffect(floatArrayOf(6 * dp, 4 * dp), 0f)
        }
        private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        private val knobEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = 0xFF000000.toInt() }
        private val guide = Paint().apply { color = 0xFFD71921.toInt(); strokeWidth = 1 * dp }
        private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = 11 * dp; textAlign = Paint.Align.CENTER }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            val r = clockRect() ?: return
            val ox = screen.translationX
            val oy = screen.translationY
            fun px(x: Float) = ox + x * fit
            fun py(y: Float) = oy + y * fit
            if (snappedX) canvas.drawLine(px(displayW / 2f), py(0f), px(displayW / 2f), py(displayH.toFloat()), guide)
            if (snappedY) canvas.drawLine(px(0f), py(r.top), px(displayW.toFloat()), py(r.top), guide)
            dots(canvas, py(r.bottom) + 20 * dp)
            if (selected) {
                canvas.drawRect(px(r.left) + dp, py(r.top), px(r.right) - dp, py(r.bottom), box)
                corners(RectF(px(r.left) + dp, py(r.top), px(r.right) - dp, py(r.bottom))).forEach { (x, y) ->
                    canvas.drawCircle(x, y, 6 * dp, knob)
                    canvas.drawCircle(x, y, 6 * dp, knobEdge)
                }
            }
            // Where Nothing's widgets would start: right under the default-size clock.
            val v = clock ?: return
            val st = style()
            val widgetsTop = v.top + v.height / (if (face?.startsWith("NTWEAKS_") == true) st.scale else 1f)
            if (hidesWidgets(st.hideWidgets, face, r.bottom.toInt(), widgetsTop.toInt())) {
                canvas.drawText("Widgets hidden", px(displayW / 2f), py(r.bottom) + 40 * dp, hint)
            }
        }

        /** One dot per face, the current one filled, centred at [y]. */
        private fun dots(canvas: Canvas, y: Float) {
            val ids = FaceList.NAMES.keys.toList()
            val gap = 10 * dp
            var x = width / 2f - gap * (ids.size - 1) / 2
            ids.forEach { id ->
                dot.color = if (id == face) Color.WHITE else 0x66FFFFFF
                canvas.drawCircle(x, y, 3 * dp, dot)
                x += gap
            }
        }
    }
}
