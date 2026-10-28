package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorPrefsTest {
    @Test fun readsGradient() {
        val p = ColorPrefs.read(mapOf("clock_color_mode" to "gradient", "clock_color" to 0xFFFF5F6D.toInt(), "clock_color2" to 0xFFFFC371.toInt(), "clock_gradient_dir" to "horizontal"))
        assertEquals("gradient", p.mode)
        assertEquals(0xFFFFC371.toInt(), p.color2)
        assertFalse(p.vertical)
    }

    @Test fun unknownModeIsDefault() = assertEquals("default", ColorPrefs.read(mapOf("clock_color_mode" to "neon")).mode)

    @Test fun monetSeedDefaults() {
        val p = ColorPrefs.read(emptyMap<String, Any>())
        assertEquals("wallpaper", p.monetSource)
        assertEquals(0xFF4285F4.toInt(), p.seed)
    }

    @Test fun liquidOffOutsideGlassMode() {
        assertEquals(0, ColorPrefs.read(emptyMap<String, Any>()).liquid)
        assertEquals(0, ColorPrefs.read(mapOf("clock_color_mode" to "custom", "clock_liquid" to 70)).liquid)
    }

    @Test fun glassIsAColourMode() = assertEquals("glass", ColorPrefs.read(mapOf("clock_color_mode" to "glass")).mode)

    @Test fun glassStrengthDefaultsToFifty() = assertEquals(50, ColorPrefs.read(mapOf("clock_color_mode" to "glass")).liquid)

    @Test fun glassReadsStrength() = assertEquals(70, ColorPrefs.read(mapOf("clock_color_mode" to "glass", "clock_liquid" to 70)).liquid)

    @Test fun glassBadStrengthIsDefault() {
        for (bad in listOf<Any>(-5, 0, 300, "50")) assertEquals(50, ColorPrefs.read(mapOf("clock_color_mode" to "glass", "clock_liquid" to bad)).liquid)
    }

    @Test fun glassIgnoresTransparency() = assertEquals(100, ColorPrefs.read(mapOf("clock_color_mode" to "glass", "clock_glass_clear" to 41)).alpha)

    @Test fun glassFrostDefaultsClear() = assertEquals(0, ColorPrefs.read(mapOf("clock_color_mode" to "glass")).frost)

    @Test fun glassReadsFrost() = assertEquals(40, ColorPrefs.read(mapOf("clock_color_mode" to "glass", "clock_frost" to 40)).frost)

    @Test fun badFrostIsClear() {
        for (bad in listOf<Any>(-1, 101, "40")) assertEquals(0, ColorPrefs.read(mapOf("clock_color_mode" to "glass", "clock_frost" to bad)).frost)
    }

    @Test fun frostIsAClockKey() = assertTrue(dev.ntweaks.Keys.isClock("clock_frost"))

    private val glass = mapOf("clock_color_mode" to "glass")

    // The liquid glass page: curve 25 sits between the creased chamfer and the fully rounded edge the owner rejected.
    @Test fun glassPageDefaults() {
        val c = ColorPrefs.read(glass)
        assertEquals(50, c.bend)
        assertEquals(25, c.curve)
        assertEquals(-1, c.tint)
        assertEquals(0, c.tintAmount)
        assertEquals(0, c.white)
        assertEquals(50, c.split)
    }

    @Test fun splitReadsAndValidates() {
        assertEquals(0, ColorPrefs.read(glass + mapOf("clock_liquid_split" to 0)).split)
        assertEquals(50, ColorPrefs.read(glass + mapOf("clock_liquid_split" to -3)).split)
        assertTrue(dev.ntweaks.Keys.isClock("clock_liquid_split"))
    }

    @Test fun whiteReadsAndValidates() {
        assertEquals(40, ColorPrefs.read(glass + mapOf("clock_liquid_white" to 40)).white)
        assertEquals(0, ColorPrefs.read(glass + mapOf("clock_liquid_white" to 101)).white)
        assertTrue(dev.ntweaks.Keys.isClock("clock_liquid_white"))
    }

    @Test fun glassPageReads() {
        val c = ColorPrefs.read(glass + mapOf("clock_liquid_bend" to 80, "clock_liquid_curve" to 0, "clock_liquid_tint" to 0xFF336699.toInt(), "clock_liquid_tint_amount" to 30))
        assertEquals(80, c.bend)
        assertEquals(0, c.curve)
        assertEquals(0xFF336699.toInt(), c.tint)
        assertEquals(30, c.tintAmount)
    }

    @Test fun glassPageBadValuesAreDefaults() {
        for (bad in listOf<Any>(-1, 101, "50")) {
            val c = ColorPrefs.read(glass + mapOf("clock_liquid_bend" to bad, "clock_liquid_curve" to bad, "clock_liquid_tint_amount" to bad))
            assertEquals(50, c.bend)
            assertEquals(25, c.curve)
            assertEquals(0, c.tintAmount)
        }
    }

    @Test fun glassPageKeysAreClockKeys() {
        for (k in listOf("clock_liquid_bend", "clock_liquid_curve", "clock_liquid_tint", "clock_liquid_tint_amount")) assertTrue(k, dev.ntweaks.Keys.isClock(k))
    }

    @Test fun liquidIsAClockKey() = assertTrue(dev.ntweaks.Keys.isClock("clock_liquid"))

    @Test fun tiltDefaultsOnAndReads() {
        assertTrue(ColorPrefs.read(glass).tilt)
        assertFalse(ColorPrefs.read(glass + mapOf("clock_liquid_tilt" to false)).tilt)
        assertTrue(dev.ntweaks.Keys.isClock("clock_liquid_tilt"))
    }
}
