package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockStyleTest {
    private val defaults = ClockStyle(1.0f, 0f, 0f, FontSpec.DEFAULT, 600, true, 0, "slide", "auto")

    @Test fun emptyPrefsGiveDefaults() {
        assertEquals(defaults, ClockStyle.read(emptyMap<String, Any>(), "NSEGMENTS"))
        assertEquals(2.2f, ClockStyle.read(emptyMap<String, Any>(), "NTWEAKS_DEPTH").scale)
    }

    @Test fun eachKeyRead() {
        val all = mapOf(
            "clock_scale" to 1.5f, "clock_dx" to -0.1f, "clock_dy" to 0.2f, "clock_font" to "bundled:Outfit",
            "clock_weight" to 300, "clock_warp" to false, "clock_gap" to 12, "clock_anim" to "roll", "hide_widgets" to "off",
        )
        assertEquals(
            ClockStyle(1.5f, -0.1f, 0.2f, FontSpec.Bundled("Outfit"), 300, false, 12, "roll", "off"),
            ClockStyle.read(all, "NTWEAKS_DEPTH"),
        )
    }

    @Test fun garbageFallsBack() {
        val all = mapOf(
            "clock_scale" to 9f, "clock_dx" to "x", "clock_weight" to 50, "clock_anim" to "spin",
            "hide_widgets" to 3, "clock_gap" to 60, "clock_warp" to "yes",
        )
        assertEquals(defaults, ClockStyle.read(all, "NSEGMENTS"))
    }

    @Test fun widthIsPerFace() {
        assertEquals(0.6f, ClockStyle.read(mapOf("clock_width@NTWEAKS_DEPTH" to 0.6f), "NTWEAKS_DEPTH").width)
        assertEquals(1f, ClockStyle.read(mapOf("clock_width@NTWEAKS_DEPTH" to 0.6f), "NTWEAKS_DOT_SECONDS").width)
        assertEquals(1f, ClockStyle.read(mapOf("clock_width@NTWEAKS_DEPTH" to 2f), "NTWEAKS_DEPTH").width)
    }

    @Test fun oldDepthWeightIgnored() =
        assertEquals(600, ClockStyle.read(mapOf("depth_weight" to 300), "NTWEAKS_DEPTH").weight)

    @Test fun fontSpecParses() {
        assertEquals(FontSpec.Bundled("Outfit"), FontSpec.parse("bundled:Outfit"))
        assertEquals(FontSpec.System("RobotoFlex-Regular.ttf"), FontSpec.parse("system:RobotoFlex-Regular.ttf"))
        assertEquals(FontSpec.Imported("font_my.ttf"), FontSpec.parse("file:font_my.ttf"))
        assertEquals(FontSpec.DEFAULT, FontSpec.parse(null))
    }

    @Test fun unknownPrefixIsDefault() {
        assertEquals(FontSpec.DEFAULT, FontSpec.parse("http:x"))
        assertEquals(FontSpec.DEFAULT, FontSpec.parse("bundled:"))
    }

    @Test fun fontSpecRoundTrips() = listOf(FontSpec.Bundled("Manrope"), FontSpec.System("a.otf"), FontSpec.Imported("font_b.ttf"))
        .forEach { assertEquals(it, FontSpec.parse(it.encode())) }

    @Test fun widgetsRule() {
        assertTrue(hidesWidgets("on", "NSEGMENTS", 0, 800))
        assertFalse(hidesWidgets("off", "NTWEAKS_DEPTH", 900, 800))
        assertTrue(hidesWidgets("auto", "NTWEAKS_DEPTH", 0, 800))
        assertTrue(hidesWidgets("auto", "NSEGMENTS", 900, 800))
        assertFalse(hidesWidgets("auto", "NSEGMENTS", 700, 800))
    }

    @Test fun blurAnimationAccepted() = assertEquals("blur", ClockStyle.read(mapOf("clock_anim" to "blur"), null).anim)

    @Test fun layoutIsPerFace() {
        val all = mapOf("clock_scale@NSEGMENTS" to 1.4f, "clock_dy@NSEGMENTS" to 0.1f, "clock_scale" to 3f)
        assertEquals(1.4f, ClockStyle.read(all, "NSEGMENTS").scale)
        assertEquals(0.1f, ClockStyle.read(all, "NSEGMENTS").dy)
        assertEquals(1.0f, ClockStyle.read(all, "DEFAULT").scale)
    }

    @Test fun legacyLayoutBelongsToDepth() {
        val all = mapOf("clock_scale" to 3f, "clock_dx" to 0.1f)
        assertEquals(3f, ClockStyle.read(all, "NTWEAKS_DEPTH").scale)
        assertEquals(0.1f, ClockStyle.read(all, "NTWEAKS_DEPTH").dx)
        assertEquals(0f, ClockStyle.read(all, "GRAPHIC").dx)
    }

    @Test fun perFaceKeysAreClockKeys() {
        assertEquals("clock_scale@GRAPHIC", dev.ntweaks.Keys.perFace(dev.ntweaks.Keys.CLOCK_SCALE, "GRAPHIC"))
        assertEquals(true, dev.ntweaks.Keys.isClock("clock_dx@GRAPHIC"))
        assertEquals(false, dev.ntweaks.Keys.isClock("date_show"))
    }
}
