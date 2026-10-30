package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.DepthWarp
import dev.ntweaks.clock.DigitAnim
import dev.ntweaks.clock.Ink
import java.util.Calendar

/**
 * Adaptive clock: HH:mm where each digit stretches down until it meets the wallpaper subject, so the time wraps
 * around it. Spacing is the font's own (one horizontal scale for the whole time); only heights vary. Heights
 * come from [warp], measured off the draw path; on AOD they morph to the plain full height.
 */
private const val EASE_MS = 220L

class DepthRenderer(private val typeface: Typeface, private val style: ClockStyle, private val density: Float) : FaceRenderer {
    // Qualified: inside apply, a bare `typeface` is the Paint's own (null), and the clock fell back to the system font.
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = this@DepthRenderer.typeface; textSize = 100f }
    private val varPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = this@DepthRenderer.typeface; textSize = 100f }
    private var appliedWeight = -1f
    var currentWeight: Float = style.weight.toFloat()
    private val bounds = Rect()
    private val path = android.graphics.Path()
    private val rectF = android.graphics.RectF()
    private var warped: IntArray? = null   // per digit slot (4), from the last warp()
    private var before: IntArray? = null   // the heights before that, for digits animating across a minute change
    private var easeFrom: IntArray? = null // a re-measure within the minute glides from these
    private var easeStart = 0L

    override fun text(s: FaceState) =
        DepthWarp.timeText(s.now.get(Calendar.HOUR_OF_DAY), s.now.get(Calendar.MINUTE), s.is24)

    /** The tallest digit from the last [warp], or null before one. */
    fun tallest(): Int? = warped?.max()

    /** The last measured heights, to share. */
    fun measured(): IntArray? = warped?.copyOf()

    /** Measures each digit's warped height for [time] in a [w] x [h] clock; [subjectTop] is view-local. */
    fun warp(w: Int, h: Int, time: String, ease: Boolean, subjectTop: (x0: Int, x1: Int) -> Int?) =
        adopt(heights(w, h, time, subjectTop), ease)

    /** Takes heights measured elsewhere (the other clock slot); with [ease], from the ones shown now over [EASE_MS]. */
    fun adopt(heights: IntArray, ease: Boolean) {
        if (heights.contentEquals(warped)) return
        easeFrom = if (ease) warped?.let { shownHeights() } else null
        easeStart = android.view.animation.AnimationUtils.currentAnimationTimeMillis()
        before = warped
        warped = heights
    }

    /** Whether heights are still gliding to the last measure: keep drawing. */
    fun easing() = easeFrom != null && android.view.animation.AnimationUtils.currentAnimationTimeMillis() - easeStart < EASE_MS

    private fun shownHeights(): IntArray? {
        val to = warped ?: return null
        val from = easeFrom ?: return to
        val t = ((android.view.animation.AnimationUtils.currentAnimationTimeMillis() - easeStart).toFloat() / EASE_MS).coerceIn(0f, 1f)
        if (t >= 1f) { easeFrom = null; return to }
        val e = ClockStyle.sCurve(t)
        return IntArray(to.size) { (from[it] + (to[it] - from[it]) * e).toInt() }
    }

    /** Each digit's warped height for [time] in a [w] x [h] clock, without keeping it. */
    fun heights(w: Int, h: Int, time: String, subjectTop: (x0: Int, x1: Int) -> Int?): IntArray {
        val (xs, fit) = layout(w, time)
        val minH = DepthWarp.minHeight(h, density)
        val gap = (style.gapDp * density).toInt()
        return IntArray(4) { slot ->
            val i = slotIndex(slot)
            val x0 = xs[i].toInt(); val x1 = (xs[i] + paint.measureText(time, i, i + 1) * fit).toInt()
            if (style.warp) DepthWarp.digitHeight(subjectTop(x0, x1), 0, minH, h, gap) else h
        }
    }

    /** The blurred wallpaper behind the clock in its own coordinates, seen through see-through digits; set before each draw. */
    var backdrop: android.graphics.Shader? = null
    private val glassPaint = android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN) }

    /** Liquid glass digits, or null for plain or frosted ones; set before each draw. */
    var glass: GlassInput? = null
    private var glassNode: android.graphics.RenderNode? = null
    private var blurNode: android.graphics.RenderNode? = null
    private var movingNode: android.graphics.RenderNode? = null // the changing digits' glass, under the blur
    private val clipPaint = android.graphics.Paint().apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) }
    private val fadePaint = android.graphics.Paint()
    private val depth by lazy { GlyphDepth(typeface, density) }
    private val ridges = FloatArray(GlassShader.SLOTS)  // each character's stroke half-width, left to right
    private val splits = FloatArray(GlassShader.SLOTS - 1) // where each character's slot ends

    override fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink) {
        glass?.takeIf { GlassPath.usable(canvas.isHardwareAccelerated, it) }?.let { return drawLiquid(canvas, w, h, s, ink, it) }
        val glass = backdrop
        if (glass == null) return drawDigits(canvas, w, h, s, ink)
        // Frosted: the digits (any transform) are a mask the blurred wallpaper fills, lined up with the wallpaper
        // behind; the see-through colour goes over it.
        val layer = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), null)
        drawDigits(canvas, w, h, s, Ink.Solid(-1))
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), glassPaint.apply { shader = glass })
        drawDigits(canvas, w, h, s, ink)
        canvas.restoreToCount(layer)
    }

    /**
     * The digits' depth goes into a node whose effect turns it into glass over [g]'s wallpaper; the digits drawn
     * again with DST_IN clip it to the font's exact outline. Plain digits sit underneath while the glass fades in from AOD.
     * The blur animation can't smear glass (overlapping faint depths make false edges that warp the wallpaper): the
     * changing digits' glass goes through a real blur on a node of its own instead. Each glass node is drawn once a
     * frame: drawn in two places, the renderer dropped one (the clock flickered).
     */
    private fun drawLiquid(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink, g: GlassInput) {
        val fade = g.fade.coerceIn(0f, 1f)
        if (fade < 1f) {
            val aodLayer = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), fadePaint.apply { alpha = ((1f - fade) * 255).toInt() })
            drawDigits(canvas, w, h, s, ink)
            canvas.restoreToCount(aodLayer)
        }
        val node = glassNode ?: android.graphics.RenderNode("ntweaks-glass").also { glassNode = it }
        node.setPosition(0, 0, w, h)
        val rc = node.beginRecording(w, h)
        ridges.fill(0f); splits.fill(Float.MAX_VALUE)
        drawDigits(rc, w, h, s, Ink.Solid(-1), depth)
        node.endRecording()
        node.setRenderEffect(GlassShader.effect(g, depth.maxPx, density, ridges, splits))
        val layer = canvas.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), fadePaint.apply { alpha = (fade * 255).toInt() })
        val time = text(s)
        val prev = s.prev?.takeIf { it.length == time.length }
        val blurring = s.anim == "blur" && s.progress < 1f && prev != null && time.indices.any { prev[it] != time[it] }
        fun clipped(c: Canvas, glass: android.graphics.RenderNode, moving: Boolean) {
            c.drawRenderNode(glass)
            val clip = c.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), clipPaint)
            drawDigits(c, w, h, s, Ink.Solid(-1), keep = { !blurring || it == moving })
            c.restoreToCount(clip)
        }
        clipped(canvas, node, moving = false)
        if (blurring) {
            val r = DigitAnim.blur(s.progress).radius * w * 0.94f / time.length // as wide as the smear
            val b = blurNode ?: android.graphics.RenderNode("ntweaks-glass-blur").also { blurNode = it }
            b.setPosition(0, 0, w, h)
            val mv = movingNode ?: android.graphics.RenderNode("ntweaks-glass-moving").also { movingNode = it }
            mv.setPosition(0, 0, w, h)
            drawDigits(mv.beginRecording(w, h), w, h, s, Ink.Solid(-1), depth, keep = { it })
            mv.endRecording()
            mv.setRenderEffect(GlassShader.effect(g, depth.maxPx, density, ridges, splits))
            clipped(b.beginRecording(w, h), mv, moving = true)
            b.endRecording()
            b.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(maxOf(r, 0.5f), maxOf(r / 4, 0.5f), android.graphics.Shader.TileMode.DECAL))
            canvas.drawRenderNode(b)
        }
        canvas.restoreToCount(layer)
    }

    /**
     * The digits in [ink], or with [glass] their depth maps in the same places, sizes and animation steps. With [keep]
     * (the glass's clip), only the characters it keeps by whether they're changing; glass never smears.
     */
    private fun drawDigits(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink, glass: GlyphDepth? = null, keep: ((moving: Boolean) -> Boolean)? = null) {
        if (kotlin.math.abs(currentWeight - appliedWeight) > 0.05f) {
            appliedWeight = currentWeight
            varPaint.setFontVariationSettings("'wght' $currentWeight")
        }
        val time = text(s)
        InkPaint.fill(paint, ink, w, h)
        InkPaint.fill(varPaint, ink, w, h)
        val (xs, fit) = layout(w, time)
        val now = shownHeights()
        val old = before ?: now
        val prev = s.prev?.takeIf { it.length == time.length }
        val dozeS = ClockStyle.sCurve(s.doze)
        fun heightOf(slot: Int, from: IntArray?): Float {
            val raw = (from?.get(slot) ?: h).toFloat()
            val maxFrom = (from?.max() ?: h).coerceAtLeast(1)
            val wH = if (h < maxFrom) raw * h / maxFrom else raw.coerceAtMost(h.toFloat())
            return DepthWarp.morphHeight(wH, h.toFloat(), dozeS)
        }

        val heights = FloatArray(time.length)
        var slot = 0
        time.forEachIndexed { i, ch ->
            if (ch == ':') return@forEachIndexed
            val target = heightOf(slot, now)
            heights[i] = if (prev != null && prev[i] != ch && s.progress < 1f) {
                heightOf(slot, old) + (target - heightOf(slot, old)) * s.progress
            } else target
            slot++
        }

        time.forEachIndexed { i, ch ->
            val adv = paint.measureText(time, i, i + 1) * fit
            if (glass != null && i < splits.size) splits[i] = xs[i] + adv
            if (keep != null && !keep(prev != null && prev[i] != ch && s.progress < 1f)) return@forEachIndexed
            if (ch == ':') {
                val ref = minOf(heights[i - 1], heights[i + 1]) // scaled to the shorter neighbour
                val wRatio = (0.55f + 0.45f * (currentWeight / style.weight.coerceAtLeast(100))).coerceIn(0.45f, 1.25f)
                val r = adv * 0.22f * (if (glass != null) 1f else wRatio)
                for (y in floatArrayOf(ref * 0.32f, ref * 0.68f)) {
                    if (glass != null) glass.dot(canvas, xs[i] + adv / 2, y, r) else canvas.drawCircle(xs[i] + adv / 2, y, r, varPaint)
                }
                if (glass != null && i < GlassShader.SLOTS) ridges[i] = r
                return@forEachIndexed
            }
            DigitPainter.animate(canvas, paint, s.anim, s.progress, prev?.get(i) ?: ch, ch, xs[i], xs[i] + adv, h.toFloat(), smear = glass == null && keep == null) { c, dy, a ->
                if (glass != null) {
                    paint.getTextBounds(c.toString(), 0, 1, bounds)
                    val gw = bounds.width() * fit
                    val ridge = glass.digit(canvas, c, xs[i] + (adv - gw) / 2, dy, gw, heights[i], a, reuse = s.doze > 0f)
                    if (i < GlassShader.SLOTS) ridges[i] = maxOf(ridges[i], ridge)
                } else digit(canvas, c, xs[i], adv, heights[i], dy, a, fit)
            }
        }
    }

    /** Left x of each character and the horizontal scale that fits the time in 94% of [w]. */
    private fun layout(w: Int, time: String): Pair<FloatArray, Float> {
        val natural = paint.measureText(time)
        val fit = w * 0.94f / natural
        val xs = FloatArray(time.length)
        var x = (w - natural * fit) / 2
        for (i in time.indices) { xs[i] = x; x += paint.measureText(time, i, i + 1) * fit }
        return xs to fit
    }

    private fun slotIndex(slot: Int) = if (slot < 2) slot else slot + 1 // skip the colon

    private fun digit(canvas: Canvas, ch: Char, x: Float, adv: Float, height: Float, dy: Float, alpha: Float, fit: Float) {
        val str = ch.toString()
        paint.getTextPath(str, 0, 1, 0f, 0f, path)
        path.computeBounds(rectF, true)
        val baseTop = rectF.top
        val baseH = rectF.height().coerceAtLeast(1f)
        varPaint.getTextPath(str, 0, 1, 0f, 0f, path)
        path.computeBounds(rectF, true)
        val varLeft = rectF.left
        val varW = rectF.width()
        val base = varPaint.alpha
        varPaint.alpha = (base * alpha).toInt()
        canvas.save()
        canvas.translate(x + (adv - varW * fit) * 0.5f, dy)
        canvas.scale(fit, height / baseH)
        canvas.drawText(str, -varLeft, -baseTop, varPaint)
        canvas.restore()
        varPaint.alpha = base
    }
}
