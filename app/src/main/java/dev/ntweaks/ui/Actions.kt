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

    /** Updates keys inside [ClockSettings.CLOCK] in Settings.Secure, granting WRITE_SECURE_SETTINGS via su once if needed. */
    suspend fun putClockSettings(vararg kv: Pair<String, Any>) = withContext(Dispatchers.IO) {
        val cur = FlatJson.decode(Settings.Secure.getString(app.contentResolver, ClockSettings.CLOCK)).toMutableMap()
        kv.forEach { (k, v) -> cur[k] = v }
        val json = FlatJson.encode(cur)
        val wrote = runCatching { Settings.Secure.putString(app.contentResolver, ClockSettings.CLOCK, json) }.getOrDefault(false)
        if (!wrote) {
            val escaped = json.replace("'", "'\\''")
            Root.run("pm grant ${Keys.APP_PKG} android.permission.WRITE_SECURE_SETTINGS >/dev/null 2>&1; settings put secure ${ClockSettings.CLOCK} '$escaped'")
        }
    }

    private companion object {
        const val TEST_OVERLAY = "dev.ntweaks.overlay.test"
        const val QS_COLUMNS = "ntweaks_qs_split_columns"
    }
}
