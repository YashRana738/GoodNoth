package dev.ntweaks.clock

/** Adaptive-clock layout: each digit stretches down until it meets the wallpaper subject. */
object DepthWarp {
    /** Height for one digit whose top is at [clockTop]; [subjectTop] is where the subject starts below it (screen y). */
    fun digitHeight(subjectTop: Int?, clockTop: Int, minH: Int, maxH: Int, gap: Int): Int =
        if (subjectTop == null) maxH else (subjectTop - gap - clockTop).coerceIn(minH, maxH)
}
