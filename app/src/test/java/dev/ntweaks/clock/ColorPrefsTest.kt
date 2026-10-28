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

    @Test fun liquidDefaultsOff() = assertEquals(0, ColorPrefs.read(emptyMap<String, Any>()).liquid)

    @Test fun liquidReads() = assertEquals(70, ColorPrefs.read(mapOf("clock_liquid" to 70)).liquid)

    @Test fun liquidOutOfRangeIsOff() {
        assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to -5)).liquid)
        assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to 300)).liquid)
        assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to "50")).liquid)
    }

    @Test fun liquidIsAClockKey() = assertTrue(dev.ntweaks.Keys.isClock("clock_liquid"))
}
