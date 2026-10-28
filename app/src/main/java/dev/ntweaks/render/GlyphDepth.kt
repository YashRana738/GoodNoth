package dev.ntweaks.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
 * a squircle's bevel stays a squircle), built at full size once per digit and height step, then drawn wherever
 * and however the digit itself is. Each map also knows its glyph's stroke half-width ([DistanceField.ridge]).
 */
class GlyphDepth(typeface: Typeface, density: Float) {
    val maxPx = GlassParams.MAX_BEVEL_DP * density
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = 100f; color = Color.WHITE }
    private val bounds = Rect()
    private val dst = RectF()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private class Map(val bmp: Bitmap, val ridge: Float, val pad: Int)
    // ponytail: 16 maps of ~270 KB; a minute change or a warp adds at most four
    private val cache = object : LinkedHashMap<Triple<Char, Int, Int>, Map>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Triple<Char, Int, Int>, Map>) = size > 16
    }

    /** [ch]'s depth stretched over the [w]×[h] box at ([x], [y]), at [alpha]; returns its stroke half-width in px. */
    fun digit(canvas: Canvas, ch: Char, x: Float, y: Float, w: Float, h: Float, alpha: Float): Float {
        // Heights morph every frame during a warp change: maps are kept per 16 px and stretched the last few.
        val key = Triple(ch, w.roundToInt().coerceAtLeast(2), ((h / 16f).roundToInt() * 16).coerceAtLeast(16))
        val map = cache.getOrPut(key) { build(ch, key.second, key.third) }
        val sx = w / key.second
        val sy = h / key.third
        dst.set(x - map.pad * sx, y - map.pad * sy, x + w + map.pad * sx, y + h + map.pad * sy)
        bitmapPaint.alpha = (alpha * 255).roundToInt()
        canvas.drawBitmap(map.bmp, null, dst, bitmapPaint)
        return map.ridge
    }

    /** A dot of radius [r]: its depth is a radial ramp, 0 on the edge. */
    fun dot(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val deep = Color.argb((255 * (r / maxPx).coerceAtMost(1f)).roundToInt(), 255, 255, 255)
        val plateau = if (r > maxPx) 1 - maxPx / r else 0f
        dotPaint.shader = RadialGradient(cx, cy, r, intArrayOf(deep, deep, Color.TRANSPARENT), floatArrayOf(0f, plateau, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, dotPaint)
    }

    /**
     * The map for [ch] filling [bw]×[bh], with a margin all round: a font's ink can run past its reported bounds, and
     * the outline must always have outside. Drawn from the outline path with the non-zero rule, as the digit is.
     */
    private fun build(ch: Char, bw: Int, bh: Int): Map {
        val pad = (maxOf(bw, bh) * 0.06f).roundToInt() + 2
        val bmp = Bitmap.createBitmap(bw + 2 * pad, bh + 2 * pad, Bitmap.Config.ALPHA_8)
        val str = ch.toString()
        glyph.getTextBounds(str, 0, 1, bounds)
        val path = Path().also { glyph.getTextPath(str, 0, 1, -bounds.left.toFloat(), -bounds.top.toFloat(), it) }
        path.fillType = Path.FillType.WINDING
        Canvas(bmp).apply {
            translate(pad.toFloat(), pad.toFloat())
            scale(bw / bounds.width().toFloat(), bh / bounds.height().toFloat())
            drawPath(path, glyph)
        }
        val stride = bmp.rowBytes
        val bytes = ByteBuffer.allocate(stride * bmp.height).also { bmp.copyPixelsToBuffer(it) }.array()
        val W = bmp.width
        val H = bmp.height
        val coverage = FloatArray(W * H) { (bytes[(it / W) * stride + it % W].toInt() and 0xFF) / 255f }
        val depth = DistanceField.inside(coverage, W, H, maxPx)
        val ridge = DistanceField.ridge(depth, W, H)
        DistanceField.smooth(depth, W, H)
        for (i in depth.indices) bytes[(i / W) * stride + i % W] = (depth[i] / maxPx * 255).roundToInt().toByte()
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return Map(bmp, ridge, pad)
    }
}
