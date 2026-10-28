package dev.ntweaks.clock

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How far each pixel inside a shape is from its outline: an exact Euclidean distance transform (Felzenszwalb &
 * Huttenlocher), so contours inside keep the outline's shape and a squircle's bevel stays a squircle.
 */
object DistanceField {
    /** [coverage] (0..1, row-major [w]×[h]) to px from the outline, clamped to [max]; 0 outside, ½ on the edge pixel. */
    fun inside(coverage: FloatArray, w: Int, h: Int, max: Float): FloatArray {
        // Farther than any real squared distance, yet small enough that the parabola maths keeps every unit.
        val far = 2.0 * (w + h) * (w + h)
        val f = DoubleArray(w * h) { if (coverage[it] < 0.5f) 0.0 else far }
        val n = maxOf(w, h)
        val line = DoubleArray(n); val out = DoubleArray(n); val v = IntArray(n); val z = DoubleArray(n + 1)
        for (x in 0 until w) {
            for (y in 0 until h) line[y] = f[y * w + x]
            edt(line, h, out, v, z)
            for (y in 0 until h) f[y * w + x] = out[y]
        }
        for (y in 0 until h) {
            System.arraycopy(f, y * w, line, 0, w)
            edt(line, w, out, v, z)
            System.arraycopy(out, 0, f, y * w, w)
        }
        return FloatArray(w * h) { if (f[it] == 0.0) 0f else (sqrt(f[it]).toFloat() - 0.5f).coerceIn(0f, max) }
    }

    /**
     * Softens [d] (row-major [w]×[h]) in place with two 3-tap box passes each way. A distance transform of a pixel
     * mask steps one pixel at a time along curves; lit, those steps show as a comb on the rim.
     */
    fun smooth(d: FloatArray, w: Int, h: Int) {
        val tmp = FloatArray(d.size)
        repeat(2) {
            for (y in 0 until h) for (x in 0 until w) {
                val r = y * w
                tmp[r + x] = (d[r + maxOf(x - 1, 0)] + d[r + x] + d[r + minOf(x + 1, w - 1)]) / 3f
            }
            for (y in 0 until h) for (x in 0 until w) {
                d[y * w + x] = (tmp[maxOf(y - 1, 0) * w + x] + tmp[y * w + x] + tmp[minOf(y + 1, h - 1) * w + x]) / 3f
            }
        }
    }

    /**
     * A shape's typical stroke half-width from its depth [d] (row-major [w]×[h]): the median depth of its ridge, the
     * pixels at least as deep as their four neighbours. 0 for an empty shape.
     */
    fun ridge(d: FloatArray, w: Int, h: Int): Float {
        val r = ArrayList<Float>()
        for (y in 0 until h) for (x in 0 until w) {
            val v = d[y * w + x]
            if (v <= 0.5f) continue
            if (x > 0 && d[y * w + x - 1] > v || x < w - 1 && d[y * w + x + 1] > v) continue
            if (y > 0 && d[(y - 1) * w + x] > v || y < h - 1 && d[(y + 1) * w + x] > v) continue
            r += v
        }
        if (r.isEmpty()) return 0f
        r.sort()
        return r[r.size / 2]
    }

    /** [px] rounded to a 6% size step, so maps for nearby sizes are shared and stretched rather than rebuilt. */
    fun bucket(px: Float): Int {
        val k = round(ln(px.coerceAtLeast(2f)) / STEP)
        return exp(k * STEP).roundToInt().coerceAtLeast(2)
    }

    private val STEP = ln(1.06f)

    /** One dimension: [d] = squared distance to the nearest zero of [f], by the lower envelope of parabolas. */
    private fun edt(f: DoubleArray, n: Int, d: DoubleArray, v: IntArray, z: DoubleArray) {
        fun meet(q: Int, p: Int) = ((f[q] + q.toDouble() * q) - (f[p] + p.toDouble() * p)) / (2.0 * (q - p))
        var k = 0
        v[0] = 0; z[0] = Double.NEGATIVE_INFINITY; z[1] = Double.POSITIVE_INFINITY
        for (q in 1 until n) {
            var s = meet(q, v[k])
            while (s <= z[k]) { k--; s = meet(q, v[k]) }
            k++
            v[k] = q; z[k] = s; z[k + 1] = Double.POSITIVE_INFINITY
        }
        k = 0
        for (q in 0 until n) {
            while (z[k + 1] < q) k++
            val dq = (q - v[k]).toDouble()
            d[q] = dq * dq + f[v[k]]
        }
    }
}
