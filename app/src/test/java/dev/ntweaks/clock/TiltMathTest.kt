package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TiltMathTest {
    @Test fun uprightIsTopLeft() = assertEquals(-135f, TiltMath.angle(0f, 9.8f), 0.5f)

    @Test fun editorMatchesUpright() = assertEquals(TiltMath.EDITOR, TiltMath.angle(0f, 9.8f), 0.5f)

    // 170 → -170 is +20° the short way: 170 + 0.2 × 20, not a swing back through 0.
    @Test fun lowPassGoesTheShortWay() = assertEquals(174f, TiltMath.lowPass(170f, -170f, 0.2f), 0.5f)

    @Test fun stepNeedsTwoDegrees() {
        assertFalse(TiltMath.stepped(10f, 11.5f))
        assertTrue(TiltMath.stepped(10f, 12f))
    }

    @Test fun stepAcrossWrap() = assertTrue(TiltMath.stepped(179f, -178f))
}
