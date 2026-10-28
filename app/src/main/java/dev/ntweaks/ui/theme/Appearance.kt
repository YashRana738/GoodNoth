package dev.ntweaks.ui.theme

import android.content.Context
import dev.ntweaks.Keys
import dev.ntweaks.clock.ColorPresets
import dev.ntweaks.clock.Preset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * How the GoodNoth app looks: KernelSU's theme options. [monet] off is Miuix's own colours; on, the scheme is
 * generated from [accent] (null is the wallpaper's) with [style] and [spec].
 */
data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Int? = null,
    val floatingBar: Boolean = true,
    val glass: Boolean = true,
    val monet: Boolean = true,
    val style: ThemePaletteStyle = ThemePaletteStyle.TonalSpot,
    val spec: ThemeColorSpec = ThemeColorSpec.Spec2025,
    val blur: Boolean = true,
    val predictiveBack: Boolean = true,
    val pager: PagerInterceptionMode = PagerInterceptionMode.CrossAxisInterceptor,
    val pageScale: Float = 1f,
) {
    fun isDark(systemDark: Boolean) = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    fun toMap(): Map<String, Any?> = mapOf(
        MODE to mode.name, ACCENT to accent, FLOATING to floatingBar, GLASS to glass, MONET to monet,
        STYLE to style.name, SPEC to spec.name, BLUR to blur, PREDICTIVE_BACK to predictiveBack, PAGER to pager.name,
        PAGE_SCALE to pageScale,
    )

    companion object {
        private const val MODE = "theme_mode"
        private const val ACCENT = "accent"
        private const val FLOATING = "floating_bar"
        private const val GLASS = "glass"
        private const val MONET = "monet"
        private const val STYLE = "palette_style"
        private const val SPEC = "color_spec"
        private const val BLUR = "blur"
        private const val PREDICTIVE_BACK = "predictive_back"
        private const val PAGER = "pager_mode"
        private const val PAGE_SCALE = "page_scale"
        val SCALES = 0.8f..1.1f

        fun read(all: Map<String, *>) = Appearance(
            mode = ThemeMode.entries.firstOrNull { it.name == all[MODE] } ?: ThemeMode.SYSTEM,
            accent = all[ACCENT] as? Int,
            floatingBar = all[FLOATING] as? Boolean ?: true,
            glass = all[GLASS] as? Boolean ?: true,
            monet = all[MONET] as? Boolean ?: true,
            style = ThemePaletteStyle.entries.firstOrNull { it.name == all[STYLE] } ?: ThemePaletteStyle.TonalSpot,
            spec = ThemeColorSpec.entries.firstOrNull { it.name == all[SPEC] } ?: ThemeColorSpec.Spec2025,
            blur = all[BLUR] as? Boolean ?: true,
            predictiveBack = all[PREDICTIVE_BACK] as? Boolean ?: true,
            pager = PagerInterceptionMode.entries.firstOrNull { it.name == all[PAGER] } ?: PagerInterceptionMode.CrossAxisInterceptor,
            pageScale = ((all[PAGE_SCALE] as? Float) ?: 1f).coerceIn(SCALES),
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
                    is Float -> putFloat(k, v)
                }
            }
        }.apply()
        state.value = a
        loaded = true
    }
}
