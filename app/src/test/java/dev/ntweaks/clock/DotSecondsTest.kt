package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DotSecondsTest {
    @Test fun litCount() {
        assertEquals(1, DotSeconds.litCount(0))
        assertEquals(60, DotSeconds.litCount(59))
    }

    @Test fun timeText() {
        assertEquals("08:35", DotSeconds.timeText(8, 35, true))
        assertEquals("8:35", DotSeconds.timeText(20, 35, false))
        assertEquals("12:05", DotSeconds.timeText(0, 5, false))
    }
}
