package dev.ntweaks.clock

/** One frame of the blur animation: how far the digit smears sideways, as a fraction of its width, and each digit's alpha. */
data class BlurStep(val radius: Float, val oldAlpha: Float, val newAlpha: Float)

/** Minute-change animation for NTweaks' faces: which digits move, and how far along they are. */
object DigitAnim {
    const val DURATION_MS = 450L

    /** Indices of [new]'s characters that differ from [old]; every digit when there's nothing to compare. */
    fun changed(old: String?, new: String): Set<Int> =
        new.indices.filter { new[it] != ':' && (old == null || old.length != new.length || old[it] != new[it]) }.toSet()

    /**
     * The old digit blurs, the two swap while blurred, the new one sharpens. Neither fades out on its own: the new
     * digit is fully in before the old one starts to go, so the slot is never empty.
     */
    fun blur(progress: Float): BlurStep {
        val p = progress.coerceIn(0f, 1f)
        return BlurStep(
            radius = BLUR_MAX * (1 - Math.abs(p - 0.5f) * 2),
            oldAlpha = (1 - (p - 0.5f) / SWAP).coerceIn(0f, 1f),
            newAlpha = ((p - (0.5f - SWAP)) / SWAP).coerceIn(0f, 1f),
        )
    }

    /** For a digit that can't be smeared (liquid glass): whether the new one shows yet, from where the blur is widest. */
    fun blurShowsNew(progress: Float) = progress >= 0.5f

    private const val BLUR_MAX = 0.1f
    private const val SWAP = 0.15f // each digit's fade, either side of the midpoint

    /** 0..1 progress [elapsedMs] into the animation, decelerating; finished at once when dozing or [anim] is none. */
    fun progress(elapsedMs: Long, dozing: Boolean, anim: String): Float {
        if (dozing || anim == "none") return 1f
        val t = (elapsedMs.toFloat() / DURATION_MS).coerceIn(0f, 1f)
        return 1 - (1 - t) * (1 - t)
    }
}
