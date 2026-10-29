package dev.ntweaks.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.ntweaks.R
import dev.ntweaks.ui.theme.ACCENTS
import dev.ntweaks.ui.theme.Appearance
import dev.ntweaks.ui.theme.AppearanceStore
import dev.ntweaks.ui.theme.ThemeMode
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode

/** KernelSU's theme options, grouped as its theme page groups them, then About. */
@Composable
fun SettingsScreen(open: (Page) -> Unit) {
    val ctx = LocalContext.current
    val a by AppearanceStore.flow.collectAsState()
    val set = { next: Appearance -> AppearanceStore.set(ctx, next) }
    val card = Modifier.padding(top = 12.dp).fillMaxWidth()
    ListPage(stringResource(R.string.tab_settings)) {
        item { SmallTitle(stringResource(R.string.appearance)) }
        item {
            TabRow(
                modifier = Modifier.focusRing(),
                tabs = listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                selectedTabIndex = a.mode.ordinal,
                onTabSelected = { set(a.copy(mode = ThemeMode.entries[it])) },
            )
        }
        item {
            Card(card) {
                SwitchPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.monet),
                    summary = stringResource(R.string.monet_summary),
                    checked = a.monet,
                    onCheckedChange = { set(a.copy(monet = it)) },
                )
                AnimatedVisibility(a.monet) {
                    Column {
                        WindowDropdownPreference(
                            modifier = Modifier.focusRing(),
                            title = stringResource(R.string.accent),
                            items = listOf(stringResource(R.string.accent_monet)) + ACCENTS.map { it.label },
                            selectedIndex = a.accent?.let { c -> ACCENTS.indexOfFirst { it.swatch[0] == c } + 1 }?.coerceAtLeast(0) ?: 0,
                            onSelectedIndexChange = { set(a.copy(accent = if (it == 0) null else ACCENTS[it - 1].swatch[0])) },
                        )
                        WindowDropdownPreference(
                            modifier = Modifier.focusRing(),
                            title = stringResource(R.string.color_style),
                            items = ThemePaletteStyle.entries.map { words(it.name) },
                            selectedIndex = a.style.ordinal,
                            onSelectedIndexChange = { set(a.copy(style = ThemePaletteStyle.entries[it])) },
                        )
                        WindowDropdownPreference(
                            modifier = Modifier.focusRing(),
                            title = stringResource(R.string.color_spec),
                            items = ThemeColorSpec.entries.map { it.name.removePrefix("Spec") },
                            selectedIndex = a.spec.ordinal,
                            onSelectedIndexChange = { set(a.copy(spec = ThemeColorSpec.entries[it])) },
                        )
                    }
                }
            }
        }
        item {
            Card(card) {
                SwitchPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.blur),
                    summary = stringResource(R.string.blur_summary),
                    checked = a.blur,
                    onCheckedChange = { set(a.copy(blur = it)) },
                )
                SwitchPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.floating_bar),
                    summary = stringResource(R.string.floating_bar_summary),
                    checked = a.floatingBar,
                    onCheckedChange = { set(a.copy(floatingBar = it)) },
                )
                AnimatedVisibility(a.floatingBar) {
                    SwitchPreference(
                        modifier = Modifier.focusRing(),
                        title = stringResource(R.string.glass),
                        summary = stringResource(R.string.glass_summary),
                        checked = a.glass,
                        onCheckedChange = { set(a.copy(glass = it)) },
                    )
                }
            }
        }
        item {
            Card(card) {
                SwitchPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.predictive_back),
                    summary = stringResource(R.string.predictive_back_summary),
                    checked = a.predictiveBack,
                    onCheckedChange = { set(a.copy(predictiveBack = it)) },
                )
                WindowDropdownPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.pager_gesture),
                    items = listOf(stringResource(R.string.pager_default), stringResource(R.string.pager_cross_axis), stringResource(R.string.pager_ios)),
                    selectedIndex = a.pager.ordinal,
                    onSelectedIndexChange = { set(a.copy(pager = PagerInterceptionMode.entries[it])) },
                )
                PageScale(a.pageScale) { set(a.copy(pageScale = it)) }
            }
        }
        item { SmallTitle(stringResource(R.string.about), modifier = Modifier.padding(top = 12.dp)) }
        item {
            Card {
                ArrowPreference(title = stringResource(R.string.about_title), modifier = Modifier.focusRing(), onClick = { open(Page.ABOUT) })
            }
        }
    }
}

/** Page scale as KernelSU sets it: a stepped slider, applied when the finger lifts so the page doesn't resize mid-drag. */
@Composable
private fun PageScale(scale: Float, onChange: (Float) -> Unit) {
    var value by remember(scale) { mutableFloatStateOf(scale) }
    BasicComponent(
        modifier = Modifier.focusRing(),
        title = stringResource(R.string.page_scale),
        summary = stringResource(R.string.page_scale_summary),
        endActions = { Text("${(value * 100).toInt()}%", color = colorScheme.onSurfaceVariantActions) },
        bottomAction = {
            Slider(
                value = value,
                onValueChange = { value = it },
                onValueChangeFinished = { onChange(value) },
                modifier = Modifier.holdsPager(),
                valueRange = Appearance.SCALES,
                showKeyPoints = true,
                keyPoints = listOf(0.8f, 0.9f, 1f, 1.1f),
                magnetThreshold = 0.01f,
            )
        },
    )
}

/** "FruitSalad" as "Fruit salad". */
private fun words(name: String) = name.replace(Regex("(?<=.)([A-Z])")) { " " + it.value.lowercase() }
