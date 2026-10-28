package dev.ntweaks.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.ntweaks.App
import dev.ntweaks.Keys
import dev.ntweaks.ui.component.BottomBar
import dev.ntweaks.ui.component.Tab
import dev.ntweaks.ui.screen.AboutScreen
import dev.ntweaks.ui.screen.FeatureStatusScreen
import dev.ntweaks.ui.screen.HomeScreen
import dev.ntweaks.ui.screen.SettingsScreen
import dev.ntweaks.ui.screen.SystemScreen
import dev.ntweaks.ui.screen.LocalFloatingBar
import dev.ntweaks.ui.screen.LockScreenScreen
import dev.ntweaks.ui.screen.ModuleState
import dev.ntweaks.ui.screen.Page
import dev.ntweaks.ui.theme.AppTheme
import dev.ntweaks.ui.theme.AppearanceStore
import io.github.libxposed.service.XposedService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    private val module = mutableStateOf(ModuleState())
    private val onService: (XposedService?) -> Unit = { s ->
        // Vector binds a moment after launch: a null before that is "still checking", not "not active".
        runOnUiThread { module.value = module.value.copy(service = s, checking = module.value.checking && s == null) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppearanceStore.get(this)
        App.addServiceListener(onService)
        val actions = Actions(applicationContext)
        setContent { Root(module.value, actions) { module.value = it(module.value) } }
    }

    override fun onDestroy() {
        App.removeServiceListener(onService)
        super.onDestroy()
    }
}

@Composable
private fun Root(module: ModuleState, actions: Actions, update: ((ModuleState) -> ModuleState) -> Unit) {
    val appearance by AppearanceStore.flow.collectAsState()
    LaunchedEffect(Unit) {
        launch { delay(CHECK_MS); update { it.copy(checking = false) } }
        val root = actions.rootGranted()
        update { it.copy(root = root) }
    }
    LaunchedEffect(module.service) {
        module.service?.getRemotePreferences(Keys.PREFS_GROUP)?.let { actions.resetClockOnce(it) }
    }
    AppTheme(appearance) {
        val pager = rememberPagerState { Tab.entries.size }
        var page by rememberSaveable { mutableStateOf<Page?>(null) }
        val scope = rememberCoroutineScope()
        val surface = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop { drawRect(surface); drawContent() }
        CompositionLocalProvider(LocalFloatingBar provides appearance.floatingBar) {
            Box(Modifier.fillMaxSize().background(surface)) {
                HorizontalPager(
                    state = pager,
                    beyondViewportPageCount = Tab.entries.size - 1,
                    // The glass bar refracts what's under it: the pager is its backdrop.
                    modifier = Modifier.fillMaxSize().then(if (appearance.floatingBar && appearance.glass) Modifier.layerBackdrop(backdrop) else Modifier),
                ) { i ->
                    when (Tab.entries[i]) {
                        Tab.HOME -> HomeScreen(module, actions) { page = it }
                        Tab.LOCK -> LockScreenScreen(module)
                        Tab.SYSTEM -> SystemScreen(module, actions)
                        Tab.SETTINGS -> SettingsScreen { page = it }
                    }
                }
                BottomBar(
                    selected = pager.targetPage,
                    onSelect = { scope.launch { pager.animateScrollToPage(it) } },
                    backdrop = backdrop,
                    appearance = appearance,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                AnimatedVisibility(
                    visible = page != null,
                    enter = slideInHorizontally { it },
                    exit = slideOutHorizontally { it },
                ) {
                    BackHandler { page = null }
                    // Keep the last page while the exit slide runs: page is already null by then.
                    var shown by remember { mutableStateOf(page) }
                    page?.let { shown = it }
                    Box(Modifier.fillMaxSize().background(surface)) {
                        when (shown) {
                            Page.FEATURE_STATUS -> FeatureStatusScreen { page = null }
                            Page.ABOUT -> AboutScreen { page = null }
                            null -> Unit
                        }
                    }
                }
            }
        }
    }
}

private const val CHECK_MS = 3000L
