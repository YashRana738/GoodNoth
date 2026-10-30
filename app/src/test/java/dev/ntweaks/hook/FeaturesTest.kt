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

    @Test
    fun everyUserFeatureHasOneToggle() {
        val ids = Toggle.entries.flatMap { it.ids }
        assertEquals(ids.size, ids.toSet().size)
        val internal = setOf(dev.ntweaks.Keys.F_DEBUG_BOGUS)
        val all = dev.ntweaks.Keys::class.java.declaredFields.filter { it.name.startsWith("F_") }.map { it.get(null) as String }
        assertEquals(all.toSet() - internal, ids.toSet())
    }

    @Test
    fun aParentTurnsItsChildrenOff() {
        val lockOff = Toggle.offIds { it != Toggle.LOCK }
        assertEquals(Toggle.entries.filter { it != Toggle.SB_CLOCK }.flatMap { it.ids }.toSet(), lockOff)
        val clockOff = Toggle.offIds { it != Toggle.CLOCK }
        assertEquals((Toggle.CLOCK.ids + Toggle.AOD_GLIDE.ids + Toggle.DATE.ids), clockOff)
        assertEquals(emptySet<String>(), Toggle.offIds { true })
    }
}
