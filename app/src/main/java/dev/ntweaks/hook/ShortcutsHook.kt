package dev.ntweaks.hook

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import dev.ntweaks.Keys
import dev.ntweaks.clock.ShortcutOp
import dev.ntweaks.clock.ShortcutPlan
import io.github.libxposed.api.XposedModule

/**
 * Applies GoodNoth's lock screen shortcut choices (shortcut_start / shortcut_end) through SystemUI's own
 * customization provider, from inside SystemUI where its signature permission holds. SystemUI only.
 */
object ShortcutsHook {
    private val SELECTIONS = Uri.parse("content://com.android.systemui.customization/lockscreen_quickaffordance/selections")
    private val SLOTS = mapOf(Keys.SHORTCUT_START to "bottom_start", Keys.SHORTCUT_END to "bottom_end")
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        cl.loadClass("com.android.systemui.keyguard.CustomizationProvider") // unsupported build: the feature fails here
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in SLOTS) apply(m, prefs)
        }.also(prefs::registerOnSharedPreferenceChangeListener)
        // SystemUI's application and provider aren't up while modules load; catch up on choices made meanwhile.
        Handler(Looper.getMainLooper()).postDelayed({ apply(m, prefs) }, 10_000)
    }

    private fun apply(m: XposedModule, prefs: SharedPreferences) = Thread {
        runCatching {
            val ctx = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as Context
            val cr = ctx.contentResolver
            val current = HashMap<String, String>()
            cr.query(SELECTIONS, null, null, null, null)?.use { c ->
                val slot = c.getColumnIndexOrThrow("slot_id"); val id = c.getColumnIndexOrThrow("affordance_id")
                while (c.moveToNext()) current[c.getString(slot)] = c.getString(id)
            }
            SLOTS.forEach { (key, slot) ->
                when (val op = ShortcutPlan.op(prefs.getString(key, null), current[slot])) {
                    is ShortcutOp.Set -> cr.insert(SELECTIONS, ContentValues().apply { put("slot_id", slot); put("affordance_id", op.id) })
                    ShortcutOp.Clear -> cr.delete(SELECTIONS, "slot_id", arrayOf(slot))
                    ShortcutOp.Keep -> Unit
                }
            }
        }.onFailure { m.log(Log.ERROR, Keys.TAG, "shortcuts not applied", it) }
    }.start()
}
