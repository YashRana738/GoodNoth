package dev.ntweaks.ui

import dev.ntweaks.Root
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureStatusTest {
    @Test fun emptyMeansAllLoaded() = assertTrue(FeatureStatus.failed(mapOf("com.android.systemui" to "")).isEmpty())

    @Test fun listsFailedIdsPerPackage() = assertEquals(
        listOf("a.pkg" to listOf("z"), "b.pkg" to listOf("x", "y")),
        FeatureStatus.failed(mapOf("b.pkg" to "x,y", "a.pkg" to "z")),
    )

    @Test fun suErrorText() = assertEquals(
        "su failed (1): denied. Grant root to GoodNoth in KernelSU.",
        suError(Root.Result(1, "denied")),
    )
}
