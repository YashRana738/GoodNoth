package dev.ntweaks.clock

import dev.ntweaks.clock.ClockSettings.Plan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSettingsTest {
    @Test fun staleKeysAreClockDateAndDepth() = assertEquals(
        setOf("clock_color", "clock_scale@DEFAULT", "date_pattern", "depth_weight", "hide_widgets", "glass_version"),
        ClockSettings.staleKeys(setOf("clock_color", "clock_scale@DEFAULT", "date_pattern", "depth_weight", "hide_widgets", "glass_version",
            "sb_clock_pattern", "shortcut_start")),
    )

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
