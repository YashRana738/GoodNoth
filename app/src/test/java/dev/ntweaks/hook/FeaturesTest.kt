package dev.ntweaks.hook

import org.junit.Assert.assertEquals
import org.junit.Test

class FeaturesTest {
    @Test
    fun runAllCollectsFailures() {
        val logged = mutableListOf<String>()
        val failed = runAll(
            listOf(Feature("ok") {}, Feature("bad") { error("x") }),
            log = { id, _ -> logged += id },
        )
        assertEquals(listOf("bad"), failed)
        assertEquals(listOf("bad"), logged)
    }
}
