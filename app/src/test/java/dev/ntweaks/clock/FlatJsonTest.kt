package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class FlatJsonTest {
    @Test fun roundTrip() {
        val m = mapOf("a" to "x\"y\\z\n", "b" to -12, "c" to 0.5f, "d" to true, "e" to "")
        assertEquals(m, FlatJson.decode(FlatJson.encode(m)))
    }

    @Test fun wholeFloatStaysFloat() = assertEquals(1f, FlatJson.decode(FlatJson.encode(mapOf("s" to 1f)))["s"])

    @Test fun negativeIntColour() = assertEquals(-16776961, FlatJson.decode("""{"clock_color": -16776961}""")["clock_color"])

    @Test fun corruptJsonGivesEmptyMap() =
        listOf(null, "", "{", "[1]", """{"a":}""", """{"a":1,}""", """{"a":1} x""", """{"a":{"b":1}}""")
            .forEach { assertEquals(it, emptyMap<String, Any>(), FlatJson.decode(it)) }

    @Test fun emptyObject() = assertEquals(emptyMap<String, Any>(), FlatJson.decode(" { } "))
}
