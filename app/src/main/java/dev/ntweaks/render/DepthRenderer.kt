package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import dev.ntweaks.clock.DepthWarp
import java.util.Calendar

/**
 * Adaptive clock: heavy HH:mm where each digit stretches down until it meets the wallpaper subject, so the time
 * wraps around it. The view is measured 1.8x taller to give the digits room.
 */
class DepthRenderer(weight: Int) : FaceRenderer {
    /** View-local y where the subject starts under columns [x0, x1), or null. Set by the draw hook. */
    var subjectTop: (x0: Int, x1: Int) -> Int? = { _, _ -> null }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.Builder("/system/fonts/RobotoFlex-Regular.ttf")
            .setFontVariationSettings("'wdth' 100, 'wght' $weight, 'opsz' 144")
            .build()
        textSize = 100f
    }
    private val bounds = Rect()

    override fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, color: Int) {
        val time = DepthWarp.timeText(s.now.get(Calendar.HOUR_OF_DAY), s.now.get(Calendar.MINUTE), s.is24)
        val margin = w * 0.10f // side padding keeps the digits slim
        val gapX = w * 0.02f
        val colonW = w * 0.05f
        val slotW = (w - 2 * margin - colonW - 4 * gapX) / 4 // d gap d gap : gap d gap d
        val gapY = (h * 0.02f).toInt()
        paint.color = color
        paint.getTextBounds("0", 0, 1, bounds)
        val scaleX = slotW / bounds.width() // digits fill their slots; "1" stays its own (narrower) width

        val xs = FloatArray(time.length)
        var x = margin
        time.forEachIndexed { i, ch -> xs[i] = x; x += (if (ch == ':') colonW else slotW) + gapX }
        val heights = time.mapIndexed { i, ch ->
            if (ch == ':') 0
            else DepthWarp.digitHeight(subjectTop(xs[i].toInt(), (xs[i] + slotW).toInt()), 0, (h * 0.3f).toInt(), h, gapY)
        }

        time.forEachIndexed { i, ch ->
            if (ch == ':') {
                val ref = minOf(heights[i - 1], heights[i + 1]) // scaled to the shorter neighbour
                val r = colonW * 0.4f
                canvas.drawCircle(xs[i] + colonW / 2, ref * 0.32f, r, paint)
                canvas.drawCircle(xs[i] + colonW / 2, ref * 0.68f, r, paint)
                return@forEachIndexed
            }
            val str = ch.toString()
            paint.getTextBounds(str, 0, 1, bounds)
            canvas.save()
            canvas.translate(xs[i] + (slotW - bounds.width() * scaleX) / 2, 0f)
            canvas.scale(scaleX, heights[i].toFloat() / bounds.height())
            canvas.drawText(str, -bounds.left.toFloat(), -bounds.top.toFloat(), paint)
            canvas.restore()
        }
    }
}
