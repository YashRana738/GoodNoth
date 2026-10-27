package dev.ntweaks.clock

/** Minute-change animation for NTweaks' faces: which digits move, and how far along they are. */
object DigitAnim {
    const val DURATION_MS = 450L

    /** Indices of [new]'s characters that differ from [old]; every digit when there's nothing to compare. */
    fun changed(old: String?, new: String): Set<Int> =
        new.indices.filter { new[it] != ':' && (old == null || old.length != new.length || old[it] != new[it]) }.toSet()

    /** 0..1 progress [elapsedMs] into the animation, decelerating; finished at once when dozing or [anim] is none. */
    fun progress(elapsedMs: Long, dozing: Boolean, anim: String): Float {
        if (dozing || anim == "none") return 1f
        val t = (elapsedMs.toFloat() / DURATION_MS).coerceIn(0f, 1f)
        return 1 - (1 - t) * (1 - t)
    }
}
