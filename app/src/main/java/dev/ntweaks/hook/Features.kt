package dev.ntweaks.hook

import android.content.SharedPreferences
import dev.ntweaks.Keys

/** One independently installed hook group. A failing install disables only this feature. */
class Feature(val id: String, val install: () -> Unit)

/** Installs every feature, returning the IDs that failed. */
fun runAll(features: List<Feature>, log: (String, Throwable) -> Unit): List<String> =
    features.mapNotNull { f ->
        runCatching { f.install() }.exceptionOrNull()?.let { log(f.id, it); f.id }
    }

/** The switches on the app's Features page; off skips their hooks from the next start of SystemUI and Nothing Wallpaper. */
enum class Toggle(val key: String, val ids: Set<String>) {
    // The widget area and notification placement follow the custom clock's mode, so they go with it.
    CLOCK("on_clock", setOf(
        Keys.F_CLOCK_LIST, Keys.F_CLOCK_CREATE, Keys.F_CLOCK_DRAW, Keys.F_CLOCK_LAYOUT, Keys.F_CLOCK_DEPTH,
        Keys.F_CLOCK_WALLPAPER, Keys.F_STOCK_EDITOR, Keys.F_WIDGET_AREA, Keys.F_NOTIF_TOP,
    )),
    AOD_GLIDE("on_aod_glide", setOf(Keys.F_AOD_GLIDE)),
    DATE("on_date", setOf(Keys.F_DATE)),
    BOTTOM_TEXT("on_bottom_text", setOf(Keys.F_BOTTOM_TEXT)),
    SB_CLOCK("on_sb_clock", setOf(Keys.F_SB_CLOCK));

    fun on(prefs: SharedPreferences) = prefs.getBoolean(key, true)

    companion object {
        fun offIds(prefs: SharedPreferences) = entries.filterNot { it.on(prefs) }.flatMapTo(mutableSetOf()) { it.ids }
    }
}
