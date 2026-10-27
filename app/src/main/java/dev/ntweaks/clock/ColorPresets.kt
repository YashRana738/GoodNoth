package dev.ntweaks.clock

import dev.ntweaks.Keys

/** One tap-to-apply colour: [values] are the prefs it writes, [swatch] the 1–2 colours its circle shows. */
data class Preset(val id: String, val label: String, val swatch: List<Int>, val values: Map<String, Any>)

/** The colour sheet's presets, shown before "Custom…". */
object ColorPresets {
    // Unset prefs read as these, so an untouched clock shows Default selected.
    private val DEFAULTS = mapOf(Keys.CLOCK_COLOR_MODE to "default", Keys.CLOCK_MONET_SOURCE to "wallpaper", Keys.CLOCK_GRADIENT_DIR to "vertical")

    private fun solid(id: String, label: String, c: Long) =
        Preset(id, label, listOf(c.toInt()), mapOf(Keys.CLOCK_COLOR_MODE to "custom", Keys.CLOCK_COLOR to c.toInt()))

    private fun gradient(id: String, label: String, a: Int, b: Int) = Preset(id, label, listOf(a, b), mapOf(
        Keys.CLOCK_COLOR_MODE to "gradient", Keys.CLOCK_COLOR to a, Keys.CLOCK_COLOR2 to b, Keys.CLOCK_GRADIENT_DIR to "vertical",
    ))

    /** [monetA1]/[monetA3] are the wallpaper's accent1/accent3 tones, for the Monet swatch and gradient. */
    fun all(monetA1: Int, monetA3: Int): List<Preset> = listOf(
        Preset("default", "Default", listOf(0xFFFFFFFF.toInt()), mapOf(Keys.CLOCK_COLOR_MODE to "default")),
        Preset("monet", "Monet", listOf(monetA1), mapOf(Keys.CLOCK_COLOR_MODE to "monet", Keys.CLOCK_MONET_SOURCE to "wallpaper")),
        Preset("glass", "Glass", listOf(0x59FFFFFF), mapOf(Keys.CLOCK_COLOR_MODE to "glass")),
        solid("white", "White", 0xFFFFFFFF),
        solid("red", "Red", 0xFFFF3B30),
        solid("orange", "Orange", 0xFFFF9500),
        solid("yellow", "Yellow", 0xFFFFCC00),
        solid("green", "Green", 0xFF34C759),
        solid("teal", "Teal", 0xFF30B0C7),
        solid("blue", "Blue", 0xFF007AFF),
        solid("purple", "Purple", 0xFFAF52DE),
        gradient("sunset", "Sunset", 0xFFFF5F6D.toInt(), 0xFFFFC371.toInt()),
        gradient("ocean", "Ocean", 0xFF00C6FF.toInt(), 0xFF0072FF.toInt()),
        gradient("aurora", "Aurora", 0xFF43E97B.toInt(), 0xFF38F9D7.toInt()),
        gradient("candy", "Candy", 0xFFF857A6.toInt(), 0xFFFF5858.toInt()),
        gradient("violet", "Violet", 0xFFA18CD1.toInt(), 0xFFFBC2EB.toInt()),
        gradient("monet_gradient", "Monet", monetA1, monetA3),
    )

    /** The preset whose values all match [all], or null when the colour was customised. */
    fun selected(all: Map<String, *>, presets: List<Preset>): String? =
        presets.firstOrNull { p -> p.values.all { (k, v) -> (all[k] ?: DEFAULTS[k]) == v } }?.id
}
