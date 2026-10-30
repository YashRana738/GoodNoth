package dev.ntweaks.ui.screen

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import dev.ntweaks.ui.suError
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun SystemScreen(module: ModuleState, actions: Actions) {
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    val prefs = remember(module.service) { module.service?.getRemotePreferences(Keys.PREFS_GROUP) }
    var pattern by remember(prefs) { mutableStateOf(prefs?.getString(Keys.SB_CLOCK_PATTERN, "").orEmpty()) }
    var editing by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<Boolean?>(null) } // null until su answers
    var overlayBusy by remember { mutableStateOf(false) }
    val applied = stringResource(R.string.applied)
    LaunchedEffect(module.root) { if (module.root == true) overlay = actions.testOverlayEnabled() }

    ListPage(stringResource(R.string.tab_system)) {
        item { SmallTitle(stringResource(R.string.status_bar)) }
        item {
            Card {
                ToggleSwitch(Toggle.SB_CLOCK, stringResource(R.string.toggle_sb_clock), stringResource(R.string.toggle_sb_clock_summary))
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.sb_clock_pattern),
                    summary = when {
                        prefs == null -> stringResource(R.string.status_inactive)
                        pattern.isEmpty() -> stringResource(R.string.stock)
                        else -> pattern
                    },
                    enabled = prefs != null && ToggleStore.on(Toggle.SB_CLOCK),
                    onClick = { editing = true },
                )
            }
        }
        item { RestartToApply(actions) }
        item { SmallTitle(stringResource(R.string.quick_settings)) }
        item {
            Card {
                ArrowPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.fabricate_qs_columns),
                    summary = stringResource(if (applying) R.string.running else R.string.fabricate_qs_columns_summary),
                    enabled = !applying,
                    onClick = {
                        applying = true
                        scope.launch {
                            val r = actions.applyQsColumns()
                            applying = false
                            toast(if (r.code == 0) applied else suError(r))
                        }
                    },
                )
            }
        }
        item { SmallTitle(stringResource(R.string.developer)) }
        item {
            Card {
                SwitchPreference(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.overlay_test),
                    summary = stringResource(if (overlayBusy) R.string.running else R.string.overlay_test_summary),
                    checked = overlay == true,
                    enabled = overlay != null && !overlayBusy,
                    onCheckedChange = { on ->
                        overlayBusy = true
                        scope.launch {
                            val r = actions.setTestOverlay(on)
                            if (r.code != 0) toast(suError(r))
                            overlay = actions.testOverlayEnabled()
                            overlayBusy = false
                        }
                    },
                )
            }
        }
    }

    if (prefs != null) PatternDialog(editing, pattern, onDismiss = { editing = false }) { p ->
        actions.saveClockPattern(prefs, p).also { if (it) { pattern = p; editing = false } }
    }
}

/** The clock format editor: [save] returns false for an invalid pattern, which keeps the dialog open with an error. */
@Composable
private fun PatternDialog(show: Boolean, current: String, onDismiss: () -> Unit, save: (String) -> Boolean) {
    var value by remember(show) { mutableStateOf(TextFieldValue(current)) }
    var invalid by remember(show) { mutableStateOf(false) }
    WindowDialog(
        show = show,
        title = stringResource(R.string.sb_clock_pattern_title),
        summary = stringResource(R.string.sb_clock_pattern_hint),
        onDismissRequest = onDismiss,
    ) {
        TextField(
            value = value,
            onValueChange = { value = it; invalid = false },
            label = stringResource(R.string.sb_clock_pattern),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (invalid) Text(
            stringResource(R.string.invalid_pattern),
            color = colorScheme.error,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
        Row(Modifier.padding(top = 16.dp)) {
            TextButton(text = stringResource(R.string.cancel), onClick = onDismiss, modifier = Modifier.weight(1f).focusRing())
            Spacer(Modifier.width(16.dp))
            TextButton(
                text = stringResource(R.string.save),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { if (!save(value.text.trim())) invalid = true },
                modifier = Modifier.weight(1f).focusRing(gap = true),
            )
        }
    }
}
