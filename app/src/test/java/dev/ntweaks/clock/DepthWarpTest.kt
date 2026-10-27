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

    @Test fun timeAlwaysFourDigits() {
        assertEquals("07:05", DepthWarp.timeText(7, 5, true))
        assertEquals("07:35", DepthWarp.timeText(19, 35, false))
        assertEquals("12:05", DepthWarp.timeText(0, 5, false))
        assertEquals("00:05", DepthWarp.timeText(0, 5, true))
    }
}
