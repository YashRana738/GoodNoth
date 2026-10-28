package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun blurStartsSharpOld() = assertEquals(BlurStep(0f, 1f, 0f), DigitAnim.blur(0f))
    @Test fun blurEndsSharpNew() = assertEquals(BlurStep(0f, 0f, 1f), DigitAnim.blur(1f))

    @Test fun blurMidpointMostBlurredBothShown() = assertEquals(BlurStep(0.1f, 1f, 1f), DigitAnim.blur(0.5f))

    @Test fun blurQuarterHalfBlurredOldOnly() {
        val s = DigitAnim.blur(0.25f)
        assertEquals(0.05f, s.radius, 1e-4f) // half the peak
        assertEquals(1f, s.oldAlpha, 1e-4f)
        assertEquals(0f, s.newAlpha, 1e-4f)
    }

    @Test fun blurNeverLeavesTheSlotEmpty() = (0..100).forEach { i ->
        val s = DigitAnim.blur(i / 100f)
        assertEquals("at ${i / 100f}", 1f, maxOf(s.oldAlpha, s.newAlpha), 1e-4f)
    }

    // Liquid glass can't overlap faint copies (their depths add up to false edges that warp the wallpaper): it shows
    // one digit at a time, swapping where the blur is widest.
    @Test fun glassBlurSwapsAtTheWidestBlur() {
        assertFalse(DigitAnim.blurShowsNew(0.49f))
        assertTrue(DigitAnim.blurShowsNew(0.5f))
        assertEquals(0.1f, DigitAnim.blur(0.5f).radius, 0f)
    }
}
