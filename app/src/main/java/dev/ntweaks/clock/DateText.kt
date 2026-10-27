package dev.ntweaks.clock

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The lock screen date line's text: Nothing's own ([original]) unless a pattern is set; All caps applies to both. */
object DateText {
    fun text(style: DateStyle, original: CharSequence, now: Date, locale: Locale): CharSequence {
        val s = if (style.pattern.isEmpty()) original.toString() else SimpleDateFormat(style.pattern, locale).format(now)
        return if (style.caps) s.uppercase(locale) else s
    }
}
