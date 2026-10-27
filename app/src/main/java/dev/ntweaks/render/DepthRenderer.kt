package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import dev.ntweaks.clock.DepthWarp
import dev.ntweaks.clock.DotSeconds
import java.util.Calendar

/**
 * Adaptive clock: tall condensed HH:mm where each digit stretches down until it meets the wallpaper subject,
 * so the time wraps around it. The view is measured 1.8x taller to give the digits room.
 */
class DepthRenderer(weight: Int) : FaceRenderer {
    /** View-local y where the subject starts under columns [x0, x1), or null. Set by the draw hook. */
    var subjectTop: (x0: Int, x1: Int) -> Int? = { _, _ -> null }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.Builder("/system/fonts/RobotoFlex-Regular.ttf")
            .setFontVariationSettings("'wdth' 25, 'wght' $weight, 'opsz' 144")
            .build()
        textSize = 100f
    }
    private val bounds = Rect()

    override fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, color: Int) {
        val time = DotSeconds.timeText(s.now.get(Calendar.HOUR_OF_DAY), s.now.get(Calendar.MINUTE), s.is24)
        val digits = time.count(Char::isDigit)
        val colonW = w * 0.07f
        val slotW = (w * 0.96f - colonW) / digits
        val gap = (h * 0.02f).toInt()
        paint.color = color
        paint.getTextBounds("0", 0, 1, bounds)
        // One horizontal scale for every digit (so "1" stays narrow): the font's own proportions at full
        // height, shrunk only if four digits wouldn't fit across.
        val scaleX = minOf(slotW * 0.9f / bounds.width(), h.toFloat() / bounds.height())

        var x = w * 0.02f
        val heights = time.map { ch ->
            if (ch == ':') { x += colonW; 0 } else {
                DepthWarp.digitHeight(subjectTop(x.toInt(), (x + slotW).toInt()), 0, (h * 0.3f).toInt(), h, gap)
                    .also { x += slotW }
            }
        }

        x = w * 0.02f
        time.forEachIndexed { i, ch ->
            if (ch == ':') {
                // Colon sits between its neighbours, scaled to the shorter one.
                val ref = minOf(heights.getOrElse(i - 1) { h }, heights.getOrElse(i + 1) { h })
                val r = slotW * 0.09f
                canvas.drawCircle(x + colonW / 2, ref * 0.35f, r, paint)
                canvas.drawCircle(x + colonW / 2, ref * 0.65f, r, paint)
                x += colonW
                return@forEachIndexed
            }
            val str = ch.toString()
            paint.getTextBounds(str, 0, 1, bounds)
            canvas.save()
            canvas.translate(x + (slotW - bounds.width() * scaleX) / 2, 0f)
            canvas.scale(scaleX, heights[i].toFloat() / bounds.height())
            canvas.drawText(str, -bounds.left.toFloat(), -bounds.top.toFloat(), paint)
            canvas.restore()
            x += slotW
        }
    }
}
