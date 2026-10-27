package dev.ntweaks.clock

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
}
