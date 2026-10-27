package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DateStyleTest {
    @Test fun defaults() = assertEquals(DateStyle(true, "", false, "stock", 100, "stock", -1), DateStyle.read(emptyMap<String, Any>()))
    @Test fun invalidDatePatternFallsBackToStock() = assertEquals("", DateStyle.read(mapOf("date_pattern" to "EEE '")).pattern)
    @Test fun sizeOutOfRangeIsDefault() = assertEquals(100, DateStyle.read(mapOf("date_size" to 300)).sizePct)
}
