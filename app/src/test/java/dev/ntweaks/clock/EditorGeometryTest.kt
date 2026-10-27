package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorGeometryTest {
    @Test fun rubberGivesLessThanPulled() {
        assertEquals(0f, EditorGeometry.rubber(0f, 100f))
        assertEquals(5.2f, EditorGeometry.rubber(10f, 100f), 0.1f) // about half at first
        assertTrue(EditorGeometry.rubber(10_000f, 100f) < 100f)
        assertEquals(-EditorGeometry.rubber(40f, 100f), EditorGeometry.rubber(-40f, 100f))
    }

    @Test fun edgeStopsAtTheLimit() {
        val lerp = { a: Float, b: Float, t: Float -> a + (b - a) * t }
        assertEquals(5f, EditorGeometry.edge(0f, 5f, lerp) { it <= 7f })
        assertEquals(7f, EditorGeometry.edge(0f, 10f, lerp) { it <= 7f }, 0.01f)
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
