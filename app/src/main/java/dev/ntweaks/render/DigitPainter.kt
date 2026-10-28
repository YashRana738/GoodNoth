package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint
import dev.ntweaks.clock.DigitAnim

/** Draws one changing character inside its slot for the slide / fade / roll / blur minute animations. */
internal object DigitPainter {
    const val SMEAR_TAPS = 7

    /**
     * [draw] paints a character at a vertical offset with an alpha factor. While [progress] < 1 the old
     * character [from] leaves and [to] arrives; the slot [left]..[right] x 0..[height] clips both. Without [smear]
     * the blur shows one sharp digit at a time and the caller blurs it.
     */
    inline fun animate(
        canvas: Canvas, paint: Paint, anim: String, progress: Float, from: Char, to: Char,
        left: Float, right: Float, height: Float, smear: Boolean = true, draw: (ch: Char, dy: Float, alpha: Float) -> Unit,
    ) {
        if (progress >= 1f || from == to) { draw(to, 0f, 1f); return }
        val base = paint.alpha
        canvas.save()
        if (anim != "blur") canvas.clipRect(left, 0f, right, height) // a blur halo would be cut to hard edges
        when (anim) {
            "fade" -> { draw(from, 0f, 1 - progress); draw(to, 0f, progress) }
            "blur" if !smear -> draw(if (DigitAnim.blurShowsNew(progress)) to else from, 0f, 1f)
            "blur" -> {
                // A soft sideways smear of faint copies, not a BlurMaskFilter: that blurs the glyph at its text size and
                // the digit is drawn stretched (8x and more on a tall clock), so the blur showed as a hard-edged box.
                // Sideways, into the gap between digits: they fill the clock's height, so up or down would be cut off.
                val step = DigitAnim.blur(progress)
                val r = step.radius * (right - left)
                val taps = if (r < 1f) 1 else SMEAR_TAPS
                val ink = base / 255f
                for ((ch, alpha) in listOf(from to step.oldAlpha, to to step.newAlpha)) {
                    if (alpha <= 0f || ink <= 0f) continue
                    // Each copy so that all of them overlapping add up to the ink's own alpha (see-through ink stays so).
                    val each = (1 - Math.pow(1.0 - ink * alpha, 1.0 / taps).toFloat()) / ink
                    for (i in 0 until taps) {
                        canvas.save()
                        canvas.translate(if (taps == 1) 0f else r * (2f * i / (taps - 1) - 1), 0f)
                        draw(ch, 0f, each)
                        canvas.restore()
                    }
                }
            }
            "roll" -> { draw(from, progress * height, 1f); draw(to, (progress - 1) * height, 1f) } // odometer: down
            else -> { draw(from, -progress * height, 1f); draw(to, (1 - progress) * height, 1f) } // slide: up
        }
        canvas.restore()
        paint.alpha = base
    }
}
