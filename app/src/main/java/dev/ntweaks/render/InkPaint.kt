package dev.ntweaks.render

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import dev.ntweaks.clock.Ink

/** Sets a paint up for an [Ink]: flat colour or a gradient across the clock. */
object InkPaint {
    private val made = java.util.WeakHashMap<Paint, Triple<Ink, Int, Int>>() // each paint's gradient, kept while it fits

    fun fill(paint: Paint, ink: Ink, w: Int, h: Int) {
        when (ink) {
            is Ink.Gradient -> {
                val key = Triple(ink, w, h)
                if (made[paint] == key && paint.shader != null) return
                made[paint] = key
                paint.shader = if (ink.vertical) LinearGradient(0f, 0f, 0f, h.toFloat(), ink.color, ink.to, Shader.TileMode.CLAMP)
                else LinearGradient(0f, 0f, w.toFloat(), 0f, ink.color, ink.to, Shader.TileMode.CLAMP)
                paint.color = -1 // the stops carry the transparency
            }
            is Ink.Solid -> { made.remove(paint); paint.shader = null; paint.color = ink.color }
        }
    }
}
