package dev.ntweaks.ui.screen

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.R
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import dev.ntweaks.ui.suError
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

/** The custom clock: its master switch, Nothing's editor where it's styled, its companions and a reset. */
@Composable
fun ClockScreen(module: ModuleState, actions: Actions, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val active = module.service != null
    var resetting by remember { mutableStateOf(false) }
    val done = stringResource(R.string.clock_reset_done)
    ListPage(
        stringResource(R.string.clock_face),
        onBack = onBack,
        bottom = false,
        actions = {
            if (module.root == true) IconButton(onClick = { resetting = true }, modifier = Modifier.padding(end = 16.dp).focusRing(CircleShape)) {
                Icon(MiuixIcons.Refresh, contentDescription = stringResource(R.string.clock_reset))
            }
        },
    ) {
        item { MasterSwitch(Toggle.CLOCK, stringResource(R.string.toggle_clock), stringResource(R.string.toggle_clock_summary)) }
        item { RestartToApply(actions) }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.lock_editor_title), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.lock_editor_body),
                        fontSize = 15.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    TextButton(
                        text = stringResource(R.string.lock_editor_open),
                        enabled = active,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).focusRing(gap = true),
                        onClick = { runCatching { ctx.startActivity(Intent().setClassName(WALLPAPER, LOCK_EDITOR)) } },
                    )
                }
            }
        }
        item { SmallTitle(stringResource(R.string.clock_more), modifier = Modifier.padding(top = 12.dp)) }
        item {
            Card {
                ToggleSwitch(Toggle.AOD_GLIDE, stringResource(R.string.toggle_aod_glide), stringResource(R.string.toggle_aod_glide_summary))
                ToggleSwitch(Toggle.DATE, stringResource(R.string.toggle_date), stringResource(R.string.toggle_date_summary))
            }
        }
    }
    WindowDialog(
        show = resetting,
        title = stringResource(R.string.clock_reset),
        summary = stringResource(R.string.clock_reset_summary),
        onDismissRequest = { resetting = false },
    ) {
        Row {
            TextButton(text = stringResource(R.string.cancel), onClick = { resetting = false }, modifier = Modifier.weight(1f).focusRing())
            Spacer(Modifier.width(16.dp))
            TextButton(
                text = stringResource(R.string.reset),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = {
                    resetting = false
                    ToggleStore.set(Toggle.AOD_GLIDE, true)
                    ToggleStore.set(Toggle.DATE, true)
                    scope.launch { actions.resetClock().let { toast(if (it.code == 0) done else suError(it)) } }
                },
                modifier = Modifier.weight(1f).focusRing(gap = true),
            )
        }
    }
}

private const val WALLPAPER = "com.nothing.wallpaper"
private const val LOCK_EDITOR = "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"
