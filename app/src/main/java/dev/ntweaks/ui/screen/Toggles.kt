package dev.ntweaks.ui.screen

import android.content.SharedPreferences
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.ntweaks.R
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import dev.ntweaks.ui.suError
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** The feature switches as every page shows them, and whether they changed since the hooked apps last started. */
object ToggleStore {
    private val stored = mutableStateMapOf<Toggle, Boolean>()
    private var applied by mutableStateOf<Set<String>>(emptySet())
    var prefs by mutableStateOf<SharedPreferences?>(null) // state: rows enable once the module's prefs connect
        private set

    fun bind(p: SharedPreferences?) {
        if (p === prefs) return
        prefs = p
        Toggle.entries.forEach { stored[it] = p?.getBoolean(it.key, false) ?: false }
        applied = offIds()
    }

    /** Reads every switch again, after something other than [set] changed them. */
    fun reload() {
        val p = prefs
        prefs = null
        bind(p)
    }

    fun stored(t: Toggle) = stored[t] ?: false

    /** On by its own switch and its parents'. */
    fun on(t: Toggle) = t.on(::stored)

    fun set(t: Toggle, v: Boolean) {
        val p = prefs ?: return
        p.edit().putBoolean(t.key, v).apply()
        stored[t] = v
    }

    val pending get() = offIds() != applied

    fun restarted() { applied = offIds() }

    private fun offIds() = Toggle.offIds(::stored)
}

/** A page's master switch: its own card at the top. */
@Composable
fun MasterSwitch(t: Toggle, title: String, summary: String) {
    val on = ToggleStore.stored(t)
    val lit = ToggleStore.on(t)
    val ink = colorScheme.onPrimaryContainer
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        colors = if (lit) CardDefaults.defaultColors(color = colorScheme.primaryContainer, contentColor = ink) else CardDefaults.defaultColors(),
    ) {
        SwitchPreference(
            modifier = Modifier.focusRing(),
            title = title,
            titleColor = if (lit) BasicComponentDefaults.titleColor(ink) else BasicComponentDefaults.titleColor(),
            summary = summary,
            summaryColor = if (lit) BasicComponentDefaults.summaryColor(ink.copy(alpha = 0.8f)) else BasicComponentDefaults.summaryColor(),
            checked = on,
            enabled = ToggleStore.prefs != null && t.parent?.let(ToggleStore::on) != false,
            onCheckedChange = { ToggleStore.set(t, it) },
        )
    }
}

/** A feature's switch inside a card; greyed while a parent is off. */
@Composable
fun ToggleSwitch(t: Toggle, title: String, summary: String) = SwitchPreference(
    modifier = Modifier.focusRing(),
    title = title,
    summary = summary,
    checked = ToggleStore.stored(t),
    enabled = ToggleStore.prefs != null && t.parent?.let(ToggleStore::on) != false,
    onCheckedChange = { ToggleStore.set(t, it) },
)

/** Shown while a switch changed: the hooks only read them when SystemUI and Nothing Wallpaper start. */
@Composable
fun RestartToApply(actions: Actions) {
    if (!ToggleStore.pending) return
    val toast = rememberToast()
    val scope = rememberCoroutineScope()
    var restarting by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        colors = CardDefaults.defaultColors(color = colorScheme.tertiaryContainer, contentColor = colorScheme.onTertiaryContainer),
    ) {
        ArrowPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.restart_apply),
            summary = stringResource(if (restarting) R.string.running else R.string.restart_apply_summary),
            enabled = !restarting,
            onClick = {
                restarting = true
                scope.launch {
                    val r = actions.restartHooked()
                    restarting = false
                    if (r.code == 0) ToggleStore.restarted() else toast(suError(r))
                }
            },
        )
    }
}
