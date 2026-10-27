package dev.ntweaks.clock

import dev.ntweaks.clock.EditorGeometry.Area
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorGeometryTest {
    // 1080 x 2412 screen; clock 1080 x 400 at y 300 (dx = dy = 0); it may move inside 0,126 .. 1080,2000.
    private val clock = Area(0, 300, 1080, 700)
    private val allowed = Area(0, 126, 1080, 2000)

    @Test fun dragMoves() {
        val narrow = Area(200, 300, 880, 700)
        val (dx, dy) = EditorGeometry.drag(108f, 0f, narrow, allowed, 1080, 2412, 0f, 0f)
        assertEquals(0.1f, dx, 1e-6f)
        assertEquals(0f, dy, 1e-6f)
    }

    @Test fun dragClampsToArea() {
        val (_, dy) = EditorGeometry.drag(0f, -1000f, clock, allowed, 1080, 2412, 0f, 0f)
        assertEquals(-174f / 2412, dy, 1e-6f) // top stops at 126
        val (dx, _) = EditorGeometry.drag(500f, 0f, clock, allowed, 1080, 2412, 0f, 0f)
        assertEquals(0.25f, dx, 1e-6f) // full width: its centre stays in the middle half (270 px either way)
    }

    @Test fun dragKeepsCurrentOffset() {
        val (_, dy) = EditorGeometry.drag(0f, 241.2f, clock, allowed, 1080, 2412, 0f, 0.1f)
        assertEquals(0.2f, dy, 1e-6f)
    }

    @Test fun scaleClamps() {
        assertEquals(3f, EditorGeometry.scale(2.5f, 2f))
        assertEquals(0.5f, EditorGeometry.scale(0.6f, 0.5f))
        assertEquals(1.5f, EditorGeometry.scale(1f, 1.5f))
    }

    @Test fun maxScaleKeepsBottomInArea() {
        assertEquals(3f, EditorGeometry.maxScale(top = 300, height = 400, allowedBottom = 2000, cap = 3f))
        assertEquals(1.25f, EditorGeometry.maxScale(top = 1500, height = 400, allowedBottom = 2000, cap = 3f))
        assertEquals(1f, EditorGeometry.maxScale(top = 1900, height = 400, allowedBottom = 2000, cap = 3f)) // never below 1x
    }

    @Test fun snapWithinThreshold() {
        val (v, snapped) = EditorGeometry.snap(0.005f, 0f, thresholdPx = 24f, pxPerUnit = 1080f) // 5.4 px away
        assertEquals(0f, v)
        assertTrue(snapped)
        val (v2, snapped2) = EditorGeometry.snap(0.02f, 0f, thresholdPx = 24f, pxPerUnit = 1080f) // 21.6 px: still snaps
        assertTrue(snapped2)
        assertEquals(0f, v2)
        val (v3, snapped3) = EditorGeometry.snap(0.03f, 0f, thresholdPx = 24f, pxPerUnit = 1080f) // 32.4 px
        assertFalse(snapped3)
        assertEquals(0.03f, v3)
    }

    @Test fun mappingRoundTrips() =
        assertEquals(540f, EditorGeometry.toScreen(EditorGeometry.toPreview(540f, 0.4f), 0.4f), 1e-3f)
}
