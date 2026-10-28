package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DepthWarpTest {
    // clock top at y=300 on screen, digits may be 100..800 px tall, 20 px gap above the subject
    private fun h(subjectTop: Int?) = DepthWarp.digitHeight(subjectTop, clockTop = 300, minH = 100, maxH = 800, gap = 20)

    @Test fun noSubjectUsesFullHeight() = assertEquals(800, h(null))
    @Test fun subjectFarBelowUsesFullHeight() = assertEquals(800, h(2000))
    @Test fun digitStopsAboveSubject() = assertEquals(480, h(800))
    @Test fun subjectTooHighKeepsMinimum() = assertEquals(100, h(350))

    @Test fun gapZeroReachesSubject() = assertEquals(500, DepthWarp.digitHeight(800, clockTop = 300, minH = 100, maxH = 800, gap = 0))

    @Test fun morphEnds() {
        assertEquals(300f, DepthWarp.morphHeight(300f, 800f, 0f))
        assertEquals(800f, DepthWarp.morphHeight(300f, 800f, 1f))
        assertEquals(550f, DepthWarp.morphHeight(300f, 800f, 0.5f))
        assertEquals(800f, DepthWarp.morphHeight(300f, 800f, 2f))
    }

    @Test fun minimumIsHalf() = assertEquals(0.5f, DepthWarp.MIN_FRACTION)

    @Test fun shortestDigitIsHalfTheSmallClockInEveryMode() {
        val half = (145 * 2.625f / 2).toInt() // half of the small clock's slot
        assertEquals(half, DepthWarp.minHeight(380, 2.625f))
        assertEquals(half, DepthWarp.minHeight(1800, 2.625f))
        assertEquals(120, DepthWarp.minHeight(120, 2.625f)) // never taller than the clock
    }

    @Test fun clearance() {
        assertEquals(1f, DepthWarp.clearance(null, clockTop = 300, height = 800, gap = 20))
        assertEquals(0.6f, DepthWarp.clearance(800, clockTop = 300, height = 800, gap = 20))
        assertEquals(-0.125f, DepthWarp.clearance(200, clockTop = 300, height = 800, gap = 0)) // subject above the clock
    }

    @Test fun timeAlwaysFourDigits() {
        assertEquals("07:05", DepthWarp.timeText(7, 5, true))
        assertEquals("07:35", DepthWarp.timeText(19, 35, false))
        assertEquals("12:05", DepthWarp.timeText(0, 5, false))
        assertEquals("00:05", DepthWarp.timeText(0, 5, true))
    }
}
