package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassParamsTest {
    @Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))

    // Height 50: a 6dp edge; Refraction 50 bends 4x its width (owner: "refraction is too low" at 2.5x); Curve 25
    // rounds the inner quarter; the pill's 0.5 chromatic aberration.
    @Test fun defaults() {
        val p = GlassParams.of(50, 3f)!!
        assertEquals(18f, p.bevelPx, 0.01f)
        assertEquals(72f, p.amountPx, 0.01f)
        assertEquals(0.25f, p.round, 0.001f)
        assertEquals(0.5f, p.dispersion, 0f)
    }

    @Test fun heightScalesTheEdge() = assertEquals(36f, GlassParams.of(100, 3f)!!.bevelPx, 0.01f)

    @Test fun refractionScalesTheBend() {
        assertEquals(0f, GlassParams.of(50, 3f, bend = 0)!!.amountPx, 0.01f)
        assertEquals(144f, GlassParams.of(50, 3f, bend = 100)!!.amountPx, 0.01f)
    }

    // Chromatic aberration 50 is the pill's 0.5 split; 0 turns it off, 100 doubles it.
    @Test fun splitIsTheDispersion() {
        assertEquals(0f, GlassParams.of(50, 3f, split = 0)!!.dispersion, 0f)
        assertEquals(1f, GlassParams.of(50, 3f, split = 100)!!.dispersion, 0f)
    }

    @Test fun curveIsTheRoundedShare() {
        assertEquals(0f, GlassParams.of(50, 3f, curve = 0)!!.round, 0f)
        assertEquals(1f, GlassParams.of(50, 3f, curve = 100)!!.round, 0f)
    }

    @Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))

    @Test fun bandFitsTheDistanceMap() = assertTrue(GlassParams.of(100, 3f)!!.bevelPx <= GlassParams.MAX_BEVEL_DP * 3f)

    // The bevel is a share of each glyph's own stroke, so thin fonts keep a flat face.
    @Test fun shareOfTheStroke() {
        assertEquals(0.45f, GlassParams.of(50, 3f)!!.share, 0.001f)
        assertEquals(0.9f, GlassParams.of(100, 3f)!!.share, 0.001f)
        assertEquals(0.009f, GlassParams.of(1, 3f)!!.share, 0.001f)
    }
}
