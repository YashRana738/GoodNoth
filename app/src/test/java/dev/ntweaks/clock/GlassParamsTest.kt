package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassParamsTest {
    @Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))

    // iOS's bevelled slab (owner's screenshot): a 5dp chamfer to a sharp crease, bending up to 3x its width at the
    // outline as iOS does (20/60); the pill's 0.5 chromatic aberration.
    @Test fun chamferAtFifty() {
        val p = GlassParams.of(50, 3f)!!
        assertEquals(15f, p.bevelPx, 0.01f)
        assertEquals(45f, p.amountPx, 0.01f)
        assertEquals(0.5f, p.dispersion, 0f)
    }

    @Test fun doubleAtHundred() = assertEquals(90f, GlassParams.of(100, 3f)!!.amountPx, 0.01f)

    @Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))

    @Test fun bandFitsTheDistanceMap() = assertTrue(GlassParams.of(100, 3f)!!.bevelPx <= GlassParams.MAX_BEVEL_DP * 3f)

    // The bevel is a share of each glyph's own stroke, so thin fonts keep a flat face.
    @Test fun shareOfTheStroke() {
        assertEquals(0.4f, GlassParams.of(50, 3f)!!.share, 0.001f)
        assertEquals(0.8f, GlassParams.of(100, 3f)!!.share, 0.001f)
        assertEquals(0.008f, GlassParams.of(1, 3f)!!.share, 0.001f)
    }
}
