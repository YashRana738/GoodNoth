package dev.ntweaks.ui.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.ntweaks.R
import dev.ntweaks.ui.theme.ACCENTS
import dev.ntweaks.ui.theme.Appearance
import dev.ntweaks.ui.theme.AppearanceStore
import dev.ntweaks.ui.theme.ThemeMode
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun SettingsScreen(open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val a by AppearanceStore.flow.collectAsState()
    val set = { next: Appearance -> AppearanceStore.set(ctx, next) }
    ListPage(stringResource(R.string.tab_settings)) {
        item { SmallTitle(stringResource(R.string.appearance)) }
        item {
            Card {
                OverlayDropdownPreference(
                    title = stringResource(R.string.theme),
                    items = listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                    selectedIndex = a.mode.ordinal,
                    onSelectedIndexChange = { set(a.copy(mode = ThemeMode.entries[it])) },
                )
                OverlayDropdownPreference(
                    title = stringResource(R.string.accent),
                    items = listOf(stringResource(R.string.accent_monet)) + ACCENTS.map { it.label },
                    selectedIndex = a.accent?.let { c -> ACCENTS.indexOfFirst { it.swatch[0] == c } + 1 }?.coerceAtLeast(0) ?: 0,
                    onSelectedIndexChange = { set(a.copy(accent = if (it == 0) null else ACCENTS[it - 1].swatch[0])) },
                )
                SwitchPreference(
                    title = stringResource(R.string.floating_bar),
                    summary = stringResource(R.string.floating_bar_summary),
                    checked = a.floatingBar,
                    onCheckedChange = { set(a.copy(floatingBar = it)) },
                )
                SwitchPreference(
                    title = stringResource(R.string.glass),
                    summary = stringResource(R.string.glass_summary),
                    checked = a.glass,
                    enabled = a.floatingBar,
                    onCheckedChange = { set(a.copy(glass = it)) },
                )
            }
        }
        item { SmallTitle(stringResource(R.string.about)) }
        item {
            Card {
                ArrowPreference(title = stringResource(R.string.about_title), onClick = { open(Page.ABOUT) })
            }
        }
    }
}
