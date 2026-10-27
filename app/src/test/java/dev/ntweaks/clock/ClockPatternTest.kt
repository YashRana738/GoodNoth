package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ClockPatternTest {
    @Before
    fun utc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @Test
    fun validity() {
        assertTrue(ClockPattern.isValid("HH:mm:ss"))
        assertFalse(ClockPattern.isValid("HH:mm 'x"))
        assertFalse(ClockPattern.isValid(""))
    }

    @Test
    fun seconds() {
        assertTrue(ClockPattern.hasSeconds("h:mm:ss a"))
        assertFalse(ClockPattern.hasSeconds("EEE h:mm"))
        assertFalse(ClockPattern.hasSeconds("HH:mm 's'"))
    }

    @Test
    fun format() {
        assertNull(ClockPattern.format("", Date(0), Locale.US))
        assertNull(ClockPattern.format("HH:mm 'x", Date(0), Locale.US))
        assertEquals("00:00", ClockPattern.format("HH:mm", Date(0), Locale.US))
    }
}
