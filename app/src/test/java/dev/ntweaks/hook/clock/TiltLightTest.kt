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
        assertFalse(t.onGravity(0f, 9.8f, 0f))
        assertFalse(t.onGravity(0.5f, 9.8f, 0f))
        assertTrue(t.onGravity(9.8f, 0f, 0f))
        assertTrue(t.angle != TiltMath.EDITOR)
    }

    @Test fun pitchingPhoneForwardAndBackStepsLight() {
        val t = TiltLight()
        t.onGravity(0.5f, 8.5f, 4.9f)
        val upright = t.angle
        // Pitching the phone down toward flat (gy drops, gz rises, gx stays near 0) must move the light and redraw.
        var redrew = false
        repeat(5) { if (t.onGravity(0.5f, 2.5f, 9.5f)) redrew = true }
        assertTrue(redrew)
        assertTrue(kotlin.math.abs(t.angle - upright) > 15f)
    }

    @Test fun hiddenSlotDoesNotCloseShownSlot() {
        val t = TiltLight()
        assertEquals(true, t.gate("large", open))
        assertNull(t.gate("small", closed))
        assertEquals(false, t.gate("large", closed))
        assertNull(t.gate("large", closed))
    }
}
