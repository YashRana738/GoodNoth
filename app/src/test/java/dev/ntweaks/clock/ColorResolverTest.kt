package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorResolverTest {
    private val WHITE = 0xFFFFFFFF.toInt()
    private val BLACK = 0xFF000000.toInt()
    private val M_D = 0xFFAABBCC.toInt()
    private val M_L = 0xFF112233.toInt()
    private val custom = ColorPrefs("custom", 0xFFFF0000.toInt(), 60, "white")

    @Test fun defaultKeepsNothing() = assertEquals(WHITE, ColorResolver.resolve(ColorPrefs("default", 0, 100, "white"), WHITE, true, false, M_D, M_L))
    @Test fun customWithAlpha() = assertEquals(0x99FF0000.toInt(), ColorResolver.resolve(custom, WHITE, true, false, M_D, M_L))
    @Test fun aodWhiteOverridesCustom() = assertEquals(0x99FFFFFF.toInt(), ColorResolver.resolve(custom, WHITE, true, true, M_D, M_L))
    @Test fun aodFollow() = assertEquals(0x99FF0000.toInt(), ColorResolver.resolve(custom.copy(aod = "follow"), WHITE, true, true, M_D, M_L))

    @Test fun monetByRegion() {
        val monet = ColorPrefs("monet", 0, 100, "white")
        assertEquals(M_D, ColorResolver.resolve(monet, WHITE, true, false, M_D, M_L))
        assertEquals(M_L, ColorResolver.resolve(monet, BLACK, false, false, M_D, M_L))
    }

    @Test fun recolorRewritesMonochrome() = assertEquals(0x99FF0000.toInt(), ColorResolver.recolor(custom, BLACK, false, false, M_D, M_L))
    @Test fun nonMonochromeUntouched() = assertEquals(0xFF808080.toInt(), ColorResolver.recolor(custom, 0xFF808080.toInt(), true, false, M_D, M_L))

    @Test fun glassIsFrostedWhite() = assertEquals(Ink.Glass(0xD9FFFFFF.toInt()),
        ColorResolver.ink(ColorPrefs("glass", 0, 100, "follow"), WHITE, true, false) { M_D })

    @Test fun glassFlattensOnAod() = assertEquals(Ink.Solid(0xD9FFFFFF.toInt()),
        ColorResolver.ink(ColorPrefs("glass", 0, 100, "follow"), WHITE, true, true) { M_D })

    @Test fun parseHex() {
        assertEquals(0xFFFF0000.toInt(), ColorResolver.parseHex("#ff0000"))
        assertEquals(0x80FF0000.toInt(), ColorResolver.parseHex("#80FF0000"))
        assertNull(ColorResolver.parseHex("#ff00"))
        assertNull(ColorResolver.parseHex("red"))
        assertNull(ColorResolver.parseHex("#gg0000"))
    }
}
