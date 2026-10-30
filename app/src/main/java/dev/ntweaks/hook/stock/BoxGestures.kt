package dev.ntweaks.hook.stock

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockBox
import dev.ntweaks.clock.ClockBox.Layout
import dev.ntweaks.clock.ClockSettings.Mode
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.DepthWarp
import dev.ntweaks.clock.Frame
import dev.ntweaks.hook.clock.ClockLayoutHook
import dev.ntweaks.hook.clock.DepthMask
import dev.ntweaks.hook.clock.FaceDrawHook
import io.github.libxposed.api.XposedModule

/**
 * Resize the custom clock inside its mode's box in Nothing's editor preview. A tap still opens Nothing's sheet;
 * dragging the clock up or down shrinks or grows it from its anchored top, left or right narrows or widens it about its
 * centre (a drag keeps to the axis it starts along), and one starting near a corner resizes it (width about the centre,
 * height from the opposite edge). It stays inside the box and, with Warp, leaves its digits their floor above the
 * subject; past that it stretches (rubber band) and springs back on release. Each mode keeps its own layout, staged in the draft.
 */
object BoxGestures {
    private const val CORNER_DP = 28
    private const val RUBBER_DP = 120
    private const val RUBBER_SIZE = 0.3f
    private const val BACK_MS = 280L
    private const val MIN_SCALE = 0.3f // ClockBox.valid's
    private const val COLUMN = 8 // px per subject column measured at a drag's start

    private class Drag(
        val mode: Mode, val box: Frame, val start: Layout, val cx: Int, val cy: Int, val id: Int, var x0: Float, var y0: Float,
        val inBox: (Layout) -> Boolean, val fits: (Layout) -> Boolean,
    ) {
        var good = start
        var shown = start
        var dragging = false
        var sideways = false // a body drag: along x (width) rather than y (height)
        // A layout already breaking a rule isn't held to that rule until it keeps it: Warp's subject rule often fails
        // where a clock starts, and that mustn't let it out of its box.
        var boxed = inBox(start)
        var clear = fits(start)
        fun ok(l: Layout) = (!boxed || inBox(l)) && (!clear || fits(l))
    }

    private var drag: Drag? = null
    private var tapped: ClockSheet.Part? = null // with the custom clock page open: the part a touch went down on
    private var back: ValueAnimator? = null
    private val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = -1
        alpha = 200
    }

    fun install(m: XposedModule, cl: ClassLoader) {
        val host = cl.loadClass("com.nothing.wallpaper.picker.lockscreen.ui.view.ClockHostEditPreview")
        // ClockHostEditPreview doesn't override it: ViewGroup's, for that one view.
        m.hook(ViewGroup::class.java.getDeclaredMethod("dispatchTouchEvent", MotionEvent::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            if (!host.isInstance(v)) return@intercept chain.proceed()
            val e = chain.getArg(0) as MotionEvent
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Land a spring back still running: cut short, the clock would stay rubber banded, past its limits.
                    back?.takeIf { it.isRunning }?.end() // a finished one would start again and replay its drag
                    drag = start(v, e)
                    tapped = if (ClockSheet.isOpen()) partAt(e.rawX, e.rawY) else null
                    // Off the clock and the date the box is empty: the wallpaper under it pans, as around the short clock.
                    if (drag == null && EditorBox.frame() != null && partAt(e.rawX, e.rawY) == null) return@intercept false
                    chain.proceed() // Nothing still sees it: a tap opens its sheet
                }
                MotionEvent.ACTION_MOVE -> {
                    val d = drag ?: return@intercept chain.proceed()
                    // The finger the drag started with: after another lifts, index 0 may be a different one.
                    val i = e.findPointerIndex(d.id).takeIf { it >= 0 } ?: return@intercept d.dragging || chain.proceed() as Boolean
                    val x = e.getRawX(i)
                    val y = e.getRawY(i)
                    if (!d.dragging) {
                        if (Math.hypot((x - d.x0).toDouble(), (y - d.y0).toDouble()) < ViewConfiguration.get(v.context).scaledTouchSlop) return@intercept chain.proceed()
                        d.dragging = true
                        tapped = null
                        d.sideways = Math.abs(x - d.x0) > Math.abs(y - d.y0)
                        // From here, not from the touch down: the slop isn't a resize.
                        d.x0 = x
                        d.y0 = y
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        val cancel = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }
                        try { chain.proceed(arrayOf(cancel)) } finally { cancel.recycle() }
                    }
                    move(v, d, x, y)
                    true
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    val d = drag
                    if (d?.dragging == true && e.getPointerId(e.actionIndex) == d.id) { drag = null; release(v, d) }
                    if (d?.dragging == true) true else chain.proceed()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val d = drag.also { drag = null }
                    val part = tapped.also { tapped = null }
                    when {
                        d?.dragging == true -> { release(v, d); true }
                        // On the custom clock page, a tap on the date or the clock shows just its settings.
                        part != null && e.actionMasked == MotionEvent.ACTION_UP -> {
                            val cancel = MotionEvent.obtain(e).apply { action = MotionEvent.ACTION_CANCEL }
                            try { chain.proceed(arrayOf(cancel)) } finally { cancel.recycle() }
                            ClockSheet.focus(part)
                            true
                        }
                        else -> chain.proceed()
                    }
                }
                else -> if (drag?.dragging == true) true else chain.proceed()
            }
        }
    }

    /** The drag a touch at [e] starts on the clock, or null when it misses the clock. */
    private fun start(v: View, e: MotionEvent): Drag? {
        val (mode, box) = EditorBox.frame() ?: return null
        val corner = grip(e.rawX, e.rawY) ?: return null
        val all = StockEditor.draft.all
        val l = ClockBox.read(all, mode)
        val fits = subjectRule(v, box, ClockStyle.read(all))
        return Drag(mode, box, l, corner.first, corner.second, e.getPointerId(0), e.rawX, e.rawY, { ClockBox.valid(box, it) }) { fits(ClockBox.frame(box, it)) }
    }

    /** The corner (or (0, 0) for the body) a touch at screen ([x], [y]) grabs on the clock as outlined; null off it. */
    private fun grip(x: Float, y: Float): Pair<Int, Int>? {
        val f = clockFrame()?.second ?: return null
        val reach = CORNER_DP * android.content.res.Resources.getSystem().displayMetrics.density
        return listOf(-1 to -1, 1 to -1, -1 to 1, 1 to 1).firstOrNull { (cx, cy) ->
            Math.abs(x - if (cx < 0) f.l else f.r) <= reach && Math.abs(y - if (cy < 0) f.t else f.b) <= reach
        } ?: (0 to 0).takeIf { x in f.l..f.r && y in f.t..f.b }
    }

    /** Whether a touch at screen ([x], [y]) belongs to the preview: a resize or a tap on the date or clock. */
    fun grabs(x: Float, y: Float) = grip(x, y) != null || partAt(x, y) != null

    /** Lands a drag or spring back still under way on its last good layout, so Done or discard sees no rubber band. */
    fun settle() {
        back?.takeIf { it.isRunning }?.end()
        drag?.takeIf { it.dragging }?.let { write(it.mode, it.good) }
        drag = null
        outline = null
    }

    /** With Warp, the Depth rule for a clock frame, from the subject measured once per drag; without (or on AOD), anything fits. */
    private fun subjectRule(v: View, box: Frame, style: ClockStyle): (Frame) -> Boolean {
        if (!style.warp || EditorBox.aodPreview) return { true }
        val x0 = box.l.toInt()
        val tops = IntArray(((box.w + COLUMN - 1) / COLUMN).toInt()) { i ->
            DepthMask.subjectTop(v, x0 + i * COLUMN, x0 + (i + 1) * COLUMN, box.t.toInt(), box.b.toInt()) ?: Int.MAX_VALUE
        }
        val density = v.resources.displayMetrics.density
        val gap = (style.gapDp * density).toInt()
        return { f ->
            val from = ((f.l - box.l) / COLUMN).toInt().coerceIn(0, tops.size)
            val to = ((f.r - box.l + COLUMN - 1) / COLUMN).toInt().coerceIn(from, tops.size)
            val top = (from until to).minOfOrNull { tops[it] }?.takeIf { it != Int.MAX_VALUE }
            DepthWarp.clears(top, f.t.toInt(), f.h.toInt(), gap, density)
        }
    }

    private fun move(v: View, d: Drag, x: Float, y: Float) {
        val density = v.resources.displayMetrics.density
        val body = d.cx == 0
        val wanted = ClockBox.dragged(
            d.box, d.start, d.cx, d.cy, if (body && !d.sideways) 0f else x - d.x0, if (body && d.sideways) 0f else y - d.y0,
        )
        if (!d.boxed && d.inBox(wanted)) d.boxed = true
        if (!d.clear && d.fits(wanted)) d.clear = true
        d.good = ClockBox.limit(d.good, wanted, d::ok).let { g ->
            // No taller than the room it can really take (with Warp, its tallest digit's): past that is rubber band.
            val f = ClockBox.frame(d.box, g)
            val cap = (EditorBox.reach(d.box, g) - f.t) / d.box.h
            if (g.scale > cap) g.copy(scale = maxOf(cap, minOf(g.scale, MIN_SCALE))) else g
        }
        d.shown = ClockBox.rubber(d.box, d.good, wanted, RUBBER_DP * density, RUBBER_SIZE)
        write(d.mode, d.shown)
        outline = d.mode
    }

    /** Springs back from the rubber band to the last good layout. */
    private fun release(v: View, d: Drag) {
        val from = d.shown
        if (from == d.good) { outline = null; v.invalidate(); EditorBox.redrawBorder(); return }
        back = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = BACK_MS
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { write(d.mode, ClockBox.lerp(from, d.good, it.animatedValue as Float)) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { outline = null; v.invalidate(); EditorBox.redrawBorder() }
            })
            start()
        }
    }

    private fun write(mode: Mode, l: Layout) {
        StockEditor.draft.edit()
            .putFloat(Keys.layout(Keys.CLOCK_DX, mode), l.dx.coerceIn(-1f, 1f))
            .putFloat(Keys.layout(Keys.CLOCK_DY, mode), l.dy.coerceIn(-1f, 1f))
            .putFloat(Keys.layout(Keys.CLOCK_SCALE, mode), l.scale.coerceIn(0.15f, 1.25f))
            .putFloat(Keys.layout(Keys.CLOCK_WIDTH, mode), l.width.coerceIn(0.15f, 1.25f))
            .apply()
        EditorBox.redrawBorder()
    }

    private var outline: Mode? = null // while dragging: the mode whose clock gets a dashed outline

    /** The clock on screen as drawn: with Warp its digits may stop short of its frame's bottom. */
    private fun clockFrame(): Pair<Mode, Frame>? {
        val (mode, box) = EditorBox.frame() ?: return null
        val whole = ClockBox.frame(box, ClockBox.read(StockEditor.draft.all, mode))
        if (mode == Mode.AOD) return mode to whole
        // Worked out for this layout, not the last warp: that lags a change (Reset size) by a frame or more.
        return mode to (EditorBox.clock()?.let { FaceDrawHook.reach(it, whole) }?.takeIf { it < whole.h }?.let { whole.copy(b = whole.t + it) } ?: whole)
    }

    /** The part of the preview at screen ([x], [y]): the date row or the clock; null elsewhere. */
    fun partAt(x: Float, y: Float): ClockSheet.Part? {
        fun Frame.has() = x in l..r && y in t..b
        return when {
            EditorBox.date()?.has() == true -> ClockSheet.Part.DATE
            clockFrame()?.second?.has() == true -> if (ClockSheet.focus == ClockSheet.Part.AOD) ClockSheet.Part.AOD else ClockSheet.Part.CLOCK
            else -> null
        }
    }

    /**
     * On the box's border view [v]: the clock's dashed outline while dragging; with the custom clock page open, the
     * date and the clock boxed (the one whose settings show, solid) to tap, inside Nothing's border ([edge], in [v]);
     * and the clock's corners kept from the back gesture.
     */
    fun drawOn(v: View, canvas: Canvas, edge: Rect?) {
        val (mode, f) = clockFrame() ?: return
        val at = ClockLayoutHook.resting(v)
        val density = v.resources.displayMetrics.density
        fun box(fr: Frame, solid: Boolean) {
            dashed.strokeWidth = (if (solid) 2f else 1.5f) * density
            dashed.pathEffect = if (solid) null else DashPathEffect(floatArrayOf(6 * density, 4 * density), 0f)
            canvas.drawRoundRect(fr.l - at[0], fr.t - at[1], fr.r - at[0], fr.b - at[1], 12 * density, 12 * density, dashed)
        }
        // The clock may span the screen, wider than Nothing draws its border.
        val inset = 4 * density
        val left = (edge?.left ?: Int.MIN_VALUE / 2) + at[0] + inset
        val right = (edge?.right ?: Int.MAX_VALUE / 2) + at[0] - inset
        fun Frame.inside() = Frame(maxOf(l, left), t, minOf(r, right), b)
        if (outline == mode) box(f.inside(), solid = false)
        else if (ClockSheet.isOpen()) {
            EditorBox.date()?.let { box(it.inside(), ClockSheet.focus == ClockSheet.Part.DATE) }
            box(f.inside(), ClockSheet.focus != null && ClockSheet.focus != ClockSheet.Part.DATE)
        }
        val l = f.l - at[0]; val t = f.t - at[1]; val r = f.r - at[0]; val b = f.b - at[1]
        val reach = (CORNER_DP * density).toInt()
        val corners = listOf(l to t, r to t, l to b, r to b).map { (x, y) -> Rect(x.toInt() - reach, y.toInt() - reach, x.toInt() + reach, y.toInt() + reach) }
        if (corners != v.systemGestureExclusionRects) v.systemGestureExclusionRects = corners
    }
}
