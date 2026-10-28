package dev.ntweaks.ui

import dev.ntweaks.ui.screen.FrameworkInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameworkInfoTest {
    @Test fun readsTheService() =
        assertEquals(FrameworkInfo("Vector", "2.2", 102), FrameworkInfo.read { FrameworkInfo("Vector", "2.2", 102) })

    @Test fun deadServiceGivesNothing() =
        assertNull(FrameworkInfo.read { throw IllegalStateException("binder died") })
}
