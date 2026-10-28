package dev.ntweaks.clock

/**
 * The liquid glass look at a strength: 50 is KernelSU's pressed bar bubble (10dp bevel, 14dp refraction, 0.5
 * dispersion), 100 doubles bevel and refraction. The clock's ink tints the glass at [tintAlpha].
 */
data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float, val tintAlpha: Float) {
    companion object {
        /** Null at strength 0 or below: liquid glass is off. */
        fun of(strength: Int, density: Float): GlassParams? {
            val s = strength.coerceAtMost(100)
            if (s <= 0) return null
            return GlassParams(10 * density * s / 50, 14 * density * s / 50, 0.5f, 0.15f)
        }
    }
}
