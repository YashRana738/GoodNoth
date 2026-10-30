package dev.ntweaks.ui.screen

import top.yukonga.miuix.kmp.icon.extended.Refresh
import dev.ntweaks.hook.Toggle
import dev.ntweaks.ui.Actions
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import android.content.SharedPreferences
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.ui.FontImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HsvHueSlider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

/** The lock screen and AOD bottom text: what it says and how it looks. BottomTextHook reads every change live. */
@Composable
fun BottomTextScreen(module: ModuleState, actions: Actions, onBack: () -> Unit) {
    val prefs = remember(module.service) { module.service?.getRemotePreferences(Keys.PREFS_GROUP) }
    var resetting by remember { mutableStateOf(false) }
    var epoch by remember { mutableIntStateOf(0) } // re-reads every setting from prefs after a reset
    ListPage(
        stringResource(R.string.bottom_text),
        onBack = onBack,
        bottom = false,
        actions = {
            if (prefs != null) IconButton(onClick = { resetting = true }, modifier = Modifier.padding(end = 16.dp).focusRing(CircleShape)) {
                Icon(MiuixIcons.Refresh, contentDescription = stringResource(R.string.bottom_reset))
            }
        },
    ) {
        if (prefs == null) {
            item { Text(stringResource(R.string.status_inactive_detail), color = colorScheme.error, modifier = Modifier.padding(12.dp)) }
            return@ListPage
        }
        item { MasterSwitch(Toggle.BOTTOM_TEXT, stringResource(R.string.toggle_bottom_text), stringResource(R.string.toggle_bottom_text_summary)) }
        item { RestartToApply(actions) }
        if (ToggleStore.on(Toggle.BOTTOM_TEXT)) item { key(epoch) { Column { BottomTextContent(prefs) } } }
    }
    WindowDialog(
        show = resetting,
        title = stringResource(R.string.bottom_reset),
        summary = stringResource(R.string.bottom_reset_summary),
        onDismissRequest = { resetting = false },
    ) {
        Row {
            TextButton(text = stringResource(R.string.cancel), onClick = { resetting = false }, modifier = Modifier.weight(1f).focusRing())
            Spacer(Modifier.width(16.dp))
            TextButton(
                text = stringResource(R.string.reset),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = {
                    prefs?.edit()?.apply { Keys.BOTTOM_KEYS.forEach(::remove) }?.apply()
                    epoch++
                    resetting = false
                },
                modifier = Modifier.weight(1f).focusRing(gap = true),
            )
        }
    }
}

@Composable
private fun BottomTextContent(prefs: SharedPreferences) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(prefs.getString(Keys.BOTTOM_MODE, MODES[0]) ?: MODES[0]) }
    var text by remember { mutableStateOf(prefs.getString(Keys.BOTTOM_TEXT, "").orEmpty()) }
    var font by remember { mutableStateOf(prefs.getString(Keys.BOTTOM_FONT, null)?.let(FontSpec::parse)) }
    var weight by remember { mutableStateOf(if (prefs.contains(Keys.BOTTOM_WEIGHT)) prefs.getInt(Keys.BOTTOM_WEIGHT, 400) else null) }
    var size by remember { mutableFloatStateOf(prefs.getInt(Keys.BOTTOM_SIZE, 100).toFloat()) }
    var caps by remember { mutableStateOf(prefs.getBoolean(Keys.BOTTOM_CAPS, false)) }
    var color by remember { mutableStateOf(if (prefs.contains(Keys.BOTTOM_COLOR)) Color(prefs.getInt(Keys.BOTTOM_COLOR, -1) or BLACK) else null) }
    var opacity by remember { mutableFloatStateOf(prefs.getInt(Keys.BOTTOM_OPACITY, 100).toFloat()) }
    var editing by remember { mutableStateOf(false) }
    var choosingFont by remember { mutableStateOf(false) }

    // The picker moves on every drag frame; SystemUI only needs where it settles.
    LaunchedEffect(color) {
        delay(120)
        prefs.edit().apply { color?.let { putInt(Keys.BOTTOM_COLOR, it.toArgb() and 0xFFFFFF) } ?: remove(Keys.BOTTOM_COLOR) }.apply()
    }

    val face = remember(font, weight) { font?.let { FontImport.typeface(ctx, it, weight ?: 400) } }
    Preview(
        text = when (mode) {
            "custom" -> text.ifEmpty { stringResource(R.string.not_set) }
            "charging" -> stringResource(R.string.bottom_preview_charging)
            else -> stringResource(R.string.bottom_preview_stock)
        }.let { if (caps) it.uppercase() else it },
        family = face?.let(::FontFamily),
        weight = weight?.let(::FontWeight),
        sizeSp = 15f * size / 100f,
        color = (color ?: Color.White).copy(alpha = opacity / 100f),
    )

    SmallTitle(stringResource(R.string.bottom_section_content), modifier = Modifier.padding(top = 12.dp))
    Card {
        WindowDropdownPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.bottom_mode),
            items = listOf(stringResource(R.string.bottom_mode_stock), stringResource(R.string.bottom_mode_custom), stringResource(R.string.bottom_mode_charging)),
            selectedIndex = MODES.indexOf(mode).coerceAtLeast(0),
            onSelectedIndexChange = { mode = MODES[it]; prefs.edit().putString(Keys.BOTTOM_MODE, mode).apply() },
        )
        AnimatedVisibility(mode == "custom") {
            ArrowPreference(
                modifier = Modifier.focusRing(),
                title = stringResource(R.string.bottom_custom_text),
                summary = text.ifEmpty { stringResource(R.string.not_set) },
                onClick = { editing = true },
            )
        }
    }

    SmallTitle(stringResource(R.string.bottom_section_style), modifier = Modifier.padding(top = 12.dp))
    Card {
        ArrowPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.bottom_font),
            summary = font?.let(FontImport::label) ?: stringResource(R.string.bottom_stock),
            onClick = { choosingFont = true },
        )
        WindowDropdownPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.bottom_weight),
            items = listOf(stringResource(R.string.bottom_stock)) + WEIGHTS.map { "$it" },
            selectedIndex = weight?.let { WEIGHTS.indexOf(it) + 1 }?.coerceAtLeast(0) ?: 0,
            onSelectedIndexChange = {
                weight = if (it == 0) null else WEIGHTS[it - 1]
                prefs.edit().apply { weight?.let { w -> putInt(Keys.BOTTOM_WEIGHT, w) } ?: remove(Keys.BOTTOM_WEIGHT) }.apply()
            },
        )
        PercentSlider(stringResource(R.string.bottom_size), size, 70f..160f, { size = it }) { prefs.edit().putInt(Keys.BOTTOM_SIZE, size.toInt()).apply() }
        SwitchPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.bottom_caps),
            checked = caps,
            onCheckedChange = { caps = it; prefs.edit().putBoolean(Keys.BOTTOM_CAPS, it).apply() },
        )
    }

    SmallTitle(stringResource(R.string.bottom_section_colour), modifier = Modifier.padding(top = 12.dp))
    Card {
        SwitchPreference(
            modifier = Modifier.focusRing(),
            title = stringResource(R.string.bottom_custom_colour),
            summary = stringResource(R.string.bottom_custom_colour_summary),
            checked = color != null,
            onCheckedChange = { color = if (it) Color(0xFF30B0C7) else null },
        )
        AnimatedVisibility(color != null) {
            ColourPicker(color ?: Color.White) { color = it }
        }
        PercentSlider(stringResource(R.string.bottom_opacity), opacity, 10f..100f, { opacity = it }) { prefs.edit().putInt(Keys.BOTTOM_OPACITY, opacity.toInt()).apply() }
    }
    Spacer(Modifier.padding(bottom = 24.dp))

    TextDialog(editing, text, onDismiss = { editing = false }) {
        text = it
        prefs.edit().putString(Keys.BOTTOM_TEXT, it).apply()
        editing = false
    }
    FontDialog(choosingFont, font, onDismiss = { choosingFont = false }) {
        font = it
        prefs.edit().apply { it?.let { f -> putString(Keys.BOTTOM_FONT, f.encode()) } ?: remove(Keys.BOTTOM_FONT) }.apply()
        choosingFont = false
    }
}

/** The bottom text as it'll look, on black like the lock screen's darkest wallpapers and AOD. */
@Composable
private fun Preview(text: String, family: FontFamily?, weight: FontWeight?, sizeSp: Float, color: Color) {
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 96.dp)
            .background(Color.Black, RoundedCornerShape(16.dp)).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = sizeSp.sp, fontFamily = family, fontWeight = weight, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PercentSlider(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, def: Int = 100, onDone: () -> Unit) =
    BasicComponent(
        modifier = Modifier.focusRing(),
        title = title,
        endActions = { Text("${value.toInt()}%  ($def%)", color = colorScheme.onSurfaceVariantActions) },
        bottomAction = {
            Slider(value = value, onValueChange = onChange, onValueChangeFinished = onDone, modifier = Modifier.holdsPager(), valueRange = range)
        },
    )

/**
 * A full picker: a saturation/brightness square to drag across, a hue bar, an exact hex code and quick swatches.
 * Hue lives in its own state so it survives greys and black, where the colour alone has none.
 */
@Composable
private fun ColourPicker(color: Color, onChange: (Color) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    fun emit() = onChange(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))))
    fun take(c: Color) {
        val f = FloatArray(3).also { android.graphics.Color.colorToHSV(c.toArgb(), it) }
        if (f[1] > 0f && f[2] > 0f) hue = f[0]
        sat = f[1]; value = f[2]
        onChange(c)
    }
    var hex by remember(color) { mutableStateOf(TextFieldValue(hexOf(color))) }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).holdsPager()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(color, CircleShape).border(1.dp, colorScheme.outline, CircleShape))
            Spacer(Modifier.width(12.dp))
            TextField(
                value = hex,
                onValueChange = { v -> hex = v; parseHex(v.text)?.let(::take) },
                label = stringResource(R.string.bottom_hex),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        SatValSquare(hue, sat, value, Modifier.padding(top = 12.dp)) { s, v -> sat = s; value = v; emit() }
        Box(Modifier.padding(top = 12.dp)) {
            // Miuix takes hue in degrees but reports the slider as a 0..1 fraction.
            HsvHueSlider(hue, { hue = it * 360f; emit() })
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SWATCHES.forEach { c ->
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(c).border(1.dp, colorScheme.outline, CircleShape)
                        .clickable { take(c) },
                )
            }
        }
    }
}

/** Saturation left to right, brightness bottom to top, for [hue]; tap or drag anywhere. */
@Composable
private fun SatValSquare(hue: Float, sat: Float, value: Float, modifier: Modifier, onChange: (Float, Float) -> Unit) {
    val update by rememberUpdatedState(onChange)
    val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    Box(
        // Shaped backgrounds rather than a clip, so the thumb shows whole at the edges.
        modifier.fillMaxWidth().aspectRatio(1.6f)
            .background(Brush.horizontalGradient(listOf(Color.White, pure)), RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                fun at(p: Offset) = update((p.x / size.width).coerceIn(0f, 1f), 1f - (p.y / size.height).coerceIn(0f, 1f))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    at(down.position)
                    drag(down.id) { at(it.position); it.consume() }
                }
            }
            .drawWithContent {
                drawContent()
                val c = Offset(sat * size.width, (1f - value) * size.height)
                drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                drawCircle(Color.Black.copy(alpha = 0.4f), 13.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            },
    )
}

@Composable
private fun FontDialog(show: Boolean, current: FontSpec?, onDismiss: () -> Unit, pick: (FontSpec?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var specs by remember { mutableStateOf<List<FontSpec>>(emptyList()) }
    LaunchedEffect(show) {
        if (show) specs = withContext(Dispatchers.IO) {
            FontImport.BUNDLED + FontImport.nothing() + runCatching { FontImport.imported() }.getOrDefault(emptyList()) + FontImport.phone()
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        // A provider that won't open the file, or the module service gone, mustn't crash the app.
        scope.launch { withContext(Dispatchers.IO) { runCatching { FontImport.import(ctx, uri) }.getOrNull() }?.let(pick) }
    }
    WindowDialog(show = show, title = stringResource(R.string.bottom_font), onDismissRequest = onDismiss) {
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            item { FontRow(stringResource(R.string.bottom_stock), null, current == null) { pick(null) } }
            items(specs, key = { it.encode() }) { spec ->
                val face = remember(spec) { FontImport.typeface(ctx, spec, 400) }
                FontRow(FontImport.label(spec), face?.let(::FontFamily), spec == current) { pick(spec) }
            }
        }
        Row(Modifier.padding(top = 12.dp)) {
            TextButton(text = stringResource(R.string.cancel), onClick = onDismiss, modifier = Modifier.weight(1f).focusRing())
            Spacer(Modifier.width(16.dp))
            TextButton(
                text = stringResource(R.string.bottom_font_import),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { import.launch(arrayOf("font/*", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")) },
                modifier = Modifier.weight(1f).focusRing(gap = true),
            )
        }
    }
}

@Composable
private fun FontRow(label: String, family: FontFamily?, selected: Boolean, onClick: () -> Unit) = Text(
    label,
    fontSize = 18.sp,
    fontFamily = family,
    color = if (selected) colorScheme.primary else colorScheme.onSurface,
    modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).focusRing().padding(vertical = 12.dp, horizontal = 4.dp),
)

@Composable
private fun TextDialog(show: Boolean, current: String, onDismiss: () -> Unit, save: (String) -> Unit) {
    var value by remember(show) { mutableStateOf(TextFieldValue(current)) }
    WindowDialog(
        show = show,
        title = stringResource(R.string.bottom_custom_text),
        summary = stringResource(R.string.bottom_custom_hint),
        onDismissRequest = onDismiss,
    ) {
        TextField(
            value = value,
            onValueChange = { value = it },
            label = stringResource(R.string.bottom_custom_text),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.padding(top = 16.dp)) {
            TextButton(text = stringResource(R.string.cancel), onClick = onDismiss, modifier = Modifier.weight(1f).focusRing())
            Spacer(Modifier.width(16.dp))
            TextButton(
                text = stringResource(R.string.save),
                colors = ButtonDefaults.textButtonColorsPrimary(),
                onClick = { save(value.text.trim()) },
                modifier = Modifier.weight(1f).focusRing(gap = true),
            )
        }
    }
}

private fun hexOf(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)

/** "#RRGGBB" or "RRGGBB" (any case) as an opaque colour; anything else is null. */
internal fun parseHex(s: String): Color? =
    s.trim().removePrefix("#").takeIf { it.length == 6 && it.all { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' } }
        ?.let { Color(it.toLong(16).toInt() or BLACK) }

private const val BLACK = 0xFF000000.toInt()
private val MODES = listOf("stock", "custom", "charging")
private val WEIGHTS = listOf(100, 200, 300, 400, 500, 600, 700, 800, 900)
private val SWATCHES = listOf(0xFFFFFFFF, 0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00, 0xFF34C759, 0xFF30B0C7, 0xFF007AFF, 0xFFAF52DE).map(::Color)
