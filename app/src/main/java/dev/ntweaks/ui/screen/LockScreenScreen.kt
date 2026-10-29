package dev.ntweaks.ui.screen

import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.FlatJson
import dev.ntweaks.ui.Actions
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import kotlin.math.roundToInt

@Composable
fun LockScreenScreen(module: ModuleState, actions: Actions) {
    val ctx = LocalContext.current
    val active = module.service != null
    val scope = rememberCoroutineScope()

    fun readMap(): Map<String, Any> =
        FlatJson.decode(Settings.Secure.getString(ctx.contentResolver, ClockSettings.CLOCK))

    var map by remember { mutableStateOf(readMap()) }
    DisposableEffect(ctx) {
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { map = readMap() }
        }
        ctx.contentResolver.registerContentObserver(Settings.Secure.getUriFor(ClockSettings.CLOCK), false, obs)
        onDispose { ctx.contentResolver.unregisterContentObserver(obs) }
    }

    val style = remember(map) { ClockStyle.read(map) }
    val color = remember(map) { ColorPrefs.read(map) }
    var aodScale by remember(style.aodScale) { mutableIntStateOf(style.aodScale) }
    var aodWeight by remember(style.aodWeight) { mutableIntStateOf(style.aodWeight) }

    fun save(vararg kv: Pair<String, Any>) {
        val updated = map.toMutableMap()
        kv.forEach { (k, v) -> updated[k] = v }
        map = updated
        scope.launch { actions.putClockSettings(*kv) }
    }

    val animKeys = listOf("smooth", "weight_bounce", "size_bounce", "both_bounce", "elastic")
    val animLabels = listOf(
        stringResource(R.string.aod_anim_smooth),
        stringResource(R.string.aod_anim_weight_bounce),
        stringResource(R.string.aod_anim_size_bounce),
        stringResource(R.string.aod_anim_both_bounce),
        stringResource(R.string.aod_anim_elastic),
    )
    val colorKeys = listOf("follow", "white")
    val colorLabels = listOf(
        stringResource(R.string.aod_color_follow),
        stringResource(R.string.aod_color_white),
    )

    ListPage(stringResource(R.string.tab_lock)) {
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
                        onClick = {
                            runCatching { ctx.startActivity(Intent().setClassName(WALLPAPER, LOCK_EDITOR)) }
                        },
                    )
                    if (!active && !module.checking) Text(
                        stringResource(R.string.status_inactive_detail),
                        fontSize = 14.sp,
                        color = colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        item { SmallTitle(stringResource(R.string.aod_title), modifier = Modifier.padding(top = 12.dp)) }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                BasicComponent(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.aod_scale_title),
                    summary = stringResource(R.string.aod_scale_summary),
                    endActions = { Text("$aodScale%", color = colorScheme.onSurfaceVariantActions) },
                    bottomAction = {
                        Slider(
                            value = aodScale.toFloat(),
                            onValueChange = { aodScale = ((it / 5f).roundToInt() * 5).coerceIn(50, 130) },
                            onValueChangeFinished = { save(Keys.CLOCK_AOD_SCALE to aodScale) },
                            valueRange = 50f..130f,
                            showKeyPoints = true,
                            keyPoints = listOf(75f, 100f, 125f),
                            magnetThreshold = 1f,
                        )
                    },
                )
                BasicComponent(
                    modifier = Modifier.focusRing(),
                    title = stringResource(R.string.aod_weight_title),
                    summary = stringResource(R.string.aod_weight_summary),
                    endActions = { Text("$aodWeight", color = colorScheme.onSurfaceVariantActions) },
                    bottomAction = {
                        Slider(
                            value = aodWeight.toFloat(),
                            onValueChange = { aodWeight = ((it / 100f).roundToInt() * 100).coerceIn(100, 900) },
                            onValueChangeFinished = { save(Keys.CLOCK_AOD_WEIGHT to aodWeight) },
                            valueRange = 100f..900f,
                            showKeyPoints = true,
                            keyPoints = (1..9).map { it * 100f },
                            magnetThreshold = 20f,
                        )
                    },
                )
                WindowDropdownPreference(
                    title = stringResource(R.string.aod_anim_title),
                    items = animLabels,
                    selectedIndex = animKeys.indexOf(style.aodAnim).coerceAtLeast(0),
                    modifier = Modifier.focusRing(),
                    onSelectedIndexChange = { i -> save(Keys.CLOCK_AOD_ANIM to animKeys[i]) },
                )
                WindowDropdownPreference(
                    title = stringResource(R.string.aod_color_title),
                    items = colorLabels,
                    selectedIndex = colorKeys.indexOf(color.aod).coerceAtLeast(0),
                    modifier = Modifier.focusRing(),
                    onSelectedIndexChange = { i -> save(Keys.CLOCK_COLOR_AOD to colorKeys[i]) },
                )
            }
        }
    }
}

private const val WALLPAPER = "com.nothing.wallpaper"
private const val LOCK_EDITOR = "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"
