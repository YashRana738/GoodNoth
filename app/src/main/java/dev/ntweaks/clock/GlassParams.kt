package dev.ntweaks.clock

/**
 * The liquid glass look at a strength: a band [bevelPx] wide along each digit's outline bends the wallpaper by up
 * to [amountPx] and splits it by [dispersion]; inside the band the glass is clear. 100 doubles 50's 12dp band and
 * 20dp bend.
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float) {
    companion object {
        /** The widest band (strength 100): distance maps are kept this deep. */
        const val MAX_BEVEL_DP = 24f

        /** Null at strength 0 or below: liquid glass is off. */
        fun of(strength: Int, density: Float): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            return GlassParams(MAX_BEVEL_DP / 2 * density * s / 50, 20 * density * s / 50, 0.4f)
        }
    }
}
