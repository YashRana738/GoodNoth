package dev.ntweaks.ui.screen

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
enum class Page { FEATURE_STATUS, ABOUT }

/** The module as the app sees it: still waiting for Vector, bound ([service]) or not, and whether su works. */
data class ModuleState(val checking: Boolean = true, val service: XposedService? = null, val root: Boolean? = null)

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
fun ListPage(title: String, onBack: (() -> Unit)? = null, bottom: Boolean = true, content: LazyListScope.() -> Unit) {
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
                        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.padding(start = 16.dp)) {
                            Icon(MiuixIcons.Back, contentDescription = "Back")
                        }
                    },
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

/** Shows a root failure (or any short message) the system way. */
@Composable
fun rememberToast(): (String) -> Unit {
    val ctx = LocalContext.current
    return { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
}
