package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceListTest {
    @Test fun missingFaces() = assertEquals(
        listOf("LONDON_UG", "NTWEAKS_NTYPE_CLASSIC", "QUICKLOOK", "NTWEAKS_DOT_SECONDS", "NTWEAKS_DEPTH", "NSEGMENTS"),
        FaceList.missing(listOf("DEFAULT", "NDOT", "OLD_QUICKLOOK")),
    )

}
