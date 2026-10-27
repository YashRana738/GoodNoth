package dev.ntweaks.clock

/**
 * Everything the Depth warp heights depend on. Heights are measured again only when this changes and the
 * screen is on: on AOD Nothing's subject layer is hidden or moving, so measuring there gave short digits.
 */
data class WarpKey(
    val minute: Int,
    val clockX: Int, val clockY: Int, val clockW: Int, val clockH: Int,
    val maskId: Int, val maskX: Int, val maskY: Int,
    val style: Int,
) {
    fun needsRecompute(old: WarpKey?, dozing: Boolean): Boolean = !dozing && this != old
}
