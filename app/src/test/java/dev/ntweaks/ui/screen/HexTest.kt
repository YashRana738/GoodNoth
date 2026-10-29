package dev.ntweaks.ui.screen

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HexTest {
    @Test fun withOrWithoutHashAnyCase() {
        assertEquals(Color(0xFF30B0C7), parseHex("#30b0c7"))
        assertEquals(Color(0xFF30B0C7), parseHex(" 30B0C7 "))
    }

    @Test fun rejectsPartialOrJunk() {
        assertNull(parseHex("#30B0C"))
        assertNull(parseHex("#30B0CZ"))
        assertNull(parseHex("#FF30B0C7"))
    }
}
