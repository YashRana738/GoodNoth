package dev.ntweaks.clock

/** The lock screen editor's drag, resize and snap rules, in display pixels and clock_dx/dy fractions. */
object EditorGeometry {
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /**
     * New (clock_dx, clock_dy) after dragging the clock, now at [clock], by [dx], [dy] px from offsets
     * [curDx], [curDy]. The clock stays inside [allowed]; offsets stay within -0.5..0.5.
     */
    fun drag(dx: Float, dy: Float, clock: Area, allowed: Area, screenW: Int, screenH: Int, curDx: Float, curDy: Float): Pair<Float, Float> {
        val mx = dx.coerceIn(minOf(0f, (allowed.left - clock.left).toFloat()), maxOf(0f, (allowed.right - clock.right).toFloat()))
        val my = dy.coerceIn(minOf(0f, (allowed.top - clock.top).toFloat()), maxOf(0f, (allowed.bottom - clock.bottom).toFloat()))
        return (curDx + mx / screenW).coerceIn(-0.5f, 0.5f) to (curDy + my / screenH).coerceIn(-0.5f, 0.5f)
    }

    fun scale(cur: Float, factor: Float, min: Float = 0.5f, max: Float = 3f): Float = (cur * factor).coerceIn(min, max)

    /** [value] pulled to [target] when within [thresholdPx] ([pxPerUnit] px per unit of value); and whether it was. */
    fun snap(value: Float, target: Float, thresholdPx: Float, pxPerUnit: Float): Pair<Float, Boolean> =
        if (kotlin.math.abs(value - target) * pxPerUnit <= thresholdPx) target to true else value to false

    fun toPreview(x: Float, scale: Float) = x * scale
    fun toScreen(x: Float, scale: Float) = x / scale
}
