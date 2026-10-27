package dev.ntweaks.clock

import kotlin.math.roundToInt

/** The clock colour settings: [mode] default|custom|monet, [alpha] 0..100, [aod] follow|white. */
data class ColorPrefs(val mode: String, val color: Int, val alpha: Int, val aod: String)

object ColorResolver {
    private const val WHITE = -1
    private const val BLACK = -0x1000000

    /** The colour a face should draw with, given Nothing's own choice ([nothingColor]) and the context. */
    fun resolve(p: ColorPrefs, nothingColor: Int, regionDark: Boolean, dozing: Boolean, monetDark: Int, monetLight: Int): Int {
        val base = when {
            dozing && p.aod == "white" -> WHITE
            p.mode == "custom" -> p.color
            p.mode == "monet" -> if (regionDark) monetDark else monetLight
            else -> nothingColor
        }
        return (base and 0xFFFFFF) or ((255 * p.alpha / 100f).roundToInt() shl 24)
    }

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
