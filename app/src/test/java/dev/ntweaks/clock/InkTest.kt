package dev.ntweaks.clock

import com.google.android.material.color.utilities.Hct
import org.junit.Assert.assertEquals
import org.junit.Test

class InkTest {
    private val WHITE = 0xFFFFFFFF.toInt()

    @Test fun gradientInkCarriesBothStopsWithAlpha() {
        val p = ColorPrefs("gradient", 0xFFFF5F6D.toInt(), 50, "white", 0xFFFFC371.toInt(), false)
        assertEquals(Ink.Gradient(0x80FF5F6D.toInt(), 0x80FFC371.toInt(), false), ColorResolver.ink(p, WHITE, true, false) { 0 })
    }

    @Test fun retiredGlassReadsAsDefault() = assertEquals("default", ColorPrefs.read(mapOf("clock_color_mode" to "glass")).mode)

    @Test fun transparencyIsTheAlpha() = assertEquals(Ink.Solid(0x33FF0000),
        ColorResolver.ink(ColorPrefs.read(mapOf("clock_color_mode" to "custom", "clock_color" to 0xFFFF0000.toInt(), "clock_glass_clear" to 80)), WHITE, true, false) { 0 })

    @Test fun neverFullyClear() = assertEquals(100, ColorPrefs.read(mapOf("clock_glass_clear" to 100)).alpha)

    @Test fun blurReads() = assertEquals(90, ColorPrefs.read(mapOf("clock_glass_blur" to 90)).blur)

    @Test fun gradientOnAodFollowUsesFirstColour() =
        assertEquals(Ink.Solid(0xFFFF5F6D.toInt()), ColorResolver.ink(ColorPrefs("gradient", 0xFFFF5F6D.toInt(), 100, "follow", 0xFF000000.toInt()), WHITE, true, true) { 0 })

    @Test fun accentMonetUsesSeedTone() {
        val c = ColorResolver.ink(ColorPrefs("monet", 0, 100, "white", monetSource = "accent", seed = 0xFF4285F4.toInt()), WHITE, true, false) { 0 }.color
        assertEquals(80.0, Hct.fromInt(c).tone, 1.0)
    }

    @Test fun wallpaperMonetUsesSystemAccent() =
        assertEquals(0xFFAABBCC.toInt(), ColorResolver.ink(ColorPrefs("monet", 0, 100, "white"), WHITE, true, false) { if (it) 0xFFAABBCC.toInt() else 0 }.color)
}
