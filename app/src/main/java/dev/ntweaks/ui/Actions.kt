package dev.ntweaks.ui

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import dev.ntweaks.Keys
import dev.ntweaks.Root
import dev.ntweaks.clock.ClockPattern
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.FlatJson
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.theme.Appearance
import dev.ntweaks.ui.theme.AppearanceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the app's rows do: root commands run off the main thread and return their result. */
class Actions(private val app: Context) {
    private suspend fun root(cmd: String) = withContext(Dispatchers.IO) { Root.run(cmd) }

    suspend fun restartSystemUi() = root("killall com.android.systemui")

    // A kill, not a force-stop: force-stopping Nothing Wallpaper drops the live wallpaper.
    suspend fun restartHooked() = root("killall com.android.systemui && (killall com.nothing.wallpaper || true)")

    suspend fun rootGranted() = root("id -u").let { it.code == 0 && it.out == "0" }

    /** Saves [pattern] unless it's non-empty and invalid; empty means Nothing's clock. */
    fun saveClockPattern(prefs: SharedPreferences, pattern: String): Boolean {
        if (pattern.isNotEmpty() && !ClockPattern.isValid(pattern)) return false
        prefs.edit().putString(Keys.SB_CLOCK_PATTERN, pattern).apply()
        return true
    }

    /**
     * Once: the lock screen clock starts over at its defaults in Secure, where Nothing's editor keeps it, and its
     * old keys leave the remote prefs.
     */
    suspend fun resetClockOnce(prefs: SharedPreferences) {
        if (Settings.Secure.getString(app.contentResolver, ClockSettings.CLOCK) != null) return
        if (root("settings put secure ${ClockSettings.CLOCK} '{}'").code != 0) return
        prefs.edit().apply { ClockSettings.staleKeys(prefs.all.keys).forEach(::remove) }.apply()
    }

    /**
     * The lock screen clock back to its defaults, date, padding and expanded area included, with Warp off (its default
     * is on, for a clock picked fresh). Nothing Wallpaper restarts so an editor left open can't save its old draft over them.
     */
    suspend fun resetClock() = root(
        "settings put secure ${ClockSettings.CLOCK} '${FlatJson.encode(mapOf(Keys.CLOCK_WARP to false))}' && " +
            "settings put secure ${ClockSettings.EXPAND} 0 && (killall com.nothing.wallpaper || true)",
    )

    /**
     * Once, on the update that made every switch start off: an install already in use keeps what it had on, so
     * updating doesn't turn its features off.
     */
    fun keepTogglesOnce(prefs: SharedPreferences) {
        if (prefs.getBoolean(TOGGLES_OFF_BY_DEFAULT, false)) return
        val used = prefs.all.isNotEmpty() || Settings.Secure.getString(app.contentResolver, ClockSettings.CLOCK) != null
        prefs.edit().apply {
            if (used) Toggle.entries.filterNot { prefs.contains(it.key) }.forEach { putBoolean(it.key, true) }
            putBoolean(TOGGLES_OFF_BY_DEFAULT, true)
        }.apply()
    }

    /**
     * Everything GoodNoth set back to its default and every feature off: the module's settings, the lock screen
     * clock's and the app's theme. SystemUI and Nothing Wallpaper restart without the hooks.
     */
    suspend fun resetAll(prefs: SharedPreferences): Root.Result {
        // Committed before SystemUI restarts, or it could start on the old switches.
        withContext(Dispatchers.IO) { prefs.edit().clear().putBoolean(TOGGLES_OFF_BY_DEFAULT, true).commit() }
        AppearanceStore.set(app, Appearance())
        return root(
            "settings put secure ${ClockSettings.CLOCK} '{}' && settings put secure ${ClockSettings.EXPAND} 0; r=\$?; " +
                "killall com.android.systemui; killall com.nothing.wallpaper; exit \$r",
        )
    }

    private companion object {
        const val TOGGLES_OFF_BY_DEFAULT = "toggles_off_by_default"
    }
}
