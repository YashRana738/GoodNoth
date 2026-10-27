package dev.ntweaks.clock

import dev.ntweaks.Keys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorPresetsTest {
    private val presets = ColorPresets.all(0xFF112233.toInt(), 0xFF445566.toInt())

    @Test fun presetsInSpecOrder() = assertEquals(
        listOf("default", "monet", "glass", "white", "red", "orange", "yellow", "green", "teal", "blue", "purple",
            "sunset", "ocean", "aurora", "candy", "violet", "monet_gradient"),
        presets.map { it.id },
    )

    @Test fun oceanSelectedWhenPrefsMatch() {
        val prefs = mapOf(
            Keys.CLOCK_COLOR_MODE to "gradient", Keys.CLOCK_COLOR to 0xFF00C6FF.toInt(),
            Keys.CLOCK_COLOR2 to 0xFF0072FF.toInt(), Keys.CLOCK_GRADIENT_DIR to "vertical", Keys.CLOCK_ALPHA to 80,
        )
        assertEquals("ocean", ColorPresets.selected(prefs, presets))
    }

    @Test fun editedGradientSelectsNothing() {
        val prefs = mapOf(
            Keys.CLOCK_COLOR_MODE to "gradient", Keys.CLOCK_COLOR to 0xFF00C6FF.toInt(),
            Keys.CLOCK_COLOR2 to 0xFF123456.toInt(), Keys.CLOCK_GRADIENT_DIR to "vertical",
        )
        assertNull(ColorPresets.selected(prefs, presets))
    }

    @Test fun defaultSelectedWhenUnset() = assertEquals("default", ColorPresets.selected(emptyMap<String, Any>(), presets))

    @Test fun monetGradientUsesGivenTones() {
        val p = presets.last()
        assertEquals(listOf(0xFF112233.toInt(), 0xFF445566.toInt()), p.swatch)
        assertEquals(0xFF445566.toInt(), p.values[Keys.CLOCK_COLOR2])
    }
}
