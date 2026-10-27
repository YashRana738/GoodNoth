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
import android.graphics.drawable.Drawable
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
import dev.ntweaks.clock.DepthWarp
import dev.ntweaks.clock.EditorGeometry
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.WidgetTiles
import dev.ntweaks.clock.hidesWidgets
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

/**
 * The lock screen at full display size, fitted to the window: wallpaper, date, clock and subject cut-out with
 * SystemUI's layering and geometry, plus a selection box. Drag moves the clock, a corner handle or a pinch resizes
 * it, double-tap resets; tapping the clock or the date reports it. Edits go to [draft]; the in-app clock hooks
 * apply them to the clock view.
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
    var onClockTap: () -> Unit = {}
    var onDateTap: () -> Unit = {}
    var onWidgetsTap: () -> Unit = {}
    var onShortcutTap: (slot: String) -> Unit = {}
    var onBackgroundTap: () -> Unit = {}

    /** Settings.Secure `systemui_widget_infos`: Nothing's stock lock widgets, drawn as placeholder tiles. */
    var widgetInfos: String? = null
        set(v) { field = v; overlay.invalidate() }

    /** Slot (bottom_start / bottom_end) → the shortcut's icon; a missing slot draws no circle. */
    var shortcutIcons: Map<String, Drawable?> = emptyMap()
        set(v) { field = v; overlay.invalidate() }
    private var selected = false
    private var subjectTops: IntArray? = null // per display column: the subject's highest opaque y, or MAX_VALUE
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

    /** The wallpaper as the lock screen shows it, at display size. */
    fun wallpaperFrame(): Bitmap = Bitmap.createBitmap(displayW, displayH, Bitmap.Config.ARGB_8888).also { b ->
        wallpaper.measure(MeasureSpec.makeMeasureSpec(displayW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(displayH, MeasureSpec.EXACTLY))
        wallpaper.layout(0, 0, displayW, displayH)
        wallpaper.draw(Canvas(b))
    }

    /** Shows the cut-out where SystemUI puts it (bitmap size, centred, FIT_XY) and returns that rect in display px. */
    fun setSubject(bmp: Bitmap?, visible: Boolean): Rect {
        subject.setImageBitmap(bmp)
        subject.visibility = if (bmp != null && visible) VISIBLE else GONE
        subjectTops = null
        if (bmp == null) return Rect()
        val r = Rect((displayW - bmp.width) / 2, (displayH - bmp.height) / 2, 0, 0).apply { right = left + bmp.width; bottom = top + bmp.height }
        if (visible) subjectTops = columnTops(bmp, r)
        subject.layoutParams = LayoutParams(bmp.width, bmp.height)
        subject.translationX = r.left.toFloat()
        subject.translationY = r.top.toFloat()
        return r
    }

    /** The cut-out's highest opaque pixel per display column (alpha > 64, like DepthMask). */
    private fun columnTops(bmp: Bitmap, at: Rect): IntArray {
        val src = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
        val tops = IntArray(displayW) { Int.MAX_VALUE }
        val row = IntArray(src.width)
        for (y in 0 until src.height) {
            src.getPixels(row, 0, src.width, 0, y, src.width, 1)
            for (x in row.indices) {
                val dx = at.left + x
                if (dx in tops.indices && tops[dx] == Int.MAX_VALUE && (row[x] ushr 24) > 64) tops[dx] = at.top + y
            }
        }
        return tops
    }

    /** Depth only: where the subject starts in [rect] as a fraction of its height (DepthWarp.clearance). */
    private fun clearance(rect: RectF): Float {
        val tops = subjectTops?.takeIf { face == FaceList.DEPTH } ?: return 1f
        val from = rect.left.toInt().coerceIn(0, tops.size)
        val to = rect.right.toInt().coerceIn(from, tops.size)
        val top = (from until to).minOfOrNull { tops[it] }?.takeIf { it < Int.MAX_VALUE }
        return DepthWarp.clearance(top, rect.top.toInt(), rect.height().toInt(), (style().gapDp * dp).toInt())
    }

    /**
     * Whether the clock may go to [next]: the subject must leave the top [DepthWarp.MIN_FRACTION] of it clear, so
     * it never covers much of the clock or squeezes the digits. A move that improves things is always allowed.
     */
    private fun depthAllows(next: RectF): Boolean {
        val c = clearance(next)
        return c >= DepthWarp.MIN_FRACTION || c >= (clockRect()?.let(::clearance) ?: c)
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

    // ponytail: Nothing's shortcut buttons and widget grid, measured on the Phone (2) (start button 84,2181 147 px;
    // 246 px cells from x 48); read them from SystemUI if other devices differ.
    private fun shortcutRect(slot: String): RectF {
        val size = displayW * 147f / 1080
        val left = if (slot == "bottom_start") displayW * 84f / 1080 else displayW - displayW * 84f / 1080 - size
        val top = displayH * 2181f / 2412
        return RectF(left, top, left + size, top + size)
    }

    /** Where Nothing's widgets start: right under the clock at its default size; null while they're hidden. */
    private fun widgetsTop(): Float? {
        val v = clock ?: return null
        val r = clockRect() ?: return null
        val st = style()
        val top = v.top + v.height / (if (face?.startsWith("NTWEAKS_") == true) st.scale else 1f)
        return top.takeUnless { hidesWidgets(st.hideWidgets, face, r.bottom.toInt(), top.toInt()) }
    }

    /** The widget tiles (inset like Nothing's), or one "+ Widgets" pill when there are none. */
    private fun widgetRects(top: Float): List<RectF> {
        val cell = displayW * 246f / 1080
        val inset = displayW * 29f / 1080
        val tiles = WidgetTiles.parse(widgetInfos, cell.toInt(), (displayW * 48f / 1080).toInt(), top.toInt(), false)
        if (tiles.isNotEmpty()) return tiles.map { RectF(it.left + inset, it.top + inset, it.right - inset, it.bottom - inset) }
        val w = 160 * dp / fit
        return listOf(RectF(displayW / 2f - w / 2, top + inset, displayW / 2f + w / 2, top + inset + 44 * dp / fit))
    }

    private fun widgetsHit(x: Float, y: Float): Boolean {
        val top = widgetsTop()
        val rects = if (top != null) widgetRects(top) else clockRect()?.let { listOf(RectF(0f, it.bottom, displayW.toFloat(), it.bottom + 36 * dp / fit)) }.orEmpty()
        return rects.any { it.contains(x, y) }
    }

    /** The clock's rect in display px, after the hooks' scale and offset. */
    private fun clockRect(): RectF? {
        val v = clock?.takeIf { it.width > 0 } ?: return null
        return RectF(0f, 0f, v.width.toFloat(), v.height.toFloat()).also { v.matrix.mapRect(it); it.offset(v.left.toFloat(), v.top.toFloat()) }
    }

    /** Where the clock may go: from the date row down to just above the shortcut buttons. */
    private fun allowed() = EditorGeometry.Area(0, dateTop(), displayW, (shortcutRect("bottom_start").top - 16 * dp / fit).toInt())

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
            val x = sx(e.x)
            val y = sy(e.y)
            val slot = shortcutIcons.keys.firstOrNull { shortcutRect(it).contains(x, y) }
            when {
                slot != null -> onShortcutTap(slot)
                selected -> onClockTap()
                dateRect().contains(x, y) -> onDateTap()
                widgetsHit(x, y) -> onWidgetsTap()
                else -> onBackgroundTap()
            }
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (clockRect()?.contains(sx(e.x), sy(e.y)) != true) return false
            write {
                listOf(Keys.CLOCK_SCALE, Keys.CLOCK_DX, Keys.CLOCK_DY).forEach { k ->
                    remove(Keys.perFace(k, face))
                    if (face == FaceList.DEPTH) remove(k) // Depth's size from before per-face layout
                }
            }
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
            write { putFloat(Keys.perFace(Keys.CLOCK_SCALE, face), s) }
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
        if (!depthAllows(RectF(r).apply { offset((dx - startDx) * displayW, (dy - startDy) * displayH) })) return
        write { putFloat(Keys.perFace(Keys.CLOCK_DX, face), dx); putFloat(Keys.perFace(Keys.CLOCK_DY, face), dy) }
    }

    private fun resize(e: MotionEvent) {
        val r = clockRect() ?: return
        val dist = hypot(sx(e.x) - r.centerX(), sy(e.y) - r.top)
        write { putFloat(Keys.perFace(Keys.CLOCK_SCALE, face), scaled(startScale, dist / startDist)) }
    }

    /**
     * [cur] x [factor], kept so the clock's bottom stays in the allowed area (Depth: at most 60% of the screen) and,
     * on Depth, clear of the subject ([depthAllows]); the current scale when it wouldn't be.
     */
    private fun scaled(cur: Float, factor: Float): Float {
        val r = clockRect() ?: return EditorGeometry.scale(cur, factor)
        val base = (r.height() / style().scale).toInt()
        val cap = if (face == FaceList.DEPTH) minOf(3f, displayH * 0.6f / base.coerceAtLeast(1)) else 3f
        val s = EditorGeometry.scale(cur, factor, max = EditorGeometry.maxScale(r.top.toInt(), base, allowed().bottom, cap))
        return if (depthAllows(RectF(r).apply { bottom = top + base * s })) s else style().scale // Depth grows down from its top
    }

    private fun corners(r: RectF) = listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)

    // ---- selection box, guides, widgets hint -------------------------------------------------------------------

    private inner class Overlay : View(context) {
        private val box = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = 0xFFFFFFFF.toInt()
            pathEffect = DashPathEffect(floatArrayOf(6 * dp, 4 * dp), 0f)
        }
        private val limits = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1 * dp; color = 0x99FFFFFF.toInt()
            pathEffect = DashPathEffect(floatArrayOf(4 * dp, 4 * dp), 0f)
        }
        private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        private val knobEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * dp; color = 0xFF000000.toInt() }
        private val guide = Paint().apply { color = 0xFFD71921.toInt(); strokeWidth = 1 * dp }
        private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = 11 * dp; textAlign = Paint.Align.CENTER }
        private val frost = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40FFFFFF }
        private val frostEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1 * dp; color = 0x59FFFFFF }
        private val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x59000000 }
        private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 14 * dp; textAlign = Paint.Align.CENTER }

        override fun onDraw(canvas: Canvas) {
            val ox = screen.translationX
            val oy = screen.translationY
            fun px(x: Float) = ox + x * fit
            fun py(y: Float) = oy + y * fit
            fun view(rect: RectF) = RectF(px(rect.left), py(rect.top), px(rect.right), py(rect.bottom))
            shortcutIcons.forEach { (slot, icon) ->
                val c = view(shortcutRect(slot))
                canvas.drawCircle(c.centerX(), c.centerY(), c.width() / 2, circle)
                icon?.let {
                    val half = (c.width() * 0.22f).toInt()
                    it.setBounds(c.centerX().toInt() - half, c.centerY().toInt() - half, c.centerX().toInt() + half, c.centerY().toInt() + half)
                    it.setTint(0xFFFFFFFF.toInt())
                    it.draw(canvas)
                }
            }
            val r = clockRect() ?: return
            if (mode != Mode.NONE) allowed().let { a ->
                canvas.drawRoundRect(px(a.left.toFloat()) + 8 * dp, py(a.top.toFloat()), px(a.right.toFloat()) - 8 * dp, py(a.bottom.toFloat()), 16 * dp, 16 * dp, limits)
            }
            if (snappedX) canvas.drawLine(px(displayW / 2f), py(0f), px(displayW / 2f), py(displayH.toFloat()), guide)
            if (snappedY) canvas.drawLine(px(0f), py(r.top), px(displayW.toFloat()), py(r.top), guide)
            if (selected) {
                canvas.drawRect(px(r.left) + dp, py(r.top), px(r.right) - dp, py(r.bottom), box)
                corners(RectF(px(r.left) + dp, py(r.top), px(r.right) - dp, py(r.bottom))).forEach { (x, y) ->
                    canvas.drawCircle(x, y, 6 * dp, knob)
                    canvas.drawCircle(x, y, 6 * dp, knobEdge)
                }
            }
            val top = widgetsTop() ?: return canvas.drawText("Widgets hidden", px(displayW / 2f), py(r.bottom) + 18 * dp, hint)
            val rects = widgetRects(top)
            val tiles = WidgetTiles.parse(widgetInfos, 1, 0, 0, false).isNotEmpty() // else the one "+ Widgets" pill
            rects.forEach { t ->
                val v = view(t)
                val radius = if (tiles) 24 * dp * fit else v.height() / 2
                canvas.drawRoundRect(v, radius, radius, frost)
                canvas.drawRoundRect(v, radius, radius, frostEdge)
                if (!tiles) canvas.drawText("+  Widgets", v.centerX(), v.centerY() - (label.ascent() + label.descent()) / 2, label)
            }
        }
    }
}
