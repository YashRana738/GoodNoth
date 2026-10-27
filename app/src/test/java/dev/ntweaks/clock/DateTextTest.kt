package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

class DateTextTest {
    private val tue = GregorianCalendar(2026, Calendar.OCTOBER, 27).time
    private fun style(p: String) = DateStyle.read(mapOf("date_pattern" to p))

    @Test fun stockKeepsNothingsText() = assertEquals("Tue, 27 Oct", DateText.text(DateStyle.read(emptyMap<String, Any>()), "Tue, 27 Oct", tue, Locale.UK).toString())
    @Test fun customPattern() = assertEquals("Tuesday 27 October", DateText.text(style("EEEE d MMMM"), "x", tue, Locale.UK).toString())
    @Test fun capsUppercasesStockToo() = assertEquals("TUE, 27 OCT", DateText.text(DateStyle.read(mapOf("date_caps" to true)), "Tue, 27 Oct", tue, Locale.UK).toString())
}
