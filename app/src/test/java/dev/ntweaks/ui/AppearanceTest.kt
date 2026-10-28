package dev.ntweaks.ui

import dev.ntweaks.ui.theme.ACCENTS
import dev.ntweaks.ui.theme.Appearance
import dev.ntweaks.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {
    @Test fun defaultsWhenEmpty() = assertEquals(Appearance(), Appearance.read(emptyMap<String, Any>()))

    @Test fun roundTrips() {
        val a = Appearance(ThemeMode.DARK, 0xFF34C759.toInt(), floatingBar = false, glass = false)
        assertEquals(a, Appearance.read(a.toMap()))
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
