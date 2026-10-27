package dev.ntweaks.render

import android.graphics.Canvas
import dev.ntweaks.clock.Ink
import java.util.Calendar

/**
 * One frame's inputs. [doze] runs 0 (awake) to 1 (AOD) through Nothing's doze animation. [prev] is the time
 * text before the last minute change and [progress] how far its digits have animated to the current one
 * (1 = done); [anim] is none | slide | fade | roll.
 */
class FaceState(
    val now: Calendar, val is24: Boolean, val dozing: Boolean, val regionDark: Boolean,
    val doze: Float = 0f, val prev: String? = null, val progress: Float = 1f, val anim: String = "none",
)

/** Draws one NTweaks face into a clock view's canvas; Nothing's controller still owns size and position. */
interface FaceRenderer {
    /** The time text this face shows for [s]; a change starts the digit animation. */
    fun text(s: FaceState): String
    /** [glass] is the wallpaper behind the clock, only when [ink] is glass and a frame exists. */
    fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink, glass: GlassFill?)
}
