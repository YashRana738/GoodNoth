package dev.ntweaks.hook

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.FlatJson

/**
 * The custom clock's Secure settings as read-only SharedPreferences, so the hooks read them like the remote prefs:
 * the [ClockSettings.CLOCK] JSON's keys, plus [ClockSettings.EXPAND] (Boolean) and [ClockSettings.FACE] (String).
 * Empty until the process has an Application; listeners hear every changed key.
 */
class SecurePrefs : SharedPreferences {
    private var map: Map<String, Any> = emptyMap()
    private var started = false
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    private fun all(): Map<String, Any> {
        if (!started) start()
        return map
    }

    private fun start() {
        val ctx = runCatching {
            Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as Context?
        }.getOrNull() ?: return
        started = true
        val resolver = ctx.contentResolver
        map = read(ctx)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                val old = map
                map = read(ctx)
                val changed = (old.keys + map.keys).filter { old[it] != map[it] }
                changed.forEach { k -> listeners.toList().forEach { it.onSharedPreferenceChanged(this@SecurePrefs, k) } }
            }
        }
        listOf(ClockSettings.CLOCK, ClockSettings.EXPAND, ClockSettings.FACE).forEach {
            resolver.registerContentObserver(Settings.Secure.getUriFor(it), false, observer)
        }
    }

    private fun read(ctx: Context): Map<String, Any> {
        val r = ctx.contentResolver
        val out = FlatJson.decode(Settings.Secure.getString(r, ClockSettings.CLOCK)).toMutableMap()
        out[ClockSettings.EXPAND] = Settings.Secure.getInt(r, ClockSettings.EXPAND, 0) == 1
        Settings.Secure.getString(r, ClockSettings.FACE)?.let { out[ClockSettings.FACE] = it }
        return out
    }

    override fun getAll(): Map<String, *> = all()
    override fun getString(key: String?, defValue: String?) = all()[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?) = defValues
    override fun getInt(key: String?, defValue: Int) = (all()[key] as? Number)?.toInt() ?: defValue
    override fun getLong(key: String?, defValue: Long) = (all()[key] as? Number)?.toLong() ?: defValue
    override fun getFloat(key: String?, defValue: Float) = (all()[key] as? Number)?.toFloat() ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean) = all()[key] as? Boolean ?: defValue
    override fun contains(key: String?) = key in all()
    override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException("written by Nothing's editor")

    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners += l
        all()
    }

    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners -= l
    }
}

/** Expand clock area is on and the custom clock is the face: GoodNoth's layout and styling apply. */
fun SharedPreferences.customClockActive() =
    ClockSettings.customActive(getBoolean(ClockSettings.EXPAND, false), getString(ClockSettings.FACE, null))
