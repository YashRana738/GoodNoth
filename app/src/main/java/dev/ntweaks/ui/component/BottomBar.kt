package dev.ntweaks.ui.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.R
import dev.ntweaks.ui.theme.Appearance
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The app's tabs, in pager order. System is tweaks to SystemUI, hence the tuning icon. */
enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    HOME(R.string.tab_home, MiuixIcons.Home),
    LOCK(R.string.tab_lock, MiuixIcons.Lock),
    SYSTEM(R.string.tab_system, MiuixIcons.Tune),
    SETTINGS(R.string.tab_settings, MiuixIcons.Settings),
}

/** Space the floating bar keeps below itself: above the gesture bar, or a margin without one. */
@Composable
fun floatingBarBottomPadding(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    .let { inset -> if (inset != 0.dp) 8.dp + inset else 28.dp }

/**
 * KernelSU's floating glass bar refracting [backdrop], or with [Appearance.floatingBar] off a bar docked to the
 * bottom edge, frosted over [blurBackdrop] when there is one.
 */
@Composable
fun BottomBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    blurBackdrop: LayerBackdrop?,
    appearance: Appearance,
    modifier: Modifier = Modifier,
) {
    if (!appearance.floatingBar) {
        BlurredBar(blurBackdrop, modifier) {
            NavigationBar(color = if (blurBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface) {
                Tab.entries.forEachIndexed { i, tab ->
                    NavigationBarItem(
                        modifier = Modifier.weight(1f),
                        icon = tab.icon,
                        label = stringResource(tab.label),
                        selected = selected == i,
                        onClick = { onSelect(i) },
                    )
                }
            }
        }
        return
    }
    FloatingBottomBar(
        modifier = modifier.padding(start = 28.dp, end = 28.dp, bottom = floatingBarBottomPadding()),
        selectedIndex = selected,
        onSelected = onSelect,
        backdrop = backdrop,
        tabsCount = Tab.entries.size,
        isBlurEnabled = appearance.glass,
    ) { activate ->
        Tab.entries.forEachIndexed { i, tab ->
            FloatingBottomBarItem(selected = selected == i, onClick = { activate(i) }, modifier = Modifier.defaultMinSize(minWidth = 76.dp)) {
                val label = stringResource(tab.label)
                Icon(imageVector = tab.icon, contentDescription = label)
                // Ellipsis, not KernelSU's Visible: at large font sizes a label would otherwise run into its neighbour.
                Text(text = label, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
