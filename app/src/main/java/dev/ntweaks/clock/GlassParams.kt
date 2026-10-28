package dev.ntweaks.clock

/**
 * The liquid glass look at a strength: each digit is a glass slab with a flat face and rounded edges. The edge,
 * [bevelPx] wide, bends the wallpaper by up to [amountPx] at the outline and splits it by [dispersion]; the face shows
 * it straight through. A glyph's edge is at most [share] of its own stroke half-width, so thin fonts keep a face. 50 is a 6dp edge, sharp at the outline and curving into the face, bending 3x its width as iOS does, with the pill's 0.5 split; 100 doubles the edge and bend.
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float, val share: Float = 1f) {
    companion object {
        /** Distance maps are kept this deep: past the widest edge, for the inner shadow and the edge direction. */
        const val MAX_BEVEL_DP = 20f

        /** The wallpaper blur (Backdrop scale 0..100) seen through glass at [frost] 0..100: always slightly, so the face reads as a pane. */
        fun blur(frost: Int) = 5 + frost.coerceIn(0, 100) * 95 / 100

        /** Null at strength 0 or below: liquid glass is off. */
        fun of(strength: Int, density: Float): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            return GlassParams(6 * density * s / 50, 18 * density * s / 50, 0.5f, 0.45f * s / 50)
        }
    }
}
