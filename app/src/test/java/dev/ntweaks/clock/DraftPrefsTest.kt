package dev.ntweaks.clock

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test


class DraftPrefsTest {
    private val source = mapOf("clock_scale" to 1.2f, "clock_anim" to "fade")

    @Test fun readsSource() {
        val d = DraftPrefs(source)
        assertEquals(1.2f, d.getFloat("clock_scale", 0f))
        assertEquals("fade", d.getString("clock_anim", null))
        assertEquals(7, d.getInt("missing", 7))
    }

    @Test fun writeNotifiesListener() {
        val d = DraftPrefs(source)
        val seen = mutableListOf<String?>()
        val l = SharedPreferences.OnSharedPreferenceChangeListener { _, k -> seen += k }
        d.registerOnSharedPreferenceChangeListener(l)
        d.edit().putFloat("clock_dy", 0.1f).apply()
        assertEquals(listOf("clock_dy"), seen)
        assertEquals(0.1f, d.getFloat("clock_dy", 0f))
    }

    @Test fun changesOnlyEdited() {
        val d = DraftPrefs(source)
        d.edit().putFloat("clock_dy", 0.1f).putString("clock_anim", "roll").apply()
        assertEquals(mapOf("clock_dy" to 0.1f, "clock_anim" to "roll"), d.changes())
    }

    @Test fun cancelLeavesSourceUntouched() {
        val src = HashMap<String, Any>(source)
        DraftPrefs(src).edit().putFloat("clock_scale", 2f).apply()
        assertEquals(source, src)
    }

    // The hooks keep the first draft they see (SystemUI's class loader is cached), so a reopened editor reuses it.
    @Test fun resetStartsNewSessionKeepingListeners() {
        val d = DraftPrefs(source)
        val seen = mutableListOf<String?>()
        d.registerOnSharedPreferenceChangeListener { _, k -> seen += k }
        d.edit().putFloat("clock_scale", 2f).apply()
        d.reset(mapOf("clock_dy" to 0.2f))
        assertEquals(emptyMap<String, Any?>(), d.changes())
        assertEquals(mapOf("clock_dy" to 0.2f), d.all)
        d.edit().putString("clock_anim", "roll").apply()
        assertEquals(listOf("clock_scale"), seen.take(1))
        assertEquals(setOf("clock_scale", "clock_anim", "clock_dy"), seen.drop(1).dropLast(1).toSet()) // Cancel redraws the preview
        assertEquals("clock_anim", seen.last())
    }

    @Test fun savedIsEverythingButPreviewKeys() {
        val d = DraftPrefs(source)
        d.edit().putInt("preview_shift_min", 1).putString("clock_anim", "blur").remove("clock_scale").apply()
        assertEquals(mapOf("clock_anim" to "blur"), d.saved())
    }
}
