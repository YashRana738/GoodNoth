package dev.ntweaks.clock

/** Adaptive-clock layout: each digit stretches down until it meets the wallpaper subject. */
object DepthWarp {
    /** Shortest a digit may get, as a fraction of the small clock's height; so the subject covers at most the rest. */
    const val MIN_FRACTION = 0.5f

    /** The shortest digit in px for a clock [h] tall: half the small clock (its slot), whatever the mode's size. */
    fun minHeight(h: Int, density: Float): Int = minOf(h, (MIN_FRACTION * ClockBox.SLOT_DP * density).toInt())

    /** Whether a clock [h] tall at [clockTop] leaves its digits [minHeight] above the subject starting at [subjectTop] (less [gap]). */
    fun clears(subjectTop: Int?, clockTop: Int, h: Int, gap: Int, density: Float): Boolean =
        subjectTop == null || subjectTop - gap - clockTop >= minHeight(h, density)

    /** A digit's height between its warped size ([eased] 0, awake) and the plain full size (1, AOD). */
    fun morphHeight(warp: Float, full: Float, eased: Float): Float = warp + (full - warp) * eased.coerceIn(0f, 1f)

    /** Height for one digit whose top is at [clockTop]; [subjectTop] is where the subject starts below it (screen y). */
    fun digitHeight(subjectTop: Int?, clockTop: Int, minH: Int, maxH: Int, gap: Int): Int =
        if (subjectTop == null) maxH else (subjectTop - gap - clockTop).coerceIn(minH, maxH)

    /** Always four digits, "07:35", in both 12- and 24-hour modes. */
    // Built by hand, several times a frame: String.format is slow and would use the locale's digits, which the fonts lack.
    fun timeText(hour: Int, minute: Int, is24: Boolean): String {
        val h = if (is24) hour else (hour % 12).let { if (it == 0) 12 else it }
        return "${if (h < 10) "0" else ""}$h:${if (minute < 10) "0" else ""}$minute"
    }
}
