package dev.ntweaks.clock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedGateTest {
    private val open = GateState(50, interactive = true, doze = 0f, clockShown = true, liveWallpaper = true)

    @Test fun allOpen() {
        assertTrue(FeedGate.tilt(open))
        assertTrue(FeedGate.capture(open))
    }

    @Test fun strengthZeroCloses() = assertFalse(FeedGate.tilt(open.copy(strength = 0)))
    @Test fun screenOffCloses() = assertFalse(FeedGate.tilt(open.copy(interactive = false)))
    @Test fun fullDozeCloses() = assertFalse(FeedGate.tilt(open.copy(doze = 1f)))
    @Test fun hiddenClockCloses() = assertFalse(FeedGate.tilt(open.copy(clockShown = false)))

    @Test fun photoWallpaperTiltsButNeverCaptures() {
        val p = open.copy(liveWallpaper = false)
        assertTrue(FeedGate.tilt(p))
        assertFalse(FeedGate.capture(p))
    }

    @Test fun edgeFiresOnlyOnChange() {
        val e = Edge()
        assertTrue(e.changed(true))
        assertFalse(e.changed(true))
        assertTrue(e.changed(false))
    }

    @Test fun pacerAt30() {
        val p = FramePacer(30)
        assertTrue(p.due(0))
        assertFalse(p.due(16_600_000))
        assertTrue(p.due(33_300_000))
    }
}
