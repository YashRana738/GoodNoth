package dev.ntweaks.clock

import android.annotation.SuppressLint
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.TonalPalette

/** What a face draws with. Every colour already carries the clock's transparency. */
sealed interface Ink {
    /** The flat colour to use where shaders can't go (Nothing's faces, the date, AOD). */
    val color: Int

    data class Solid(override val color: Int) : Ink
    data class Gradient(override val color: Int, val to: Int, val vertical: Boolean) : Ink
    /** Frosted glass: the wallpaper behind the clock, [blur] 0..100, shows through; [color] where it can't be had. */
    data class Glass(override val color: Int, val blur: Int = 50) : Ink
}

/** Material You tones generated from a seed colour, as Android builds system_accent1. */
object MonetTones {
    @SuppressLint("RestrictedApi")
    fun tone(seed: Int, tone: Int): Int {
        val hct = Hct.fromInt(seed)
        return TonalPalette.fromHueAndChroma(hct.hue, maxOf(hct.chroma, 48.0)).tone(tone)
    }
}
