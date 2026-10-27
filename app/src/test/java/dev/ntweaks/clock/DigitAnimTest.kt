package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DigitAnimTest {
    @Test fun changedDigits() {
        assertEquals(setOf(3, 4), DigitAnim.changed("12:09", "12:10"))
        assertEquals(setOf(1, 3, 4), DigitAnim.changed("12:59", "13:00"))
        assertEquals(setOf(0, 1, 3, 4), DigitAnim.changed(null, "07:00"))
        assertEquals(emptySet<Int>(), DigitAnim.changed("07:00", "07:00"))
    }

    @Test fun noAnimationWhileDozing() = assertEquals(1f, DigitAnim.progress(10, true, "slide"))
    @Test fun noneIsInstant() = assertEquals(1f, DigitAnim.progress(10, false, "none"))

    @Test fun finishedAtOne() {
        assertEquals(1f, DigitAnim.progress(450, false, "slide"))
        assertEquals(1f, DigitAnim.progress(10_000, false, "slide"))
        assertEquals(0f, DigitAnim.progress(0, false, "slide"))
    }

    @Test fun midwayIsDecelerated() = assertEquals(0.75f, DigitAnim.progress(225, false, "fade"), 1e-6f)

    @Test fun blurStartsSharpOld() = assertEquals(BlurStep(false, 0f, 1f), DigitAnim.blur(0f))
    @Test fun blurMidpointFullyBlurredAndGone() {
        val s = DigitAnim.blur(0.5f)
        assertEquals(0.35f, s.radius, 1e-4f)
        assertEquals(0f, s.alpha, 1e-4f)
    }
    @Test fun blurQuarterIsHalfway() = assertEquals(BlurStep(false, 0.175f, 0.5f), DigitAnim.blur(0.25f))
    @Test fun blurThreeQuartersNewArriving() = assertEquals(BlurStep(true, 0.175f, 0.5f), DigitAnim.blur(0.75f))
    @Test fun blurEndsSharpNew() = assertEquals(BlurStep(true, 0f, 1f), DigitAnim.blur(1f))
}
