package dev.ntweaks.clock

import kotlin.math.abs
import kotlin.math.atan2

/** Where the glass clock's light comes from, in screen degrees (0 = right, -90 = up), from the gravity sensor. */
object TiltMath {
    /** An upright phone, and the editor's fixed light: the top left, as KernelSU's bubble is lit. */
    const val EDITOR = -135f

    /**
     * The light angle for gravity [gx], [gy], [gz] (sensor axes: y up, z out of the screen): both rolling left/right
     * ([gx]) and pitching forward/back ([gy] - [gz]) sweep the light around the clock, turned -45° like the bubble's.
     */
    fun angle(gx: Float, gy: Float, gz: Float = 0f): Float =
        norm(Math.toDegrees(atan2(-(gy - gz), gx).toDouble()).toFloat() - 45f)

    /** [prev] moved [k] of the way to [next], the short way round. */
    fun lowPass(prev: Float, next: Float, k: Float = 0.2f): Float = norm(prev + k * norm(next - prev))

    /** Whether the light moved at least [step] degrees from where it was last drawn. */
    fun stepped(drawn: Float, now: Float, step: Float = 2f): Boolean = abs(norm(now - drawn)) >= step

    private fun norm(a: Float): Float = ((a + 180f) % 360f + 360f) % 360f - 180f
}
