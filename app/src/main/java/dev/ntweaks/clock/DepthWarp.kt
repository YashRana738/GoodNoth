package dev.ntweaks.clock

/** Adaptive-clock layout: each digit stretches down until it meets the wallpaper subject. */
object DepthWarp {
    /** Shortest a digit may get, as a fraction of the small clock's height; so the subject covers at most the rest. */
    const val MIN_FRACTION = 0.5f

    /** The shortest digit in px for a clock [h] tall: half the small clock (its slot), whatever the mode's size. */
    fun minHeight(h: Int, density: Float): Int = minOf(h, (MIN_FRACTION * ClockBox.SLOT_DP * density).toInt())

    /** How far down the clock (0 top, 1 bottom) the subject starts, less [gap]; no subject is 1. */
    fun clearance(subjectTop: Int?, clockTop: Int, height: Int, gap: Int): Float =
        if (subjectTop == null) 1f else (subjectTop - gap - clockTop) / height.coerceAtLeast(1).toFloat()

    /** A digit's height between its warped size ([eased] 0, awake) and the plain full size (1, AOD). */
    fun morphHeight(warp: Float, full: Float, eased: Float): Float = warp + (full - warp) * eased.coerceIn(0f, 1f)

    /** Height for one digit whose top is at [clockTop]; [subjectTop] is where the subject starts below it (screen y). */
    fun digitHeight(subjectTop: Int?, clockTop: Int, minH: Int, maxH: Int, gap: Int): Int =
        if (subjectTop == null) maxH else (subjectTop - gap - clockTop).coerceIn(minH, maxH)

    /** Always four digits, "07:35", in both 12- and 24-hour modes. */
    fun timeText(hour: Int, minute: Int, is24: Boolean): String =
        "%02d:%02d".format(if (is24) hour else (hour % 12).let { if (it == 0) 12 else it }, minute)
}
