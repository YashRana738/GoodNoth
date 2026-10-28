package dev.ntweaks.clock

/**
 * The liquid glass look at a strength: each digit is a glass slab with a flat face and rounded edges. The edge,
 * [bevelPx] wide, bends the wallpaper by up to [amountPx] at the outline and splits it by [dispersion]; the face shows
 * it straight through. A glyph's edge is at most [share] of its own stroke half-width, so thin fonts keep a face. 50 is a 6dp angled edge softly rounding into the face, bending 2.5x its width, with the pill's 0.5 split; 100 doubles the edge and bend.
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float, val share: Float = 1f) {
    companion object {
        /** Distance maps are kept this deep: past the widest edge, for the inner shadow and the edge direction. */
        const val MAX_BEVEL_DP = 20f

        /** Null at strength 0 or below: liquid glass is off. */
        fun of(strength: Int, density: Float): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            return GlassParams(6 * density * s / 50, 15 * density * s / 50, 0.5f, 0.45f * s / 50)
        }
    }
}
