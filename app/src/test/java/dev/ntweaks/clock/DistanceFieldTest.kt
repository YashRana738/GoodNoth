package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceFieldTest {
    /** A [side]-px square of full coverage centred in a [size] field. */
    private fun square(size: Int, side: Int): FloatArray {
        val o = (size - side) / 2
        return FloatArray(size * size) { i -> if (i % size in o until o + side && i / size in o until o + side) 1f else 0f }
    }

    @Test fun outsideIsZero() = assertEquals(0f, DistanceField.inside(square(41, 21), 41, 41, 50f)[0], 0f)

    @Test fun edgePixelIsHalf() = assertEquals(0.5f, DistanceField.inside(square(41, 21), 41, 41, 50f)[10 * 41 + 20], 0.01f)

    @Test fun centreIsHalfTheSide() = assertEquals(10.5f, DistanceField.inside(square(41, 21), 41, 41, 50f)[20 * 41 + 20], 0.01f)

    @Test fun clampsAtMax() = assertEquals(4f, DistanceField.inside(square(41, 21), 41, 41, 4f)[20 * 41 + 20], 0f)

    // Contours stay the outline's shape: 5 px in from a corner on the diagonal is as deep as 5 px in from an edge.
    // A blur would make it shallower there, which is what rounded the squircle corners.
    @Test fun cornersStaySquare() {
        val d = DistanceField.inside(square(41, 21), 41, 41, 50f)
        assertEquals(d[15 * 41 + 20], d[15 * 41 + 15], 0.01f)
    }

    @Test fun smoothKeepsAFlatField() {
        val d = FloatArray(25) { 3f }
        DistanceField.smooth(d, 5, 5)
        d.forEach { assertEquals(3f, it, 0.001f) }
    }

    // A staircase contour: one column one step deeper than its neighbour. Smoothing pulls them together.
    @Test fun smoothSoftensASteps() {
        val d = FloatArray(10 * 10) { i -> if (i % 10 < 5) 2f else 3f }
        DistanceField.smooth(d, 10, 10)
        assertTrue(d[5 * 10 + 5] - d[5 * 10 + 4] < 0.5f)
    }

    // Any shape, not just a centred square: every inside pixel matches a brute-force search for the nearest outside one.
    @Test fun matchesBruteForceOnRandomShapes() {
        val rnd = java.util.Random(7)
        repeat(20) {
            val w = 5 + rnd.nextInt(30); val h = 5 + rnd.nextInt(60)
            val cov = FloatArray(w * h) { i -> if (i % w == 0 || i / w == 0 || rnd.nextInt(5) > 0) 0f.let { z -> if (i % w == 0 || i / w == 0) z else 1f } else 0f }
            val d = DistanceField.inside(cov, w, h, 1000f)
            for (i in cov.indices) {
                if (cov[i] < 0.5f) { assertEquals(0f, d[i], 0f); continue }
                var best = Double.MAX_VALUE
                for (j in cov.indices) if (cov[j] < 0.5f) {
                    val dx = (i % w - j % w).toDouble(); val dy = (i / w - j / w).toDouble()
                    best = minOf(best, dx * dx + dy * dy)
                }
                assertEquals("pixel $i of ${w}x$h", Math.sqrt(best).toFloat() - 0.5f, d[i], 0.001f)
            }
        }
    }

    // A tall solid bar with outside only at the very top and bottom rows and the left column, like a stem.
    @Test fun tallStemHasDepth() {
        val w = 12; val h = 200
        val cov = FloatArray(w * h) { i -> if (i % w == 0 || i / w == 0 || i / w == h - 1) 0f else 1f }
        val d = DistanceField.inside(cov, w, h, 1000f)
        assertEquals(5.5f, d[100 * w + 6], 0.001f)
    }

    // A glyph's stroke half-width: the typical depth along its ridges, whatever the font.
    @Test fun ridgeOfABarIsHalfItsWidth() {
        val w = 40; val h = 120
        val c = FloatArray(w * h) { val x = it % w; val y = it / w; if (x in 10 until 30 && y in 10 until 110) 1f else 0f }
        val r = DistanceField.ridge(DistanceField.inside(c, w, h, 100f), w, h)
        assertTrue("ridge $r", r in 9f..10.5f)
    }

    @Test fun ridgeFollowsTheMainStroke() {
        // A long 20 px bar with a short 40 px block on it: most of the ridge is the bar's.
        val w = 80; val h = 300
        val c = FloatArray(w * h) { val x = it % w; val y = it / w
            if ((x in 10 until 30 && y in 10 until 290) || (x in 10 until 50 && y in 10 until 50)) 1f else 0f }
        val r = DistanceField.ridge(DistanceField.inside(c, w, h, 100f), w, h)
        assertTrue("ridge $r", r in 9f..11f)
    }

    @Test fun emptyShapeHasNoRidge() = assertEquals(0f, DistanceField.ridge(FloatArray(100), 10, 10), 0f)

    // Maps are kept per size bucket so a digit being resized or warped doesn't rebuild every frame.
    @Test fun nearbySizesShareABucket() = assertEquals(DistanceField.bucket(100f), DistanceField.bucket(102f))

    @Test fun distinctSizesDoNot() = assertTrue(DistanceField.bucket(100f) != DistanceField.bucket(110f))

    @Test fun bucketIsCloseToTheSize() {
        for (v in listOf(3f, 57f, 230f, 1117f)) assertEquals(v, DistanceField.bucket(v).toFloat(), v * 0.035f + 0.5f)
    }
}
