package dev.ntweaks.ui

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import dev.ntweaks.Fabricated
import dev.ntweaks.Keys
import dev.ntweaks.Root
import dev.ntweaks.clock.ClockPattern
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.FlatJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the app's rows do: root commands run off the main thread and return their result. */
class Actions(private val app: Context) {
    private suspend fun root(cmd: String) = withContext(Dispatchers.IO) { Root.run(cmd) }

    suspend fun restartSystemUi() = root("killall com.android.systemui")

    // A kill, not a force-stop: force-stopping Nothing Wallpaper drops the live wallpaper.
    suspend fun restartHooked() = root("killall com.android.systemui && (killall com.nothing.wallpaper || true)")

    suspend fun applyQsColumns(): Root.Result {
        // The shell only fabricates int-like types (0x10..0x1f) and strings; dimens need an overlay APK.
        val cmd = "cmd overlay fabricate --target com.android.systemui --name $QS_COLUMNS " +
            "com.android.systemui:integer/quick_settings_split_shade_num_columns 0x10 6 && " +
            "cmd overlay enable --user 0 com.android.shell:$QS_COLUMNS"
        return withContext(Dispatchers.IO) { Fabricated.apply(app, QS_COLUMNS, cmd) }
    }

    /** Whether the test overlay is on; null when su fails. */
    suspend fun testOverlayEnabled(): Boolean? =
        root("cmd overlay list --user 0 $TEST_OVERLAY").takeIf { it.code == 0 }?.out?.startsWith("[x]")

    suspend fun setTestOverlay(on: Boolean) = root("cmd overlay ${if (on) "enable" else "disable"} --user 0 $TEST_OVERLAY")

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

    private companion object {
        const val TEST_OVERLAY = "dev.ntweaks.overlay.test"
        const val QS_COLUMNS = "ntweaks_qs_split_columns"
    }
}
