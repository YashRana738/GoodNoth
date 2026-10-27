package dev.ntweaks.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import dev.ntweaks.clock.DotSeconds
import dev.ntweaks.clock.Ink
import java.util.Calendar
import kotlin.math.min

/** HH:mm in Ndot, with a row of 60 dots below lit up to the current second. Dots hide on AOD. */
class DotSecondsRenderer(typeface: Typeface) : FaceRenderer {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun text(s: FaceState) =
        DotSeconds.timeText(s.now.get(Calendar.HOUR_OF_DAY), s.now.get(Calendar.MINUTE), s.is24)

    override fun draw(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink, glass: GlassFill?) {
        val color = ink.color
        val time = text(s)
        val showDots = !s.dozing
        val rows = if (w / 60f < 12f) 2 else 1 // the small clock is too narrow for one row of 60
        val perRow = 60 / rows
        val pitch = w * 0.9f / perRow
        val dotsH = if (showDots) pitch * rows + pitch else 0f
        val textH = h - dotsH

        InkPaint.fill(text, ink, w, h, glass)
        text.textSize = 100f
        text.textSize = min(100f * w * 0.9f / text.measureText(time), textH / 0.75f)
        val fm = text.fontMetrics
        val baseline = (textH - (fm.ascent + fm.descent)) / 2
        val prev = s.prev?.takeIf { it.length == time.length }
        var x = (w - text.measureText(time)) / 2
        time.forEachIndexed { i, ch ->
            val adv = text.measureText(time, i, i + 1)
            DigitPainter.animate(canvas, text, s.anim, s.progress, prev?.get(i) ?: ch, ch, x, x + adv, textH) { c, dy, a ->
                val base = text.alpha
                text.alpha = (base * a).toInt()
                canvas.drawText(c.toString(), x, baseline + dy, text)
                text.alpha = base
            }
            x += adv
        }
        if (!showDots) return

        val lit = DotSeconds.litCount(s.now.get(Calendar.SECOND))
        val radius = pitch * 0.3f
        val left = (w - pitch * perRow) / 2 + pitch / 2
        for (i in 0 until 60) {
            val row = i / perRow
            dot.color = color
            if (i >= lit) dot.alpha = (dot.alpha * 0.2f).toInt()
            canvas.drawCircle(left + (i % perRow) * pitch, textH + pitch / 2 + row * pitch, radius, dot)
        }
    }
}
