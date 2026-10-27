package dev.ntweaks.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import dev.ntweaks.clock.Ink

/**
 * The wallpaper behind a clock, for glass: [small] is the lock frame shrunk to 1/[scale] of the screen (a cheap,
 * smooth blur once filtered back up); [originX]/[originY] are the clock view's position in that screen.
 */
class GlassFill(val small: Bitmap, val scale: Float, val originX: Int, val originY: Int)

object GlassMath {
    /** [w] x [h] divided by [factor], never below 1 px. */
    fun reduce(w: Int, h: Int, factor: Int) = maxOf(1, w / factor) to maxOf(1, h / factor)
}

/** Sets a paint up for an [Ink]: flat colour, gradient across the clock, or frosted wallpaper. */
object InkPaint {
    private const val GLASS_TINT = 0x38FFFFFF // 22 % white over the blurred wallpaper
    private const val GLASS_EDGE = 0x73FFFFFF // 45 % white outline

    fun fill(paint: Paint, ink: Ink, w: Int, h: Int, glass: GlassFill?) {
        paint.isFilterBitmap = true
        when {
            ink is Ink.Gradient -> {
                paint.shader = if (ink.vertical) LinearGradient(0f, 0f, 0f, h.toFloat(), ink.color, ink.to, Shader.TileMode.CLAMP)
                else LinearGradient(0f, 0f, w.toFloat(), 0f, ink.color, ink.to, Shader.TileMode.CLAMP)
                paint.color = -1 // the stops carry the transparency
            }
            ink is Ink.Glass && glass != null -> {
                val wall = BitmapShader(glass.small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(Matrix().apply { setScale(glass.scale, glass.scale); postTranslate(-glass.originX.toFloat(), -glass.originY.toFloat()) })
                }
                val tint = LinearGradient(0f, 0f, 0f, 1f, GLASS_TINT, GLASS_TINT, Shader.TileMode.CLAMP)
                paint.shader = ComposeShader(wall, tint, BlendMode.SRC_OVER)
                paint.color = -1
                paint.alpha = ink.opacity
            }
            else -> { paint.shader = null; paint.color = ink.color }
        }
    }

    /** A copy of [base] that strokes the glass edge, or null when there's no glass fill (plain fallback). */
    fun outline(base: Paint, ink: Ink, glass: GlassFill?, density: Float): Paint? =
        if (ink !is Ink.Glass || glass == null) null
        else Paint(base).apply { shader = null; style = Paint.Style.STROKE; strokeWidth = density; color = GLASS_EDGE }
}
