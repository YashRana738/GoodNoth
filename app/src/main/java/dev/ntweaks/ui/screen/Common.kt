package dev.ntweaks.ui.screen

import android.widget.Toast
import java.util.Collections
import java.util.WeakHashMap
import androidx.compose.foundation.border
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.ntweaks.R
import dev.ntweaks.ui.component.BlurredBar
import dev.ntweaks.ui.component.floatingBarBottomPadding
import dev.ntweaks.ui.component.rememberBlurBackdrop
import io.github.libxposed.service.XposedService
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Pages that open over the tabs. */
enum class Page { CLOCK, THEME, FEATURE_STATUS, ABOUT, BOTTOM_TEXT }

/**
 * Keeps horizontal drags on sliders off Miuix's cross-axis tab swipe, which reads every touch before the page does.
 * Switching the swipe off mid-drag drops it from the touch path and cancels the slider with it, so MainActivity
 * switches it off ([active]) a frame before a touch on one of these controls reaches Compose.
 */
object PagerHold {
    var active by mutableStateOf(false)
    private val zones: MutableSet<LayoutCoordinates> = Collections.newSetFromMap(WeakHashMap())

    fun covers(x: Float, y: Float) = zones.any { it.isAttached && it.boundsInWindow().contains(Offset(x, y)) }
    fun add(c: LayoutCoordinates) { zones += c }
}

/** Marks a horizontally dragged control (see [PagerHold]). */
fun Modifier.holdsPager() = onGloballyPositioned(PagerHold::add)

/**
 * The module as the app sees it: still waiting for Vector, bound ([service]) or not, what Vector reported about
 * itself ([framework]), and whether su works.
 */
data class ModuleState(
    val checking: Boolean = true,
    val service: XposedService? = null,
    val framework: FrameworkInfo? = null,
    val root: Boolean? = null,
)

/** What Vector reports about itself, read once when it binds: the getters are binder calls that throw once it dies. */
data class FrameworkInfo(val name: String, val version: String, val api: Int) {
    companion object {
        fun read(get: () -> FrameworkInfo): FrameworkInfo? = runCatching(get).getOrNull()
    }
}

/** Whether the bar floats (true) or is docked; tab lists leave room for it. */
val LocalFloatingBar = compositionLocalOf { true }

/** Whether bars blur what scrolls under them. */
val LocalBlur = compositionLocalOf { true }

/** Bottom room for a tab's list so its last row scrolls clear of the bar. */
@Composable
fun listBottomPadding() = if (LocalFloatingBar.current) BAR_HEIGHT + 12.dp + floatingBarBottomPadding()
    else BAR_HEIGHT + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

private val BAR_HEIGHT = 64.dp

/** A tab or page: Miuix large title that collapses on scroll, then [content] as a list. [onBack] adds a back arrow. */
@Composable
fun ListPage(
    title: String,
    onBack: (() -> Unit)? = null,
    bottom: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val scroll = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop(LocalBlur.current)
    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    title = title,
                    color = if (backdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                    scrollBehavior = scroll,
                    navigationIcon = {
                        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.padding(start = 16.dp).focusRing(CircleShape)) {
                            Icon(MiuixIcons.Back, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = actions,
                )
            }
        },
        // Popups are hosted once at the app root, so dialogs outside a page's Scaffold show too.
        popupHost = {},
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal),
    ) { inner ->
        val bottomPad = if (bottom) listBottomPadding() else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 12.dp
        // The list is the top bar's blur source.
        Box(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier.fillMaxHeight().overScrollVertical().nestedScroll(scroll.nestedScrollConnection).padding(horizontal = 12.dp),
                contentPadding = PaddingValues(top = inner.calculateTopPadding(), bottom = bottomPad),
                overscrollEffect = null,
                content = content,
            )
        }
    }
}

/**
 * A 2dp accent ring while this control, or the clickable inside it, has keyboard focus. Miuix's own focus
 * highlight is a slight lightening (about 1.2:1), too faint to find with a keyboard. [gap] draws the ring 5dp
 * outside the control, for buttons filled with the accent the ring would otherwise vanish into.
 */
@Composable
fun Modifier.focusRing(shape: Shape = RoundedCornerShape(16.dp), gap: Boolean = false): Modifier {
    var focused by remember { mutableStateOf(false) }
    val ring = MiuixTheme.colorScheme.primary
    return onFocusChanged { focused = it.hasFocus }.then(
        when {
            !focused -> Modifier
            !gap -> Modifier.border(2.dp, ring, shape)
            // Drawn outside the bounds so the button keeps its size.
            else -> Modifier.drawWithContent {
                drawContent()
                val out = 5.dp.toPx()
                drawRoundRect(
                    ring, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out),
                    CornerRadius(size.height / 2 + out), style = Stroke(2.dp.toPx()),
                )
            }
        },
    )
}

/** Shows a root failure (or any short message) the system way. */
@Composable
fun rememberToast(): (String) -> Unit {
    val ctx = LocalContext.current
    return { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
}
