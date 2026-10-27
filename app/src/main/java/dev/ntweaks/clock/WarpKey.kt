package dev.ntweaks.clock

/**
 * Everything the Depth warp heights depend on. Heights are measured again only when this changes and the
 * clock is fully awake: on AOD, and until Nothing's wake animation ends ([doze] back to 0), the clock sits at
 * its lower AOD position, so measuring there gave short digits.
 */
data class WarpKey(
    val minute: Int,
    val clockX: Int, val clockY: Int, val clockW: Int, val clockH: Int,
    val maskId: Int, val maskX: Int, val maskY: Int,
    val style: Int,
) {
    fun needsRecompute(old: WarpKey?, dozing: Boolean, doze: Float): Boolean = !dozing && doze <= 0f && this != old

    /** The clock is now at ([x], [y]), not where it was warped. Moving it (wake, unlock) doesn't redraw it. */
    fun movedTo(x: Int, y: Int) = x != clockX || y != clockY

    companion object {
        /** Where a clock at [screen] rests once its own slide ([translation]; Nothing animates wake with it) ends. */
        fun resting(screen: Int, translation: Float) = screen - Math.round(translation)
    }
}
