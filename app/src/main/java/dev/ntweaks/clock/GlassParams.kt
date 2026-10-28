package dev.ntweaks.clock

/**
 * The liquid glass look at a strength: each digit is a glass slab with a flat face and rounded edges. The edge,
 * [bevelPx] wide, bends the wallpaper by up to [amountPx] at the outline and splits it by [dispersion]; the face shows
 * it straight through. 50 is KernelSU's moving pill (10dp edge, 14dp bend, 0.5 split); 100 doubles the edge and bend.
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float) {
    companion object {
        /** The widest edge (strength 100): distance maps are kept this deep. */
        const val MAX_BEVEL_DP = 20f

        /** Null at strength 0 or below: liquid glass is off. */
        fun of(strength: Int, density: Float): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            return GlassParams(MAX_BEVEL_DP / 2 * density * s / 50, 14 * density * s / 50, 0.5f)
        }
    }
}
