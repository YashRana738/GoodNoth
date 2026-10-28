package dev.ntweaks.clock

import dev.ntweaks.Keys
import kotlin.math.roundToInt

/**
 * The clock colour settings: [mode] default|custom|monet|gradient|glass, [alpha] 20..100 (100 less the Transparency
 * setting), [aod] follow|white; gradient runs [color] → [color2]; Monet comes from the wallpaper or from [seed]
 * ([monetSource] accent). Where the colour is see-through, the wallpaper shows blurred by [blur] (0..100).
 * In glass mode the digits are liquid glass at strength [liquid] (1..100, default 50; 0 in every other mode) and
 * Transparency doesn't apply; its face is frosted by [frost] (0..100, default 0: clear). Its edge bends the wallpaper
 * by [bend] (0..100, default 50) and rounds into the face over [curve] (0..100, default 25); [tint] colours it by
 * [tintAmount] (0..100, default 0). [white] washes the face white (0..100, default 0: clear); [split] is the edge's
 * chromatic aberration (0..100, default 50).
 */
data class ColorPrefs(
    val mode: String, val color: Int, val alpha: Int, val aod: String,
    val color2: Int = 0xFF7C4DFF.toInt(), val vertical: Boolean = true,
    val monetSource: String = "wallpaper", val seed: Int = 0xFF4285F4.toInt(),
    val blur: Int = 50,
    val liquid: Int = 0,
    val frost: Int = 0,
    val bend: Int = 50,
    val curve: Int = 25,
    val tint: Int = -1,
    val tintAmount: Int = 0,
    val white: Int = 0,
    val split: Int = 50,
    val tilt: Boolean = true,
) {
    companion object {
        private val MODES = setOf("default", "custom", "monet", "gradient", "glass")

        fun read(all: Map<String, *>): ColorPrefs {
            val def = ColorPrefs("default", -1, 100, "white")
            val mode = (all[Keys.CLOCK_COLOR_MODE] as? String)?.takeIf { it in MODES } ?: def.mode
            val glass = mode == "glass"
            return ColorPrefs(
                mode = mode,
                color = all[Keys.CLOCK_COLOR] as? Int ?: def.color,
                alpha = if (glass) 100 else 100 - ((all[Keys.CLOCK_GLASS_CLEAR] as? Int)?.takeIf { it in 0..80 } ?: 0),
                aod = (all[Keys.CLOCK_COLOR_AOD] as? String)?.takeIf { it == "follow" || it == "white" } ?: def.aod,
                color2 = all[Keys.CLOCK_COLOR2] as? Int ?: def.color2,
                vertical = all[Keys.CLOCK_GRADIENT_DIR] != "horizontal",
                monetSource = (all[Keys.CLOCK_MONET_SOURCE] as? String)?.takeIf { it == "accent" } ?: def.monetSource,
                seed = all[Keys.CLOCK_MONET_SEED] as? Int ?: def.seed,
                blur = (all[Keys.CLOCK_GLASS_BLUR] as? Int)?.takeIf { it in 0..100 } ?: def.blur,
                liquid = if (!glass) 0 else (all[Keys.CLOCK_LIQUID] as? Int)?.takeIf { it in 1..100 } ?: 50,
                frost = if (!glass) 0 else (all[Keys.CLOCK_FROST] as? Int)?.takeIf { it in 0..100 } ?: 0,
                bend = (all[Keys.CLOCK_LIQUID_BEND] as? Int)?.takeIf { it in 0..100 } ?: def.bend,
                curve = (all[Keys.CLOCK_LIQUID_CURVE] as? Int)?.takeIf { it in 0..100 } ?: def.curve,
                tint = all[Keys.CLOCK_LIQUID_TINT] as? Int ?: def.tint,
                tintAmount = (all[Keys.CLOCK_LIQUID_TINT_AMOUNT] as? Int)?.takeIf { it in 0..100 } ?: def.tintAmount,
                white = (all[Keys.CLOCK_LIQUID_WHITE] as? Int)?.takeIf { it in 0..100 } ?: def.white,
                split = (all[Keys.CLOCK_LIQUID_SPLIT] as? Int)?.takeIf { it in 0..100 } ?: def.split,
                tilt = all[Keys.CLOCK_LIQUID_TILT] as? Boolean ?: def.tilt,
            )
        }
    }
}

object ColorResolver {
    private const val WHITE = -1
    private const val BLACK = -0x1000000

    /**
     * What a face draws with, given Nothing's own colour ([nothingColor]) and the context; [wallpaperMonet] gives the
     * system accent for a dark (true) or light region. On AOD, "white" wins and a gradient flattens.
     */
    fun ink(p: ColorPrefs, nothingColor: Int, regionDark: Boolean, dozing: Boolean, wallpaperMonet: (dark: Boolean) -> Int): Ink {
        fun a(c: Int, factor: Float = 1f) = (c and 0xFFFFFF) or ((255 * factor * p.alpha / 100f).roundToInt() shl 24)
        if (dozing && p.aod == "white") return Ink.Solid(a(WHITE))
        val ink = when (p.mode) {
            "custom" -> Ink.Solid(a(p.color))
            "monet" -> Ink.Solid(a(if (p.monetSource == "accent") MonetTones.tone(p.seed, if (regionDark) 80 else 40) else wallpaperMonet(regionDark)))
            "gradient" -> Ink.Gradient(a(p.color), a(p.color2), p.vertical)
            else -> Ink.Solid(a(nothingColor))
        }
        return if (!dozing) ink else when (ink) {
            is Ink.Gradient -> Ink.Solid(ink.color)
            is Ink.Solid -> ink
        }
    }

    /** The flat colour a face should draw with; see [ink]. */
    fun resolve(p: ColorPrefs, nothingColor: Int, regionDark: Boolean, dozing: Boolean, monetDark: Int, monetLight: Int): Int =
        ink(p, nothingColor, regionDark, dozing) { if (it) monetDark else monetLight }.color

    /** Like [resolve], but only for Nothing's pure white/black; any other colour is a design accent and stays. */
    fun recolor(p: ColorPrefs, original: Int, regionDark: Boolean, dozing: Boolean, monetDark: Int, monetLight: Int): Int =
        if (original == WHITE || original == BLACK) resolve(p, original, regionDark, dozing, monetDark, monetLight) else original

    /** "#RRGGBB" or "#AARRGGBB", any case; null if malformed. */
    fun parseHex(s: String): Int? {
        val hex = s.removePrefix("#")
        if (!s.startsWith("#") || (hex.length != 6 && hex.length != 8)) return null
        val v = hex.toLongOrNull(16) ?: return null
        return (if (hex.length == 6) v or 0xFF000000 else v).toInt()
    }
}
