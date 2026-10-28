package dev.ntweaks.clock

import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockSettings.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockSettingsTest {
    @Test fun staleKeysAreClockDateAndDepth() = assertEquals(
        setOf("clock_color", "clock_scale@DEFAULT", "date_pattern", "depth_weight", "hide_widgets", "glass_version"),
        ClockSettings.staleKeys(setOf("clock_color", "clock_scale@DEFAULT", "date_pattern", "depth_weight", "hide_widgets", "glass_version",
            "sb_clock_pattern", "shortcut_start")),
    )

    @Test fun modeNeedsDepthFace() {
        val depth = """{"clockId":"NTWEAKS_DEPTH","axes":[]}"""
        assertEquals(Mode.SMALL, ClockSettings.mode(0, depth))
        assertEquals(Mode.STATIC, ClockSettings.mode(1, depth))
        assertEquals(Mode.DYNAMIC, ClockSettings.mode(2, depth))
        assertEquals(Mode.SMALL, ClockSettings.mode(7, depth))
        assertNull(ClockSettings.mode(1, """{"clockId":"DEFAULT"}"""))
        assertNull(ClockSettings.mode(1, null))
    }

    @Test fun modeForFaceId() {
        assertEquals(Mode.DYNAMIC, ClockSettings.modeFor(2, FaceList.DEPTH))
        assertEquals(Mode.SMALL, ClockSettings.modeFor(0, FaceList.DEPTH))
        assertNull(ClockSettings.modeFor(2, "NSEGMENTS"))
        assertNull(ClockSettings.modeFor(0, null))
    }

    @Test fun onlyStaticAndDynamicExpand() {
        assertFalse(Mode.SMALL.expanded)
        assertTrue(Mode.STATIC.expanded)
        assertTrue(Mode.DYNAMIC.expanded)
    }

    @Test fun isClockAcceptsModeKeys() {
        assertTrue(Keys.isClock("clock_scale@static"))
        assertTrue(Keys.isClock("clock_dx@small"))
        assertTrue(Keys.isClock("clock_color"))
        assertFalse(Keys.isClock("clock_color@static"))
        assertFalse(Keys.isClock("clock_scale@other"))
    }
}
