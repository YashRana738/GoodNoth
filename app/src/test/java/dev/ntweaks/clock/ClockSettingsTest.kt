package dev.ntweaks.clock

import dev.ntweaks.clock.ClockSettings.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSettingsTest {
    @Test fun migrateKeepsClockAndDate() = assertEquals(
        mapOf("clock_color" to -1, "date_pattern" to "EEEE"),
        ClockSettings.migrate(mapOf("clock_color" to -1, "date_pattern" to "EEEE", "sb_clock_pattern" to "",
            "clock_scale@NSEGMENTS" to 2f, "clock_dy" to 0.1f, "hide_widgets" to "on", "glass_version" to 5L)),
    )

    @Test fun migrateDropsGlass() = assertEquals("default", ClockSettings.migrate(mapOf("clock_color_mode" to "glass"))["clock_color_mode"])

    @Test fun customActiveNeedsDepthFace() {
        assertTrue(ClockSettings.customActive(true, """{"clockId":"NTWEAKS_DEPTH","axes":[]}"""))
        assertFalse(ClockSettings.customActive(true, """{"clockId":"DEFAULT"}"""))
        assertFalse(ClockSettings.customActive(true, null))
        assertFalse(ClockSettings.customActive(false, """{"clockId":"NTWEAKS_DEPTH"}"""))
    }

    @Test fun expandOnSavesStockFace() {
        val p = ClockSettings.onDone(Plan("""{"clockId":"NDOT_16b"}""", null, false, false), true, false)
        assertEquals("""{"clockId":"NDOT_16b"}""", p.stockFace)
        assertTrue(p.face!!.contains("NTWEAKS_DEPTH"))
        assertTrue(p.expand)
    }

    @Test fun expandOnTurnsWidgetExpandOff() =
        assertFalse(ClockSettings.onDone(Plan("""{"clockId":"DEFAULT"}""", null, false, true), true, false).widgetExpand)

    @Test fun expandStaysOnKeepsFace() {
        val before = Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"NDOT_16b"}""", true, false)
        assertEquals(before, ClockSettings.onDone(before, true, false))
    }

    @Test fun expandOffRestores() = assertEquals("""{"clockId":"NDOT_16b"}""",
        ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"NDOT_16b"}""", true, false), false, false).face)

    @Test fun removedStockFaceFallsBack() = assertTrue(
        ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"NSEGMENTS"}""", true, false), false, false)
            .face!!.contains("\"DEFAULT\""))

    @Test fun missingStockFaceFallsBack() = assertTrue(
        ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", null, true, false), false, false).face!!.contains("\"DEFAULT\""))

    @Test fun widgetExpandTurnsClockOff() {
        val p = ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"DEFAULT"}""", true, false), true, true)
        assertFalse(p.expand)
        assertTrue(p.widgetExpand)
        assertTrue(p.face!!.contains("DEFAULT"))
    }
}
