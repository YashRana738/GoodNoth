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
        assertFalse(t.onGravity(0.03f, 9.8f, 0f))
        assertTrue(t.onGravity(9.8f, 0f, 0f))
        assertTrue(t.angle != TiltMath.EDITOR)
    }

    @Test fun pitchingPhoneForwardAndBackStepsLight() {
        val t = TiltLight()
        // First reading anchors the holding posture at EDITOR (-135°).
        assertFalse(t.onGravity(0.2f, 8.8f, 4.1f))
        assertEquals(TiltMath.EDITOR, t.angle, 0.5f)
        // A small 12° wrist pitch from that posture sweeps the light by more than 45°.
        var redrew = false
        repeat(5) { if (t.onGravity(0.2f, 7.2f, 6.6f)) redrew = true }
        assertTrue(redrew)
        assertTrue(kotlin.math.abs(t.angle - TiltMath.EDITOR) > 45f)
    }

    @Test fun handTremorDoesNotRedraw() {
        val t = TiltLight()
        t.onGravity(0.2f, 8.8f, 4.1f)
        repeat(20) { i -> assertFalse(t.onGravity(0.2f + if (i % 2 == 0) 0.1f else -0.1f, 8.8f, 4.1f)) }
        assertEquals(TiltMath.EDITOR, t.angle, 0.5f)
    }

    @Test fun hiddenSlotDoesNotCloseShownSlot() {
        val t = TiltLight()
        assertEquals(true, t.gate("large", open))
        assertNull(t.gate("small", closed))
        assertEquals(false, t.gate("large", closed))
        assertNull(t.gate("large", closed))
    }
}
