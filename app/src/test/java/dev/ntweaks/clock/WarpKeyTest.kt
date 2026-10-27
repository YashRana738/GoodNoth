package dev.ntweaks.clock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarpKeyTest {
    private val k = WarpKey(minute = 9, clockX = 0, clockY = 300, clockW = 1080, clockH = 900, maskId = 1, maskX = 54, maskY = 121, style = 7)

    @Test fun firstAlwaysComputes() = assertTrue(k.needsRecompute(null, dozing = false))
    @Test fun sameKeyDoesNot() = assertFalse(k.needsRecompute(k.copy(), dozing = false))
    @Test fun maskMoveRecomputes() = assertTrue(k.copy(maskY = 140).needsRecompute(k, dozing = false))
    @Test fun dozingNever() = assertFalse(k.copy(minute = 10).needsRecompute(k, dozing = true))
}
