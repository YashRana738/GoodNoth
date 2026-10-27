package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockBoxTest {
    private val box = Frame(0f, 100f, 1000f, 500f)
    private val clear = { _: Frame -> 1f }

    @Test fun defaultFillsBox() = assertEquals(box, ClockBox.frame(box, ClockBox.Layout()))

    @Test fun narrowStaysCentred() = assertEquals(Frame(250f, 100f, 750f, 300f), ClockBox.frame(box, ClockBox.Layout(scale = 0.5f, width = 0.5f)))

    @Test fun validInsideOnly() {
        assertTrue(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.5f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.6f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.2f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(width = 0.3f, dx = 0.3f), clear)) // centre at 0.8 of the width
        assertFalse(ClockBox.valid(box, ClockBox.Layout(), { 0.4f }))
    }

    @Test fun readsLayoutKeys() = assertEquals(ClockBox.Layout(0.1f, 0.2f, 0.5f, 0.6f),
        ClockBox.read(mapOf("clock_dx" to 0.1f, "clock_dy" to 0.2f, "clock_scale" to 0.5f, "clock_width" to 0.6f)))

    @Test fun readIgnoresOutOfRange() = assertEquals(ClockBox.Layout(), ClockBox.read(mapOf("clock_scale" to 3f, "clock_width" to 0.1f, "clock_dx" to "x")))


    /** Phone 2 (420dpi): date row ends at 251, stock clock and widgets end at 1124. */
    @Test fun boxCoversStockClockAndWidgets() = assertEquals(1125f, ClockBox.bottom(251f, 2.625f), 1f)
}
