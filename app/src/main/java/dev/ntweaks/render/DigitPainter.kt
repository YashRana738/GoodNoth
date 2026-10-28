package dev.ntweaks.render

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import dev.ntweaks.clock.DigitAnim

/** Draws one changing character inside its slot for the slide / fade / roll / blur minute animations. */
internal object DigitPainter {
    /**
     * [draw] paints a character at a vertical offset with an alpha factor. While [progress] < 1 the old
     * character [from] leaves and [to] arrives; the slot [left]..[right] x 0..[height] clips both.
     */
    inline fun animate(
        canvas: Canvas, paint: Paint, anim: String, progress: Float, from: Char, to: Char,
        left: Float, right: Float, height: Float, draw: (ch: Char, dy: Float, alpha: Float) -> Unit,
    ) {
        if (progress >= 1f || from == to) { draw(to, 0f, 1f); return }
        val base = paint.alpha
        canvas.save()
        if (anim != "blur") canvas.clipRect(left, 0f, right, height) // a blur halo would be cut to hard edges
        when (anim) {
            "fade" -> { draw(from, 0f, 1 - progress); draw(to, 0f, progress) }
            "blur" -> {
                val step = DigitAnim.blur(progress)
                // In the glyph's own units: the digit is drawn stretched (8x and more on a tall clock), and so is its blur.
                val r = step.radius * paint.textSize
                paint.maskFilter = if (r >= 0.5f) BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL) else null
                if (step.oldAlpha > 0f) draw(from, 0f, step.oldAlpha)
                if (step.newAlpha > 0f) draw(to, 0f, step.newAlpha)
                paint.maskFilter = null
            }
            "roll" -> { draw(from, progress * height, 1f); draw(to, (progress - 1) * height, 1f) } // odometer: down
            else -> { draw(from, -progress * height, 1f); draw(to, (1 - progress) * height, 1f) } // slide: up
        }
        canvas.restore()
        paint.alpha = base
    }
}
