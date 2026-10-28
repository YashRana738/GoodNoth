package dev.ntweaks.clock

import org.junit.Assert.assertEquals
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
}
