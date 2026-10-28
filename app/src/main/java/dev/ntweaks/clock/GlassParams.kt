package dev.ntweaks.clock

/**
 * The liquid glass look: each digit is a glass slab with a flat face and an angled edge. The edge, [bevelPx] wide,
 * bends the wallpaper by up to [amountPx] at the outline and splits it by [dispersion]; its inner [round] share curves
 * softly into the face, which shows the wallpaper straight through. A glyph's edge is at most [share] of its own
 * stroke half-width, so thin fonts keep a face.
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float, val share: Float = 1f, val round: Float = 0.25f) {
    companion object {
        /** Distance maps are kept this deep: past the widest edge, for the inner shadow and the edge direction. */
        const val MAX_BEVEL_DP = 20f

        /**
         * Height [strength] 50 is a 6dp edge, 100 doubles it; Refraction [bend] 50 bends 4x the edge's width, 100 8x;
         * [curve] is the rounded share in percent; chromatic aberration [split] 50 is the pill's 0.5, 100 doubles it.
         * Null at height 0 or below: liquid glass is off.
         */
        fun of(strength: Int, density: Float, bend: Int = 50, curve: Int = 25, split: Int = 50): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            val bevel = 6 * density * s / 50
            return GlassParams(bevel, bevel * 8 * bend.coerceIn(0, 100) / 100, split.coerceIn(0, 100) / 100f, 0.45f * s / 50, curve.coerceIn(0, 100) / 100f)
        }
    }
}
