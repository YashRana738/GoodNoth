package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpKeyTest {
    private val k = WarpKey(minute = 9, clockX = 0, clockY = 300, clockW = 1080, clockH = 900, maskId = 1, maskX = 54, maskY = 121, style = 7)

    @Test fun firstAlwaysComputes() = assertTrue(k.needsRecompute(null, dozing = false, doze = 0f))
    @Test fun sameKeyDoesNot() = assertFalse(k.needsRecompute(k.copy(), dozing = false, doze = 0f))
    @Test fun maskMoveRecomputes() = assertTrue(k.copy(maskY = 140).needsRecompute(k, dozing = false, doze = 0f))
    // Waking: Nothing clears isDoze at once, but the clock is still at its AOD position until the doze amount is 0.
    @Test fun midWakeNever() = assertFalse(k.copy(clockY = 507).needsRecompute(k, dozing = false, doze = 0.94f))
    @Test fun dozingNever() = assertFalse(k.copy(minute = 10).needsRecompute(k, dozing = true, doze = 1f))

    // Seen on device: warped at y=579 right after a wake, then the clock slid to 251 without redrawing (stuck small).
    @Test fun clockMovedSinceWarpRedraws() = assertTrue(k.copy(clockY = 579).movedTo(0, 300))
    @Test fun clockInPlaceDoesNot() = assertFalse(k.movedTo(0, 300))

    // Seen on device: screen on, Nothing slides the clock up from translationY 336 (y=587) to rest (y=251); warping
    // at 587 showed small digits for ~0.4 s. The warp uses where the clock rests.
    @Test fun restingIgnoresOwnSlide() = assertEquals(251, WarpKey.resting(587, 336f))

}
