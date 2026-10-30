package dev.ntweaks.ui

import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import dev.ntweaks.App
import dev.ntweaks.Keys
import dev.ntweaks.ui.component.BottomBar
import dev.ntweaks.ui.component.Tab
import dev.ntweaks.ui.component.rememberBlurBackdrop
import dev.ntweaks.ui.screen.AboutScreen
import dev.ntweaks.ui.screen.FeatureStatusScreen
import dev.ntweaks.ui.screen.ClockScreen
import dev.ntweaks.ui.screen.ToggleStore
import dev.ntweaks.ui.screen.FrameworkInfo
import dev.ntweaks.ui.screen.HomeScreen
import dev.ntweaks.ui.screen.LocalBlur
import dev.ntweaks.ui.screen.SettingsScreen
import dev.ntweaks.ui.screen.ThemeScreen
import dev.ntweaks.ui.screen.SystemScreen
import dev.ntweaks.ui.screen.LocalFloatingBar
import dev.ntweaks.ui.screen.LockScreenScreen
import dev.ntweaks.ui.screen.ModuleState
import dev.ntweaks.ui.screen.BottomTextScreen
import dev.ntweaks.ui.screen.Page
import dev.ntweaks.ui.screen.PagerHold
import dev.ntweaks.ui.theme.AppTheme
import dev.ntweaks.ui.theme.AppearanceStore
import io.github.libxposed.service.XposedService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

class MainActivity : ComponentActivity() {
    private val module = mutableStateOf(ModuleState())
    private val onService: (XposedService?) -> Unit = { s ->
        val framework = s?.let { FrameworkInfo.read { FrameworkInfo(it.frameworkName, it.frameworkVersion, it.apiVersion) } }
        // Vector binds a moment after launch: a null before that is "still checking", not "not active".
        runOnUiThread {
            module.value = module.value.copy(service = s, framework = framework, checking = module.value.checking && s == null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppearanceStore.get(this)
        App.addServiceListener(onService)
        val actions = Actions(applicationContext)
        setContent { Root(module.value, actions) { module.value = it(module.value) } }
    }

    // A touch on a slider waits a frame, for the tab swipe to be out of the touch path (see PagerHold).
    private val held = ArrayList<MotionEvent>()

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (held.isEmpty() && (ev.actionMasked != MotionEvent.ACTION_DOWN || !PagerHold.covers(ev.x, ev.y))) return pass(ev)
        if (held.isEmpty()) {
            PagerHold.active = true
            window.decorView.postOnAnimation {
                window.decorView.post { held.toList().also { held.clear() }.forEach { pass(it); it.recycle() } }
            }
        }
        held += MotionEvent.obtain(ev)
        return true
    }

    private fun pass(ev: MotionEvent) = super.dispatchTouchEvent(ev).also {
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) PagerHold.active = false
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
        val prefs = module.service?.getRemotePreferences(Keys.PREFS_GROUP)
        prefs?.let(actions::keepTogglesOnce)
        ToggleStore.bind(prefs)
        prefs?.let { actions.resetClockOnce(it) }
    }
    AppTheme(appearance) {
        val pager = rememberPagerState { Tab.entries.size }
        var page by rememberSaveable { mutableStateOf<Page?>(null) }
        val scope = rememberCoroutineScope()
        val surface = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop { drawRect(surface); drawContent() }
        val blurBackdrop = rememberBlurBackdrop(appearance.blur)
        val intercept = appearance.pager == PagerInterceptionMode.CrossAxisInterceptor
        // How far the predictive back gesture has pulled the open page, 0 to 1.
        var back by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(page) { if (page != null) back = 0f }
        val systemDensity = LocalDensity.current
        val density = remember(systemDensity, appearance.pageScale) {
            Density(systemDensity.density * appearance.pageScale, systemDensity.fontScale)
        }
        CompositionLocalProvider(
            LocalDensity provides density,
            LocalFloatingBar provides appearance.floatingBar,
            LocalBlur provides appearance.blur,
        ) {
            // An open page covers the tabs; they leave keyboard focus and TalkBack until it closes.
            val focus = LocalFocusManager.current
            LaunchedEffect(page) { if (page != null) focus.clearFocus() }
            val covered = if (page == null) Modifier else Modifier
                .focusProperties { onEnter = { cancelFocusChange() } }
                .focusGroup()
                .clearAndSetSemantics {}
            Box(Modifier.fillMaxSize().background(surface)) {
                Box(Modifier.fillMaxSize().then(covered)) {
                    // The docked bar blurs the pager; the floating glass bar refracts it.
                    Box(if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                        HorizontalPager(
                            state = pager,
                            beyondViewportPageCount = Tab.entries.size - 1,
                            modifier = Modifier.fillMaxSize()
                                .pagerGestureOverride(pager, appearance.pager, enabled = !PagerHold.active)
                                .then(if (appearance.floatingBar && appearance.glass) Modifier.layerBackdrop(backdrop) else Modifier),
                            overscrollEffect = null,
                            userScrollEnabled = !intercept && !PagerHold.active,
                            pageNestedScrollConnection = if (intercept) PagerGestureNestedScrollConnection
                                else PagerDefaults.pageNestedScrollConnection(pager, Orientation.Horizontal),
                            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = PagerNavigationSpringSpec),
                        ) { i ->
                            when (Tab.entries[i]) {
                                Tab.HOME -> HomeScreen(module)
                                Tab.LOCK -> LockScreenScreen(module, actions) { page = it }
                                Tab.SYSTEM -> SystemScreen(module, actions)
                                Tab.SETTINGS -> SettingsScreen(actions) { page = it }
                            }
                        }
                    }
                    BottomBar(
                        selected = pager.targetPage,
                        onSelect = { scope.launch { pager.animateScrollToPage(it) } },
                        backdrop = backdrop,
                        blurBackdrop = blurBackdrop,
                        appearance = appearance,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                AnimatedVisibility(
                    visible = page != null,
                    enter = slideInHorizontally { it },
                    exit = slideOutHorizontally { it },
                ) {
                    if (appearance.predictiveBack) PredictiveBackHandler { events ->
                        try {
                            events.collect { back = it.progress }
                            page = null
                        } catch (e: CancellationException) {
                            back = 0f
                            throw e
                        }
                    } else BackHandler { page = null }
                    // Keep the last page while the exit slide runs: page is already null by then.
                    var shown by remember { mutableStateOf(page) }
                    page?.let { shown = it }
                    Box(
                        Modifier.fillMaxSize()
                            // Takes every touch, so drags in the list's side gutters don't reach the pager behind.
                            .pointerInput(Unit) {}
                            .graphicsLayer { translationX = back * size.width / 3; scaleX = 1f - back * 0.08f; scaleY = scaleX }
                            .background(surface),
                    ) {
                        when (shown) {
                            Page.CLOCK -> ClockScreen(module, actions) { page = null }
                            Page.FEATURE_STATUS -> FeatureStatusScreen { page = null }
                            Page.ABOUT -> AboutScreen { page = null }
                            Page.THEME -> ThemeScreen { page = null }
                            Page.BOTTOM_TEXT -> BottomTextScreen(module, actions) { page = null }
                            null -> Unit
                        }
                    }
                }
                MiuixPopupUtils.MiuixPopupHost()
            }
        }
    }
}

private const val CHECK_MS = 3000L
