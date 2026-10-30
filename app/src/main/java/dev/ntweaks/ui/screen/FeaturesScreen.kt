package dev.ntweaks.ui.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import dev.ntweaks.ui.suError
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** Turns GoodNoth's hook groups on or off; the hooks read these when SystemUI and Nothing Wallpaper start. */
@Composable
fun FeaturesScreen(module: ModuleState, actions: Actions, onBack: () -> Unit) {
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val prefs = remember(module.service) { module.service?.getRemotePreferences(Keys.PREFS_GROUP) }
    var on by remember(prefs) { mutableStateOf(Toggle.entries.associateWith { t -> prefs?.let(t::on) ?: true }) }
    var changed by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }
    ListPage(stringResource(R.string.features), onBack = onBack, bottom = false) {
        item {
            Text(
                stringResource(if (prefs == null) R.string.status_inactive_detail else R.string.features_hint),
                fontSize = 15.sp,
                color = if (prefs == null) colorScheme.error else colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp),
            )
        }
        item {
            Card(Modifier.padding(top = 12.dp)) {
                Toggle.entries.forEach { t ->
                    val (title, summary) = labels(t)
                    SwitchPreference(
                        modifier = Modifier.focusRing(),
                        title = stringResource(title),
                        summary = stringResource(summary),
                        checked = on.getValue(t),
                        enabled = prefs != null,
                        onCheckedChange = { v ->
                            prefs?.edit()?.putBoolean(t.key, v)?.apply()
                            on = on + (t to v)
                            changed = true
                        },
                    )
                }
            }
        }
        item {
            Card(Modifier.padding(top = 12.dp)) {
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.features_apply),
                    summary = stringResource(
                        when {
                            restarting -> R.string.running
                            changed -> R.string.features_apply_pending
                            else -> R.string.features_apply_summary
                        },
                    ),
                    enabled = !restarting,
                    onClick = {
                        restarting = true
                        scope.launch {
                            val r = actions.restartHooked()
                            restarting = false
                            if (r.code == 0) changed = false else toast(suError(r))
                        }
                    },
                )
            }
        }
    }
}

private fun labels(t: Toggle) = when (t) {
    Toggle.CLOCK -> R.string.toggle_clock to R.string.toggle_clock_summary
    Toggle.AOD_GLIDE -> R.string.toggle_aod_glide to R.string.toggle_aod_glide_summary
    Toggle.DATE -> R.string.toggle_date to R.string.toggle_date_summary
    Toggle.BOTTOM_TEXT -> R.string.bottom_text to R.string.toggle_bottom_text_summary
    Toggle.SB_CLOCK -> R.string.toggle_sb_clock to R.string.toggle_sb_clock_summary
}
