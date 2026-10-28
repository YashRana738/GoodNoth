package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlassParamsTest {
    @Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))

    @Test fun edgeBandAtFifty() {
        val p = GlassParams.of(50, 3f)!!
        assertEquals(36f, p.bevelPx, 0.01f)   // 12dp band at the edge
        assertEquals(60f, p.amountPx, 0.01f)  // 20dp bend
        assertEquals(0.4f, p.dispersion, 0f)
    }

    @Test fun doubleAtHundred() = assertEquals(120f, GlassParams.of(100, 3f)!!.amountPx, 0.01f)

    @Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))

    @Test fun bandFitsTheDistanceMap() = assertEquals(GlassParams.MAX_BEVEL_DP * 3f, GlassParams.of(100, 3f)!!.bevelPx, 0.01f)
}
