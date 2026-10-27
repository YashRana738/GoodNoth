package dev.ntweaks.render

import org.junit.Assert.assertEquals
import org.junit.Test

class GlassMathTest {
    @Test fun reduceNeverZero() {
        assertEquals(1 to 1, GlassMath.reduce(5, 7, 24))
        assertEquals(45 to 100, GlassMath.reduce(1080, 2400, 24))
    }
}
