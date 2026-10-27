package dev.ntweaks.clock

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** User-supplied status bar clock pattern (SimpleDateFormat syntax). */
object ClockPattern {
    fun isValid(p: String): Boolean =
        p.isNotBlank() && runCatching { SimpleDateFormat(p, Locale.US) }.isSuccess

    /** True if the pattern contains an unquoted seconds field. */
    fun hasSeconds(p: String): Boolean {
        var quoted = false
        for (c in p) {
            if (c == '\'') quoted = !quoted
            else if (c == 's' && !quoted) return true
        }
        return false
    }

    fun format(p: String, t: Date, locale: Locale): String? =
        if (isValid(p)) SimpleDateFormat(p, locale).format(t) else null
}
