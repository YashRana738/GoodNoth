package dev.ntweaks.clock

import dev.ntweaks.Keys

data class Frame(val l: Float, val t: Float, val r: Float, val b: Float) {
    val w get() = r - l
    val h get() = b - t
}

/** The custom clock inside the expanded box: the area Nothing's clock and widgets take in stock, from under the date row. */
object ClockBox {
    /** Size as fractions of the box; dx moves the centre by a fraction of the box width, dy the top by a fraction of its height. */
    data class Layout(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f, val width: Float = 1f)

    /** Wider than [valid] allows, so a layout caught mid rubber band still reads back. */
    fun read(all: Map<String, *>): Layout {
        fun f(key: String, range: ClosedFloatingPointRange<Float>, def: Float) = (all[key] as? Float)?.takeIf { it in range } ?: def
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

    /** The box's bottom for a box starting at [top]; the same for Nothing's Big and small clock sizes. */
    fun bottom(top: Float, density: Float) = top + STOCK_AREA_DP * density

    // ponytail: measured on the Phone 2 (default face slot 145dp + widgets 187dp), read Nothing's sizes if other devices differ
    private const val STOCK_AREA_DP = 333
}
