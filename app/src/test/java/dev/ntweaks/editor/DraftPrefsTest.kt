package dev.ntweaks.editor

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

/** A SharedPreferences over a plain map, standing in for the remote prefs. */
private class MapPrefs(val map: HashMap<String, Any?> = HashMap()) : SharedPreferences {
    override fun getAll(): Map<String, *> = map
    override fun getString(k: String, d: String?) = map[k] as String? ?: d
    override fun getStringSet(k: String, d: Set<String>?) = d
    override fun getInt(k: String, d: Int) = map[k] as Int? ?: d
    override fun getLong(k: String, d: Long) = map[k] as Long? ?: d
    override fun getFloat(k: String, d: Float) = map[k] as Float? ?: d
    override fun getBoolean(k: String, d: Boolean) = map[k] as Boolean? ?: d
    override fun contains(k: String) = k in map
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) {}
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        val pending = HashMap<String, Any?>()
        override fun putString(k: String, v: String?) = apply { pending[k] = v }
        override fun putStringSet(k: String, v: Set<String>?) = apply { pending[k] = v }
        override fun putInt(k: String, v: Int) = apply { pending[k] = v }
        override fun putLong(k: String, v: Long) = apply { pending[k] = v }
        override fun putFloat(k: String, v: Float) = apply { pending[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { pending[k] = v }
        override fun remove(k: String) = apply { pending[k] = null }
        override fun clear() = this
        override fun commit(): Boolean { apply(); return true }
        override fun apply() { pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v } }
    }
}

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
        val target = MapPrefs(HashMap(source))
        val d = DraftPrefs(target.all)
        d.edit().putFloat("clock_scale", 2f).apply()
        assertEquals(source, target.map) // never committed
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
        assertEquals(listOf("clock_scale", "clock_anim"), seen)
    }

    @Test fun commitWritesOnlyChanges() {
        val target = MapPrefs(HashMap(source + ("clock_gap" to 4)))
        val d = DraftPrefs(target.all)
        d.edit().putFloat("clock_scale", 2f).remove("clock_gap").apply()
        target.map["clock_color"] = 5 // written elsewhere meanwhile: must survive
        d.commitTo(target)
        assertEquals(mapOf("clock_scale" to 2f, "clock_anim" to "fade", "clock_color" to 5), target.map)
    }

    @Test fun previewKeysNeverCommitted() {
        val d = DraftPrefs(emptyMap<String, Any>())
        d.edit().putInt("preview_shift_min", 1).putString("clock_anim", "blur").apply()
        val target = MapPrefs()
        d.commitTo(target)
        assertEquals(mapOf("clock_anim" to "blur"), target.map)
    }
}
