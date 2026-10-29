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
 * a squircle's bevel stays a squircle), built at half size once per digit and 6% size step ([DistanceField.bucket]),
 * then drawn wherever and however the digit itself is. The sharp outline comes from the font itself (the clip), so
 * the depth can be coarser. Each map also knows its glyph's stroke half-width ([DistanceField.ridge]).
 */
class GlyphDepth(typeface: Typeface, density: Float) {
    val maxPx = GlassParams.MAX_BEVEL_DP * density
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = 100f; color = Color.WHITE }
    private val bounds = Rect()
    private val dst = RectF()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private class Map(val bmp: Bitmap, val ridge: Float, val pad: Int)
    // ponytail: 24 maps of ~70 KB; a minute change, a warp or a resize adds a few per 6% of size
    private val cache = object : LinkedHashMap<Triple<Char, Int, Int>, Map>(24, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Triple<Char, Int, Int>, Map>) = size > 24
    }

    /** [ch]'s depth stretched over the [w]×[h] box at ([x], [y]), at [alpha]; returns its stroke half-width in px. */
    fun digit(canvas: Canvas, ch: Char, x: Float, y: Float, w: Float, h: Float, alpha: Float, reuse: Boolean = false): Float {
        // Sizes change every frame while warping or resizing: maps are kept per 6% step and stretched in between.
        val key = Triple(ch, DistanceField.bucket(w), DistanceField.bucket(h))
        val map = cache[key]
            ?: (if (reuse) cache.entries.lastOrNull { it.key.first == ch }?.value else null)
            ?: cache.getOrPut(key) { build(ch, key.second, key.third) }
        val kx = w / (map.bmp.width - 2 * map.pad) // screen px per map px
        val ky = h / (map.bmp.height - 2 * map.pad)
        dst.set(x - map.pad * kx, y - map.pad * ky, x + w + map.pad * kx, y + h + map.pad * ky)
        bitmapPaint.alpha = (alpha * 255).roundToInt()
        canvas.drawBitmap(map.bmp, null, dst, bitmapPaint)
        return map.ridge * (kx + ky) / 2
    }

    /** A dot of radius [r]: its depth is a radial ramp, 0 on the edge. */
    fun dot(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val deep = Color.argb((255 * (r / maxPx).coerceAtMost(1f)).roundToInt(), 255, 255, 255)
        val plateau = if (r > maxPx) 1 - maxPx / r else 0f
        dotPaint.shader = RadialGradient(cx, cy, r, intArrayOf(deep, deep, Color.TRANSPARENT), floatArrayOf(0f, plateau, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, dotPaint)
    }

    /**
     * The map for [ch] filling a [w]×[h] box, at half size with a margin all round: a font's ink can run past its reported bounds, and
     * the outline must always have outside. Drawn from the outline path with the non-zero rule, as the digit is.
     */
    private fun build(ch: Char, w: Int, h: Int): Map {
        val bw = (w + 1) / 2
        val bh = (h + 1) / 2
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
        val max = maxPx * bw / w // in the map's own px
        val depth = DistanceField.inside(coverage, W, H, max)
        val ridge = DistanceField.ridge(depth, W, H)
        DistanceField.smooth(depth, W, H)
        for (i in depth.indices) bytes[(i / W) * stride + i % W] = (depth[i] / max * 255).roundToInt().toByte()
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))
        return Map(bmp, ridge, pad)
    }
}
