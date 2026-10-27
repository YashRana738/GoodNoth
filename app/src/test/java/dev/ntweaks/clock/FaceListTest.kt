package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceListTest {
    @Test fun onlyDepthIsAdded() {
        assertEquals(listOf("NTWEAKS_DEPTH"), FaceList.missing(listOf("DEFAULT", "NDOT")))
        assertEquals(emptyList<String>(), FaceList.missing(listOf("DEFAULT", "NTWEAKS_DEPTH")))
    }

}
