package dev.ntweaks.ui

import dev.ntweaks.ui.theme.ACCENTS
import dev.ntweaks.ui.theme.Appearance
import dev.ntweaks.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode

class AppearanceTest {
    @Test fun defaultsWhenEmpty() = assertEquals(Appearance(), Appearance.read(emptyMap<String, Any>()))

    @Test fun roundTrips() {
        val a = Appearance(ThemeMode.DARK, 0xFF34C759.toInt(), floatingBar = false, glass = false)
        assertEquals(a, Appearance.read(a.toMap()))
    }

    @Test fun roundTripsKernelSuOptions() {
        val a = Appearance(
            monet = false, style = ThemePaletteStyle.Vibrant, spec = ThemeColorSpec.Spec2021, blur = false,
            predictiveBack = false, pager = PagerInterceptionMode.TapToHalt, pageScale = 0.9f,
        )
        assertEquals(a, Appearance.read(a.toMap()))
    }

    @Test fun kernelSuDefaults() {
        val a = Appearance()
        assertTrue(a.monet)
        assertEquals(ThemePaletteStyle.TonalSpot, a.style)
        assertEquals(ThemeColorSpec.Spec2025, a.spec)
        assertEquals(PagerInterceptionMode.CrossAxisInterceptor, a.pager)
        assertEquals(1f, a.pageScale)
    }

    @Test fun unknownStyleAndOutOfRangeScaleFallBack() {
        val a = Appearance.read(mapOf("palette_style" to "Plaid", "page_scale" to 3f))
        assertEquals(ThemePaletteStyle.TonalSpot, a.style)
        assertEquals(1.1f, a.pageScale)
    }

    @Test fun monetHasNoAccentKey() = assertNull(Appearance().toMap()["accent"])

    @Test fun unknownModeFallsBackToSystem() =
        assertEquals(ThemeMode.SYSTEM, Appearance.read(mapOf("theme_mode" to "PURPLE")).mode)

    @Test fun isDarkFollowsMode() {
        assertTrue(Appearance(ThemeMode.SYSTEM).isDark(systemDark = true))
        assertFalse(Appearance(ThemeMode.SYSTEM).isDark(systemDark = false))
        assertFalse(Appearance(ThemeMode.LIGHT).isDark(systemDark = true))
        assertTrue(Appearance(ThemeMode.DARK).isDark(systemDark = false))
    }

    @Test fun accentsExcludeWhite() {
        assertTrue(ACCENTS.isNotEmpty())
        assertTrue(ACCENTS.none { it.swatch[0] == 0xFFFFFFFF.toInt() })
    }
}
