package dev.ntweaks.ui.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.R
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun LockScreenScreen(module: ModuleState, actions: Actions, open: (Page) -> Unit) {
    val active = module.service != null
    val on = ToggleStore.on(Toggle.LOCK)
    ListPage(stringResource(R.string.tab_lock)) {
        item { MasterSwitch(Toggle.LOCK, stringResource(R.string.toggle_lock), stringResource(R.string.toggle_lock_summary)) }
        if (!active && !module.checking) item {
            Text(
                stringResource(R.string.status_inactive_detail),
                fontSize = 14.sp,
                color = colorScheme.error,
                modifier = Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp),
            )
        }
        item { RestartToApply(actions) }
        item { SmallTitle(stringResource(R.string.lock_more), modifier = Modifier.padding(top = 12.dp)) }
        item {
            Card {
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.clock_face),
                    summary = stringResource(R.string.clock_face_summary),
                    enabled = active && on,
                    onClick = { open(Page.CLOCK) },
                )
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.bottom_text),
                    summary = stringResource(R.string.bottom_text_summary),
                    enabled = active && on,
                    onClick = { open(Page.BOTTOM_TEXT) },
                )
            }
        }
    }
}
