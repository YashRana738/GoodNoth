package dev.ntweaks.hook.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class DepthOverlapTest {
    // Owner: a subject too low (none of it over the clock) turned the depth effect off; it passes now, for any face.
    @Test fun subjectBelowTheClockPasses() {
        assertEquals("SATISFIED", DepthOverlapHook.verdict("NO_OPAQUE", "NTWEAKS_CUSTOM"))
        assertEquals("SATISFIED", DepthOverlapHook.verdict("NO_OPAQUE", null))
    }

    @Test fun coveringTooMuchPassesOnlyForDepth() {
        assertEquals("SATISFIED", DepthOverlapHook.verdict("EXCEEDED", "NTWEAKS_DEPTH"))
        assertEquals("EXCEEDED", DepthOverlapHook.verdict("EXCEEDED", "NTWEAKS_CUSTOM"))
    }

    @Test fun satisfiedStays() = assertEquals("SATISFIED", DepthOverlapHook.verdict("SATISFIED", null))
}
