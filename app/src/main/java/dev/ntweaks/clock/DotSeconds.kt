package dev.ntweaks.clock

object DotSeconds {
    /** Dots lit at [second] (0..59): the current second's dot included. */
    fun litCount(second: Int) = second + 1

    fun timeText(hour: Int, minute: Int, is24: Boolean): String =
        if (is24) "%02d:%02d".format(hour, minute)
        else "%d:%02d".format((hour % 12).let { if (it == 0) 12 else it }, minute)
}
