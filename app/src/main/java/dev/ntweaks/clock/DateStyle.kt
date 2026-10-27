package dev.ntweaks.clock

import dev.ntweaks.Keys

/**
 * The lock screen date line's settings. [pattern] "" keeps Nothing's text; [font] stock|clock;
 * [sizePct] 80..160 of Nothing's size; [colorMode] stock|clock|custom.
 */
data class DateStyle(
    val show: Boolean, val pattern: String, val caps: Boolean,
    val font: String, val sizePct: Int, val colorMode: String, val color: Int,
) {
    companion object {
        fun read(all: Map<String, *>) = DateStyle(
            show = all[Keys.DATE_SHOW] as? Boolean ?: true,
            pattern = (all[Keys.DATE_PATTERN] as? String)?.takeIf(ClockPattern::isValid) ?: "",
            caps = all[Keys.DATE_CAPS] as? Boolean ?: false,
            font = (all[Keys.DATE_FONT] as? String)?.takeIf { it == "clock" } ?: "stock",
            sizePct = (all[Keys.DATE_SIZE] as? Int)?.takeIf { it in 80..160 } ?: 100,
            colorMode = (all[Keys.DATE_COLOR_MODE] as? String)?.takeIf { it == "clock" || it == "custom" } ?: "stock",
            color = all[Keys.DATE_COLOR] as? Int ?: -1,
        )
    }
}
