package dev.ntweaks.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutsTest {
    @Test fun parsesRowWithCommasInValue() {
        val row = "Row: 4 id=home, name=Device controls, icon=2131232329, is_enabled=0, enablement_explanation=To add the Home app as a shortcut, make sure that the app is installed, enablement_action_text=NULL"
        val m = Shortcuts.parseRows(row).single()
        assertEquals("To add the Home app as a shortcut, make sure that the app is installed", m["enablement_explanation"])
        assertEquals("0", m["is_enabled"])
        assertEquals("Device controls", m["name"])
    }

    @Test fun parsesSeveralRowsIgnoringNoise() {
        val out = "Row: 0 slot_id=bottom_start, affordance_id=home, affordance_name=Device controls\nsomething else\nRow: 1 slot_id=bottom_end, affordance_id=camera, affordance_name=Camera"
        assertEquals(listOf("home", "camera"), Shortcuts.parseRows(out).map { it["affordance_id"] })
    }
}
