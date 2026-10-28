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
        return Layout(
            dx = f(Keys.CLOCK_DX, -1f..1f, 0f),
            dy = f(Keys.CLOCK_DY, -1f..1f, 0f),
            scale = f(Keys.CLOCK_SCALE, 0.15f..1.25f, 1f),
            width = f(Keys.CLOCK_WIDTH, 0.15f..1.25f, 1f),
        )
    }

    fun frame(box: Frame, l: Layout): Frame {
        val w = box.w * l.width
        val h = box.h * l.scale
        val left = box.l + (box.w - w) / 2 + l.dx * box.w
        val top = box.t + l.dy * box.h
        return Frame(left, top, left + w, top + h)
    }

    /** [clearance] is the Depth subject rule for a clock at that frame (DepthWarp.clearance). */
    fun valid(box: Frame, l: Layout, clearance: (Frame) -> Float): Boolean {
        if (l.scale !in 0.3f..1f || l.width !in 0.3f..1f) return false
        val f = frame(box, l)
        val cx = (f.l + f.r) / 2
        return f.l >= box.l - 1 && f.r <= box.r + 1 && f.t >= box.t - 1 && f.b <= box.b + 1 &&
            cx in box.l + box.w / 4..box.r - box.w / 4 &&
            clearance(f) >= DepthWarp.MIN_FRACTION
    }

    /**
     * The bottom of [mode]'s box starting at [top]. SMALL is Nothing's clock slot, STATIC the area its clock and widgets
     * take (the same for the Big and small clock sizes), DYNAMIC down to just above the fingerprint icon at [fodTop]
     * (half the screen without one).
     */
    fun bottom(mode: Mode, top: Float, density: Float, screenH: Int, fodTop: Float? = null) = when (mode) {
        Mode.SMALL -> top + SLOT_DP * density
        Mode.STATIC -> top + STOCK_AREA_DP * density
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
    private const val FOD_GAP_DP = 16
}
