package dev.ntweaks.clock

/** The lock screen editor's drag, resize and snap rules, in display pixels and clock_dx/dy fractions. */
object EditorGeometry {
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /**
     * New (clock_dx, clock_dy) after dragging the clock, now at [clock], by [dx], [dy] px from offsets
     * [curDx], [curDy]. The clock's top and bottom stay inside [allowed]; its centre stays in the middle half of
     * [allowed] (faces are full-width views, so their edges can't be the limit). Offsets stay within -0.5..0.5.
     */
    fun drag(dx: Float, dy: Float, clock: Area, allowed: Area, screenW: Int, screenH: Int, curDx: Float, curDy: Float): Pair<Float, Float> {
        val cx = (clock.left + clock.right) / 2f
        val quarter = (allowed.right - allowed.left) / 4f
        val mx = dx.coerceIn(minOf(0f, allowed.left + quarter - cx), maxOf(0f, allowed.right - quarter - cx))
        val my = dy.coerceIn(minOf(0f, (allowed.top - clock.top).toFloat()), maxOf(0f, (allowed.bottom - clock.bottom).toFloat()))
        return (curDx + mx / screenW).coerceIn(-0.5f, 0.5f) to (curDy + my / screenH).coerceIn(-0.5f, 0.5f)
    }

    fun scale(cur: Float, factor: Float, min: Float = 0.5f, max: Float = 3f): Float = (cur * factor).coerceIn(min, max)

    /** The largest scale (at least 1, at most [cap]) that keeps a clock [height] px tall at 1x, top at [top], above [allowedBottom]. */
    fun maxScale(top: Int, height: Int, allowedBottom: Int, cap: Float): Float =
        ((allowedBottom - top) / height.coerceAtLeast(1).toFloat()).coerceIn(1f, cap)

    /** [value] pulled to [target] when within [thresholdPx] ([pxPerUnit] px per unit of value); and whether it was. */
    fun snap(value: Float, target: Float, thresholdPx: Float, pxPerUnit: Float): Pair<Float, Boolean> =
        if (kotlin.math.abs(value - target) * pxPerUnit <= thresholdPx) target to true else value to false

    fun toPreview(x: Float, scale: Float) = x * scale
    fun toScreen(x: Float, scale: Float) = x / scale
}
