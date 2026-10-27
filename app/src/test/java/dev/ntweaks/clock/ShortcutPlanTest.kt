package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutPlanTest {
    @Test fun noneClearsOnlyWhenSet() {
        assertEquals(ShortcutOp.Clear, ShortcutPlan.op("none", "camera"))
        assertEquals(ShortcutOp.Keep, ShortcutPlan.op("none", null))
    }
    @Test fun sameIsKept() = assertEquals(ShortcutOp.Keep, ShortcutPlan.op("camera", "camera"))
    @Test fun newIsSet() = assertEquals(ShortcutOp.Set("flashlight"), ShortcutPlan.op("flashlight", "camera"))
    @Test fun absentPrefKeeps() = assertEquals(ShortcutOp.Keep, ShortcutPlan.op(null, "camera"))
}
