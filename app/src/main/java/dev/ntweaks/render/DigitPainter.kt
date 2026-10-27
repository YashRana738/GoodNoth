package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint

/** Draws one changing character inside its slot for the slide / fade / roll minute animations. */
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
        canvas.clipRect(left, 0f, right, height)
        when (anim) {
            "fade" -> { draw(from, 0f, 1 - progress); draw(to, 0f, progress) }
            "roll" -> { draw(from, progress * height, 1f); draw(to, (progress - 1) * height, 1f) } // odometer: down
            else -> { draw(from, -progress * height, 1f); draw(to, (1 - progress) * height, 1f) } // slide: up
        }
        canvas.restore()
        paint.alpha = base
    }
}
