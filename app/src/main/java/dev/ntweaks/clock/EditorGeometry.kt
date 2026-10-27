package dev.ntweaks.clock

/** The lock screen editor's limit, rubber band and snap rules, in display pixels and clock_dx/dy fractions. */
object EditorGeometry {
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** iOS-style rubber band: [over] past a limit shows as less, approaching [dim] but never reaching it. */
    fun rubber(over: Float, dim: Float): Float =
        Math.signum(over) * dim * (1 - 1 / (kotlin.math.abs(over) * 0.55f / dim + 1))

    /** [wanted] if [ok], else the furthest point from [good] (which is ok) towards it that still is. */
    fun <T> edge(good: T, wanted: T, lerp: (T, T, Float) -> T, ok: (T) -> Boolean): T {
        if (ok(wanted)) return wanted
        var lo = 0f
        var hi = 1f
        repeat(12) { val mid = (lo + hi) / 2; if (ok(lerp(good, wanted, mid))) lo = mid else hi = mid }
        return lerp(good, wanted, lo)
    }

    /** [value] pulled to [target] when within [thresholdPx] ([pxPerUnit] px per unit of value); and whether it was. */
    fun snap(value: Float, target: Float, thresholdPx: Float, pxPerUnit: Float): Pair<Float, Boolean> =
        if (kotlin.math.abs(value - target) * pxPerUnit <= thresholdPx) target to true else value to false

    fun toPreview(x: Float, scale: Float) = x * scale
    fun toScreen(x: Float, scale: Float) = x / scale
}
