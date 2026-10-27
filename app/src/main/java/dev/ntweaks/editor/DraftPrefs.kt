package dev.ntweaks.editor

import android.content.SharedPreferences

/**
 * The editor's unsaved settings: a copy of the remote prefs that the in-app clock hooks read, so the preview
 * follows every drag while the real lock screen doesn't. [commitTo] writes only what was edited (Done).
 */
class DraftPrefs(source: Map<String, *>) : SharedPreferences {
    private val values = HashMap<String, Any?>(source)
    private val changed = LinkedHashMap<String, Any?>() // null = removed
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    fun changes(): Map<String, Any?> = changed

    /** A new editing session over [source]; listeners stay (the hooks registered once). */
    fun reset(source: Map<String, *>) {
        values.clear()
        values.putAll(source)
        changed.clear()
    }

    /** Writes the edited keys to [target]; editor-only `preview_` keys never leave the draft. */
    fun commitTo(target: SharedPreferences) {
        val e = target.edit()
        changed.filterKeys { !it.startsWith("preview_") }.forEach { (k, v) ->
            when (v) {
                null -> e.remove(k)
                is String -> e.putString(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Float -> e.putFloat(k, v)
                is Boolean -> e.putBoolean(k, v)
                else -> error("unsupported pref type for $k")
            }
        }
        e.apply()
    }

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
