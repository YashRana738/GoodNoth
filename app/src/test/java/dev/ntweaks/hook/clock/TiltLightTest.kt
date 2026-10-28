package dev.ntweaks.hook.clock

import dev.ntweaks.clock.GateState
import dev.ntweaks.clock.TiltMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltLightTest {
    private val open = GateState(50, interactive = true, doze = 0f, clockShown = true, liveWallpaper = false)
    private val closed = open.copy(clockShown = false)

    @Test fun startsAtEditorAngle() = assertEquals(TiltMath.EDITOR, TiltLight().angle, 0f)

    @Test fun gravityRedrawsOnlyOnTwoDegreeStep() {
        val t = TiltLight()
        assertFalse(t.onGravity(0f, 9.8f))
        assertFalse(t.onGravity(0.5f, 9.8f))
        assertTrue(t.onGravity(9.8f, 0f))
        assertTrue(t.angle != TiltMath.EDITOR)
    }

    @Test fun hiddenSlotDoesNotCloseShownSlot() {
        val t = TiltLight()
        assertEquals(true, t.gate("large", open))
        assertNull(t.gate("small", closed))
        assertEquals(false, t.gate("large", closed))
        assertNull(t.gate("large", closed))
    }
}
