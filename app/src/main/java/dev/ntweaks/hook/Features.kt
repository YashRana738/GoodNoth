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

/**
 * The app's feature switches, each shown on the page of what it changes; all off until switched on. Off, or under a
 * parent that's off, skips its hooks from the next start of SystemUI and Nothing Wallpaper.
 */
enum class Toggle(val key: String, val parent: Toggle?, val ids: Set<String>) {
    LOCK("on_lock", null, emptySet()),
    // The widget area and notification placement follow the custom clock's mode, so they go with it.
    CLOCK("on_clock", LOCK, setOf(
        Keys.F_CLOCK_LIST, Keys.F_CLOCK_CREATE, Keys.F_CLOCK_DRAW, Keys.F_CLOCK_LAYOUT, Keys.F_CLOCK_DEPTH,
        Keys.F_CLOCK_WALLPAPER, Keys.F_STOCK_EDITOR, Keys.F_WIDGET_AREA, Keys.F_NOTIF_TOP,
    )),
    AOD_GLIDE("on_aod_glide", CLOCK, setOf(Keys.F_AOD_GLIDE)),
    DATE("on_date", CLOCK, setOf(Keys.F_DATE)),
    BOTTOM_TEXT("on_bottom_text", LOCK, setOf(Keys.F_BOTTOM_TEXT)),
    SB_CLOCK("on_sb_clock", null, setOf(Keys.F_SB_CLOCK));

    /** On by its own switch and every parent's, as [stored] says. */
    fun on(stored: (Toggle) -> Boolean): Boolean = stored(this) && parent?.on(stored) != false

    companion object {
        fun stored(prefs: SharedPreferences): (Toggle) -> Boolean = { prefs.getBoolean(it.key, false) }

        fun offIds(stored: (Toggle) -> Boolean) = entries.filterNot { it.on(stored) }.flatMapTo(mutableSetOf()) { it.ids }
    }
}
