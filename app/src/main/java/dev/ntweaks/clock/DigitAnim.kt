package dev.ntweaks.clock

/** One frame of the blur animation: which digit shows, its blur radius as a fraction of its height, its alpha. */
data class BlurStep(val showNew: Boolean, val radius: Float, val alpha: Float)

/** Minute-change animation for NTweaks' faces: which digits move, and how far along they are. */
object DigitAnim {
    const val DURATION_MS = 450L

    /** Indices of [new]'s characters that differ from [old]; every digit when there's nothing to compare. */
    fun changed(old: String?, new: String): Set<Int> =
        new.indices.filter { new[it] != ':' && (old == null || old.length != new.length || old[it] != new[it]) }.toSet()

    /** iOS-style: the old digit blurs out and fades over the first half, the new one blurs back in over the second. */
    fun blur(progress: Float): BlurStep =
        if (progress < 0.5f) (progress / 0.5f).let { BlurStep(false, BLUR_MAX * it, 1 - it) }
        else ((progress - 0.5f) / 0.5f).let { BlurStep(true, BLUR_MAX * (1 - it), it) }

    private const val BLUR_MAX = 0.35f

    /** 0..1 progress [elapsedMs] into the animation, decelerating; finished at once when dozing or [anim] is none. */
    fun progress(elapsedMs: Long, dozing: Boolean, anim: String): Float {
        if (dozing || anim == "none") return 1f
        val t = (elapsedMs.toFloat() / DURATION_MS).coerceIn(0f, 1f)
        return 1 - (1 - t) * (1 - t)
    }
}
