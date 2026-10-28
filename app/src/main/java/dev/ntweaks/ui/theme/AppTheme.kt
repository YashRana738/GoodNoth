package dev.ntweaks.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/** Miuix themed from [appearance]: its own colours, or with Monet a scheme from the accent (or the wallpaper's, via Material's dynamic colours). */
@Composable
fun AppTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = appearance.isDark(isSystemInDarkTheme())
    val monet = appearance.monet
    val key = appearance.accent?.let(::Color)
        ?: (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
    val mode = when (appearance.mode) {
        ThemeMode.SYSTEM -> if (monet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
        ThemeMode.LIGHT -> if (monet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        ThemeMode.DARK -> if (monet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    }
    MiuixTheme(controller = ThemeController(mode, keyColor = if (monet) key else null, colorSpec = appearance.spec, paletteStyle = appearance.style, isDark = dark)) {
        LaunchedEffect(dark) {
            val window = (context as? Activity)?.window ?: return@LaunchedEffect
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        CompositionLocalProvider(LocalContentColor provides MiuixTheme.colorScheme.onBackground, content = content)
    }
}
