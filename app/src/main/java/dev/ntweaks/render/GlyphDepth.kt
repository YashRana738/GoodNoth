package dev.ntweaks.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import dev.ntweaks.clock.DistanceField
import dev.ntweaks.clock.GlassParams
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * How deep each pixel sits inside the digits, for the liquid glass: alpha 255 is [maxPx] in or deeper. Each digit's
 * map is an exact distance transform of the glyph as drawn (after the clock's stretch, so distances stay true and
 * a squircle's bevel stays a squircle), built at half size once per digit and height step, then drawn wherever
 * and however the digit itself is.
 */
class GlyphDepth(typeface: Typeface, density: Float) {
    val maxPx = GlassParams.MAX_BEVEL_DP * density
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = 100f; color = Color.WHITE }
    private val bounds = Rect()
    private val src = Rect()
    private val dst = RectF()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    // ponytail: 16 maps of ~45 KB; a minute change or a warp adds at most four
    private val cache = object : LinkedHashMap<Triple<Char, Int, Int>, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Triple<Char, Int, Int>, Bitmap>) = size > 16
    }

    /** [ch]'s depth stretched over the [w]×[h] box at ([x], [y]), at [alpha]. */
    fun digit(canvas: Canvas, ch: Char, x: Float, y: Float, w: Float, h: Float, alpha: Float) {
        // Heights morph every frame during a warp change: maps are kept per 16 px and stretched the last few.
        val key = Triple(ch, w.roundToInt().coerceAtLeast(2), ((h / 16f).roundToInt() * 16).coerceAtLeast(16))
        val bmp = cache.getOrPut(key) { build(ch, key.second, key.third) }
        src.set(1, 1, bmp.width - 1, bmp.height - 1)
        dst.set(x, y, x + w, y + h)
        bitmapPaint.alpha = (alpha * 255).roundToInt()
        canvas.drawBitmap(bmp, src, dst, bitmapPaint)
    }

    /** A dot of radius [r]: its depth is a radial ramp, 0 on the edge. */
    fun dot(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val deep = Color.argb((255 * (r / maxPx).coerceAtMost(1f)).roundToInt(), 255, 255, 255)
        val plateau = if (r > maxPx) 1 - maxPx / r else 0f
        dotPaint.shader = RadialGradient(cx, cy, r, intArrayOf(deep, deep, Color.TRANSPARENT), floatArrayOf(0f, plateau, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, dotPaint)
    }

    /** The map for [ch] filling [w]×[h], at half size with a 1 px empty border so the outline always has outside. */
    private fun build(ch: Char, w: Int, h: Int): Bitmap {
        val bw = (w + 1) / 2
        val bh = (h + 1) / 2
        val bmp = Bitmap.createBitmap(bw + 2, bh + 2, Bitmap.Config.ALPHA_8)
        val str = ch.toString()
        glyph.getTextBounds(str, 0, 1, bounds)
        Canvas(bmp).apply {
            translate(1f, 1f)
            scale(bw / bounds.width().toFloat(), bh / bounds.height().toFloat())
            drawText(str, -bounds.left.toFloat(), -bounds.top.toFloat(), glyph)
        }
        val stride = bmp.rowBytes
        val bytes = ByteBuffer.allocate(stride * bmp.height).also { bmp.copyPixelsToBuffer(it) }.array()
        val W = bmp.width
        val H = bmp.height
        val coverage = FloatArray(W * H) { (bytes[(it / W) * stride + it % W].toInt() and 0xFF) / 255f }
        val half = maxPx / 2
        val depth = DistanceField.inside(coverage, W, H, half)
        DistanceField.smooth(depth, W, H)
        for (i in depth.indices) bytes[(i / W) * stride + i % W] = (depth[i] / half * 255).roundToInt().toByte()
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return bmp
    }
}
