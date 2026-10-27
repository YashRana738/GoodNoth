package dev.ntweaks.clock

/** Adaptive-clock layout: each digit stretches down until it meets the wallpaper subject. */
object DepthWarp {
    /** Height for one digit whose top is at [clockTop]; [subjectTop] is where the subject starts below it (screen y). */
    fun digitHeight(subjectTop: Int?, clockTop: Int, minH: Int, maxH: Int, gap: Int): Int =
        if (subjectTop == null) maxH else (subjectTop - gap - clockTop).coerceIn(minH, maxH)

    /** Always four digits, "07:35", in both 12- and 24-hour modes. */
    fun timeText(hour: Int, minute: Int, is24: Boolean): String =
        "%02d:%02d".format(if (is24) hour else (hour % 12).let { if (it == 0) 12 else it }, minute)
}
