package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassParamsTest {
    @Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))

    // iOS's glass clock (owner's screenshot): sharp at the outline, curving smoothly into the face over 6dp, bending
    // 3x that at the outline as iOS does (20/60); the pill's 0.5 chromatic aberration.
    @Test fun edgeAtFifty() {
        val p = GlassParams.of(50, 3f)!!
        assertEquals(18f, p.bevelPx, 0.01f)
        assertEquals(54f, p.amountPx, 0.01f)
        assertEquals(0.5f, p.dispersion, 0f)
    }

    @Test fun doubleAtHundred() = assertEquals(108f, GlassParams.of(100, 3f)!!.amountPx, 0.01f)

    @Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))

    @Test fun bandFitsTheDistanceMap() = assertTrue(GlassParams.of(100, 3f)!!.bevelPx <= GlassParams.MAX_BEVEL_DP * 3f)

    // The bevel is a share of each glyph's own stroke, so thin fonts keep a flat face.
    @Test fun shareOfTheStroke() {
        assertEquals(0.45f, GlassParams.of(50, 3f)!!.share, 0.001f)
        assertEquals(0.9f, GlassParams.of(100, 3f)!!.share, 0.001f)
        assertEquals(0.009f, GlassParams.of(1, 3f)!!.share, 0.001f)
    }

    // The face is a pane, not a hole: always a slight blur (Kyant's glass clock blurs 2dp), Frost adds the rest.
    @Test fun faceAlwaysSlightlyBlurred() {
        assertEquals(5, GlassParams.blur(0))
        assertEquals(100, GlassParams.blur(100))
        assertEquals(5, GlassParams.blur(-3))
    }
}
