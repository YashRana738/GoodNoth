package dev.ntweaks.hook.clock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Shaped like SystemUI's ClockMetadata / ClockSettings: static String constants, a nullable second String.
class FakeMetadata(val clockId: String, val isDeprecated: Boolean, val replacementTarget: String?) {
    companion object { @JvmField val KEY = "clockId" }
}

class ReflectTest {
    @Test fun stringFieldSkipsStaticAndNull() = assertEquals("NDOT_16b", stringField(FakeMetadata("NDOT_16b", true, null)))

    @Test fun newLikeReplacesIdAndKeepsRest() {
        val copy = newLike(FakeMetadata("DEFAULT", true, null), "NTWEAKS_DEPTH") as FakeMetadata
        assertEquals("NTWEAKS_DEPTH", copy.clockId)
        assertEquals(true, copy.isDeprecated)
        assertNull(copy.replacementTarget)
    }
}
