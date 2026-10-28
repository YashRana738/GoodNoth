package dev.ntweaks.ui.theme

import android.content.Context
import dev.ntweaks.Keys
import dev.ntweaks.clock.ColorPresets
import dev.ntweaks.clock.Preset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How the GoodNoth app looks. [accent] null is the wallpaper's (Monet). */
data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Int? = null,
    val floatingBar: Boolean = true,
    val glass: Boolean = true,
) {
    fun isDark(systemDark: Boolean) = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun toMap(): Map<String, Any?> = mapOf(MODE to mode.name, ACCENT to accent, FLOATING to floatingBar, GLASS to glass)

    companion object {
        private const val MODE = "theme_mode"
        private const val ACCENT = "accent"
        private const val FLOATING = "floating_bar"
        private const val GLASS = "glass"

        fun read(all: Map<String, *>) = Appearance(
            mode = ThemeMode.entries.firstOrNull { it.name == all[MODE] } ?: ThemeMode.SYSTEM,
            accent = all[ACCENT] as? Int,
            floatingBar = all[FLOATING] as? Boolean ?: true,
            glass = all[GLASS] as? Boolean ?: true,
        )
    }
}

/** The colours the accent can be besides Monet: the clock's solid presets, without white (it has no hue to theme from). */
val ACCENTS: List<Preset> = ColorPresets.all(0, 0)
    .filter { it.values[Keys.CLOCK_COLOR_MODE] == "custom" && it.swatch[0] != 0xFFFFFFFF.toInt() }

/** The app's appearance in its own local prefs (not the module's remote prefs SystemUI reads). */
object AppearanceStore {
    private val state = MutableStateFlow(Appearance())
    val flow: StateFlow<Appearance> = state
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun get(ctx: Context): Appearance {
        if (!loaded) { state.value = Appearance.read(prefs(ctx).all); loaded = true }
        return state.value
    }

    fun set(ctx: Context, a: Appearance) {
        prefs(ctx).edit().apply {
            clear()
            a.toMap().forEach { (k, v) ->
                when (v) {
                    is String -> putString(k, v)
                    is Int -> putInt(k, v)
                    is Boolean -> putBoolean(k, v)
                }
            }
        }.apply()
        state.value = a
        loaded = true
    }
}
