package dev.ntweaks.render

import android.graphics.Canvas
import java.util.Calendar

class FaceState(val now: Calendar, val is24: Boolean, val dozing: Boolean, val regionDark: Boolean)

/** Draws one NTweaks face into a clock view's canvas; Nothing's controller still owns size and position. */
interface FaceRenderer {
    fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, color: Int)
}
