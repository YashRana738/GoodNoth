package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlassParamsTest {
    @Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))

    @Test fun bubbleValuesAtFifty() {
        val p = GlassParams.of(50, 3f)!!
        assertEquals(30f, p.bevelPx, 0.01f)
        assertEquals(42f, p.amountPx, 0.01f)
        assertEquals(0.5f, p.dispersion, 0f)
        assertEquals(0.15f, p.tintAlpha, 0f)
    }

    @Test fun doubleAtHundred() = assertEquals(84f, GlassParams.of(100, 3f)!!.amountPx, 0.01f)

    @Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))
}
