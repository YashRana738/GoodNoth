package dev.ntweaks.clock

import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockSettings.Mode

data class Frame(val l: Float, val t: Float, val r: Float, val b: Float) {
    val w get() = r - l
    val h get() = b - t
}

/** The custom clock inside its mode's box, from under the date row; each mode keeps its own [Layout]. */
object ClockBox {
    /** Size as fractions of the box; dx moves the centre by a fraction of the box width, dy the top by a fraction of its height. */
    data class Layout(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f, val width: Float = 1f)

    /** Wider than [valid] allows, so a layout caught mid rubber band still reads back. */
    fun read(all: Map<String, *>, mode: Mode): Layout {
        fun f(key: String, range: ClosedFloatingPointRange<Float>, def: Float) =
            (all[Keys.layout(key, mode)] as? Float)?.takeIf { it in range } ?: def
        val defScale = if (mode == Mode.AOD) AOD_DEFAULT_SCALE else 1f
        return Layout(
            dx = f(Keys.CLOCK_DX, -1f..1f, 0f),
            dy = f(Keys.CLOCK_DY, -1f..1f, 0f),
            scale = f(Keys.CLOCK_SCALE, 0.15f..1.25f, defScale),
            width = f(Keys.CLOCK_WIDTH, 0.15f..1.25f, 1f),
        )
    }

    /** How far every mode's box is moved, in dp: [y] down from the date (negative: up into its row), [x] right (negative: left). */
    data class Offset(val x: Int = 0, val y: Int = STOCK_TOP_DP)

    fun offset(all: Map<String, *>) = Offset(
        x = int(all, Keys.CLOCK_OFFSET_X, -OFFSET_X_MAX, OFFSET_X_MAX, 0),
        y = int(all, Keys.CLOCK_OFFSET_Y, OFFSET_Y_MIN, OFFSET_MAX, STOCK_TOP_DP),
    )

    /**
     * [box] moved by [o], its size kept so the clock moves rather than shrinks; sideways only as far as the clock at
     * [l] stays inside the unmoved box, so it never leaves the screen.
     */
    fun moved(box: Frame, o: Offset, density: Float, l: Layout): Frame {
        val f = frame(box, l)
        val dx = (o.x * density).coerceIn(minOf(0f, box.l - f.l), maxOf(0f, box.r - f.r))
        val dy = o.y * density
        return Frame(box.l + dx, box.t + dy, box.r + dx, box.b + dy)
    }

    /** Small: how far under the clock's bottom Nothing's widgets sit, in dp, never below where Nothing puts them. */
    fun widgetGap(all: Map<String, *>) = int(all, Keys.CLOCK_WIDGET_GAP, 0, OFFSET_MAX, WIDGET_GAP_DP)

    private fun int(all: Map<String, *>, k: String, lo: Int, hi: Int, def: Int) = (all[k] as? Number)?.toInt()?.coerceIn(lo, hi) ?: def

    // ponytail: measured on the Phone 2, where NSEGMENTS' and the serif face's digits start ~55 px below the date
    const val STOCK_TOP_DP = 21
    const val OFFSET_Y_MIN = -24
    const val OFFSET_MAX = 64
    const val OFFSET_X_MAX = 100
    const val WIDGET_GAP_DP = 12

    fun frame(box: Frame, l: Layout): Frame {
        val w = box.w * l.width
        val h = box.h * l.scale
        val left = box.l + (box.w - w) / 2 + l.dx * box.w
        val top = box.t + l.dy * box.h
        return Frame(left, top, left + w, top + h)
    }

    /** [frame] strictly clamped inside [box] so the clock never goes out of screen boundaries. */
    fun clampedFrame(box: Frame, l: Layout): Frame {
        val w = (box.w * l.width.coerceIn(0.3f, 1f)).coerceIn(0f, box.w)
        val h = (box.h * l.scale.coerceIn(0.3f, 1f)).coerceIn(0f, box.h)
        val left = (box.l + (box.w - w) / 2f + l.dx * box.w).coerceIn(box.l, maxOf(box.l, box.r - w))
        val top = (box.t + l.dy * box.h).coerceIn(box.t, maxOf(box.t, box.b - h))
        return Frame(left, top, left + w, top + h)
    }

    /** [fits] is the Depth subject rule for a clock at that frame (DepthWarp.clears). */
    fun valid(box: Frame, l: Layout, fits: (Frame) -> Boolean = { true }): Boolean {
        if (l.scale !in 0.3f..1f || l.width !in 0.3f..1f) return false
        val f = frame(box, l)
        val cx = (f.l + f.r) / 2
        return f.l >= box.l - 1 && f.r <= box.r + 1 && f.t >= box.t - 1 && f.b <= box.b + 1 &&
            cx in box.l + box.w / 4..box.r - box.w / 4 &&
            fits(f)
    }

    fun lerp(a: Layout, b: Layout, t: Float) =
        Layout(a.dx + (b.dx - a.dx) * t, a.dy + (b.dy - a.dy) * t, a.scale + (b.scale - a.scale) * t, a.width + (b.width - a.width) * t)

    /**
     * [l] dragged by ([dx], [dy]) px in [box]: from its body (cx 0) it grows or shrinks down from its anchored top and,
     * sideways, wider or narrower about its centre (one side follows the finger); from corner ([cx], [cy]) (-1 left/top, 1 right/bottom) the width changes about the centre and the height from
     * the opposite edge, so a top corner moves the top.
     */
    fun dragged(box: Frame, l: Layout, cx: Int, cy: Int, dx: Float, dy: Float): Layout =
        if (cx == 0) l.copy(width = l.width + 2 * dx / box.w, scale = l.scale + dy / box.h)
        else l.copy(width = l.width + 2 * cx * dx / box.w, scale = l.scale + cy * dy / box.h, dy = if (cy < 0) l.dy + dy / box.h else l.dy)

    /** As far from [good] towards [wanted] as [ok] allows, horizontally then vertically, so a drag slides along an edge. */
    fun limit(good: Layout, wanted: Layout, ok: (Layout) -> Boolean): Layout {
        val x = EditorGeometry.edge(good, good.copy(dx = wanted.dx, width = wanted.width), ::lerp, ok)
        return EditorGeometry.edge(x, x.copy(dy = wanted.dy, scale = wanted.scale), ::lerp, ok)
    }

    /** [good] plus the rubber-banded rest of the way to [wanted]: [offsetPx] for moves, [size] for scale and width. */
    fun rubber(box: Frame, good: Layout, wanted: Layout, offsetPx: Float, size: Float) = Layout(
        dx = good.dx + EditorGeometry.rubber((wanted.dx - good.dx) * box.w, offsetPx) / box.w,
        dy = good.dy + EditorGeometry.rubber((wanted.dy - good.dy) * box.h, offsetPx) / box.h,
        scale = good.scale + EditorGeometry.rubber(wanted.scale - good.scale, size),
        width = good.width + EditorGeometry.rubber(wanted.width - good.width, size),
    )

    /**
     * The bottom of [mode]'s box starting at [top]. SMALL is Nothing's clock slot, STATIC the area its clock and widgets
     * take (the same for the Big and small clock sizes), DYNAMIC down to just above the fingerprint icon at [fodTop]
     * (half the screen without one).
     */
    fun bottom(mode: Mode, top: Float, density: Float, screenH: Int, fodTop: Float? = null) = when (mode) {
        Mode.SMALL -> top + SLOT_DP * density
        Mode.STATIC, Mode.AOD -> top + STOCK_AREA_DP * density
        Mode.DYNAMIC -> fodTop?.let { it - FOD_GAP_DP * density } ?: (screenH * 0.5f)
    }

    /** [a] moved [t] of the way to [b]. */
    fun lerp(a: Frame, b: Frame, t: Float) =
        Frame(a.l + (b.l - a.l) * t, a.t + (b.t - a.t) * t, a.r + (b.r - a.r) * t, a.b + (b.b - a.b) * t)

    /**
     * Dynamic: the clock at [f] gives up only the room [notifications] (their full height) lack above [limit], from its
     * bottom only (its top and width stay), and never shrinks below [floor] tall.
     */
    fun collapse(f: Frame, limit: Float, notifications: Float, gap: Float, floor: Float): Frame {
        if (notifications <= 0f) return f
        return f.copy(b = (limit - notifications - gap).coerceIn(minOf(f.t + floor, f.b), f.b))
    }

    // ponytail: measured on the Phone 2 (default face slot 145dp, widgets 187dp), read Nothing's sizes if other devices differ
    const val SLOT_DP = 145
    private const val STOCK_AREA_DP = 333

    /** AOD by default: as tall as Nothing's own clock slot, so the clock shrinks to it rather than growing. */
    const val AOD_DEFAULT_SCALE = SLOT_DP.toFloat() / STOCK_AREA_DP
    private const val FOD_GAP_DP = 16
}
