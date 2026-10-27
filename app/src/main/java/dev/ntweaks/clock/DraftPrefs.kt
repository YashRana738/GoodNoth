package dev.ntweaks.clock

import android.content.SharedPreferences

/**
 * The editor's unsaved settings: a copy of the saved ones that the clock hooks in Nothing's editor read, so the
 * preview follows every change while the real lock screen doesn't. [saved] is what Done writes.
 */
class DraftPrefs(source: Map<String, *>) : SharedPreferences {
    private val values = HashMap<String, Any?>(source)
    private val changed = LinkedHashMap<String, Any?>() // null = removed
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    fun changes(): Map<String, Any?> = changed

    /** A new editing session over [source]; listeners stay (the hooks registered once) and hear what changed. */
    fun reset(source: Map<String, *>) {
        val old = HashMap(values)
        values.clear()
        values.putAll(source)
        changed.clear()
        (old.keys + values.keys).filter { old[it] != values[it] }
            .forEach { k -> listeners.toList().forEach { it.onSharedPreferenceChanged(this, k) } }
    }

    /** Everything to save; editor-only `preview_` keys never leave the draft. */
    fun saved(): Map<String, Any> =
        values.filter { (k, v) -> v != null && !k.startsWith("preview_") }.mapValues { it.value!! }

    override fun getAll(): Map<String, *> = values.filterValues { it != null }
    override fun getString(k: String, d: String?) = values[k] as? String ?: d
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(k: String, d: Set<String>?) = values[k] as? Set<String> ?: d
    override fun getInt(k: String, d: Int) = values[k] as? Int ?: d
    override fun getLong(k: String, d: Long) = values[k] as? Long ?: d
    override fun getFloat(k: String, d: Float) = values[k] as? Float ?: d
    override fun getBoolean(k: String, d: Boolean) = values[k] as? Boolean ?: d
    override fun contains(k: String) = values[k] != null
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) { listeners += l }
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) { listeners -= l }

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val pending = LinkedHashMap<String, Any?>()
        override fun putString(k: String, v: String?) = apply { pending[k] = v }
        override fun putStringSet(k: String, v: Set<String>?) = apply { pending[k] = v }
        override fun putInt(k: String, v: Int) = apply { pending[k] = v }
        override fun putLong(k: String, v: Long) = apply { pending[k] = v }
        override fun putFloat(k: String, v: Float) = apply { pending[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { pending[k] = v }
        override fun remove(k: String) = apply { pending[k] = null }
        override fun clear() = apply { values.keys.forEach { pending[it] = null } }
        override fun commit(): Boolean { apply(); return true }
        override fun apply() {
            pending.forEach { (k, v) -> values[k] = v; changed[k] = v }
            pending.keys.forEach { k -> listeners.toList().forEach { it.onSharedPreferenceChanged(this@DraftPrefs, k) } }
        }
    }
}
