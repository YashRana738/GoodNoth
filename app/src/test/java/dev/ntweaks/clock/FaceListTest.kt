package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceListTest {
    @Test fun missingFaces() = assertEquals(
        listOf("LONDON_UG", "NTWEAKS_NTYPE_CLASSIC", "QUICKLOOK", "NTWEAKS_DOT_SECONDS", "NTWEAKS_DEPTH", "NSEGMENTS"),
        FaceList.missing(listOf("DEFAULT", "NDOT", "OLD_QUICKLOOK")),
    )

    @Test fun nextWraps() {
        assertEquals("DEFAULT", FaceList.next("NTWEAKS_DEPTH", 1))
        assertEquals("NTWEAKS_DEPTH", FaceList.next("DEFAULT", -1))
        assertEquals("DEFAULT", FaceList.next("BOGUS", 1))
    }
}
