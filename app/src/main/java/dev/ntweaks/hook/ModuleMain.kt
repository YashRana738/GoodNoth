package dev.ntweaks.hook

import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import dev.ntweaks.BuildConfig
import dev.ntweaks.Keys
import dev.ntweaks.hook.clock.AodShift
import dev.ntweaks.hook.clock.ClockEnv
import dev.ntweaks.hook.clock.ClockLayoutHook
import dev.ntweaks.hook.clock.ClockEnvLocator
import dev.ntweaks.hook.clock.DepthMask
import dev.ntweaks.hook.clock.DepthOverlapHook
import dev.ntweaks.hook.clock.FaceCreateHook
import dev.ntweaks.hook.clock.FaceDrawHook
import dev.ntweaks.hook.clock.FaceListHook
import dev.ntweaks.hook.clock.WidgetAreaHook
import dev.ntweaks.hook.stock.ClockSheet
import dev.ntweaks.hook.stock.BoxGestures
import dev.ntweaks.hook.stock.DepthToggle
import dev.ntweaks.hook.stock.EditorBox
import dev.ntweaks.hook.stock.PreviewDate
import dev.ntweaks.hook.stock.StockEditor
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

class ModuleMain : XposedModule() {
    private lateinit var pkg: String
    private var app: Application? = null
    private val failed = mutableListOf<String>()
    private var off = emptySet<String>() // switched off in the app

    override fun onPackageLoaded(param: PackageLoadedParam) {
        if (!param.isFirstPackage) return
        pkg = param.packageName
        val cl = param.defaultClassLoader
        val prefs = getRemotePreferences(Keys.PREFS_GROUP)
        off = Toggle.offIds(Toggle.stored(prefs))
        val features = when (pkg) {
            "com.android.systemui" -> {
                // The lock screen clock is set in Nothing's editor (Secure); the status bar and bottom text stay in the app.
                val clock = SecurePrefs()
                listOf(
                    Feature(Keys.F_SB_CLOCK) { StatusBarClock.install(this, cl, prefs) },
                    Feature(Keys.F_CLOCK_DEPTH) { DepthMask.install(this, cl) },
                    Feature(Keys.F_WIDGET_AREA) { WidgetAreaHook.install(this, cl, clock) },
                    Feature(Keys.F_NOTIF_TOP) { ClockLayoutHook.installSystemUi(this, cl, clock) },
                    Feature(Keys.F_AOD_GLIDE) { AodShift.install(this, cl) },
                    Feature(Keys.F_DATE) { DateHook.install(this, cl, clock) },
                    Feature(Keys.F_BOTTOM_TEXT) { BottomTextHook.install(this, cl, prefs) },
                ) + clockFeatures(clock) { ClockEnvLocator.systemUi(cl) }
            }
            "com.nothing.wallpaper" -> listOf(
                // The custom clock is edited here, staged in StockEditor.draft until Nothing's Done.
                Feature(Keys.F_STOCK_EDITOR) { StockEditor.install(this, cl); ClockSheet.install(this, cl); EditorBox.install(this, cl); BoxGestures.install(this, cl); runCatching { DepthToggle.install(this, cl) }.onFailure { log(Log.WARN, Keys.TAG, "depth toggle unavailable", it) }; PreviewDate.install(this, cl, StockEditor.draft) },
                Feature(Keys.F_CLOCK_WALLPAPER) {
                    ClockEnvLocator.wallpaper(this, cl, onMissing = { fail(listOf(Keys.F_CLOCK_WALLPAPER)) }) { env ->
                        install(clockFeatures(StockEditor.draft) { env } + Feature(Keys.F_CLOCK_DEPTH) { DepthOverlapHook.install(this, env.classLoader) { app } })
                    }
                },
            )
            else -> return
        } + debugFeatures(cl)

        runCatching { hookAppCreate() }.onFailure { log(android.util.Log.ERROR, Keys.TAG, "app create hook failed", it) }
        install(features)
    }

    /** The clock features, shared by both processes; [env] is resolved inside each feature's guard. */
    private fun clockFeatures(prefs: SharedPreferences, env: () -> ClockEnv) = listOf(
        Feature(Keys.F_CLOCK_LIST) { FaceListHook.install(this, env()) },
        Feature(Keys.F_CLOCK_CREATE) { FaceCreateHook.install(this, env()) },
        Feature(Keys.F_CLOCK_DRAW) { FaceDrawHook.install(this, env(), prefs) },
        Feature(Keys.F_CLOCK_LAYOUT) { ClockLayoutHook.install(this, env(), prefs) },
    )

    private fun install(all: List<Feature>) {
        val features = all.filter { it.id !in off }
        val ids = runAll(features) { id, t -> log(Log.ERROR, Keys.TAG, "feature $id failed", t) }
        log(Log.INFO, Keys.TAG, "$pkg: ${features.size - ids.size}/${features.size} features, failed=$ids, off=${all.filter { it.id in off }.map { it.id }}")
        if (ids.isNotEmpty()) fail(ids)
    }

    private fun fail(ids: List<String>) {
        failed += ids
        report()
    }

    private fun debugFeatures(cl: ClassLoader) =
        if (BuildConfig.DEBUG) listOf(Feature(Keys.F_DEBUG_BOGUS) { cl.loadClass("dev.ntweaks.DoesNotExist") })
        else emptyList()

    /** Captures the Application so status can be sent now and again whenever a later feature fails. */
    private fun hookAppCreate() {
        val onCreate = Instrumentation::class.java.getDeclaredMethod("callApplicationOnCreate", Application::class.java)
        hook(onCreate).intercept { chain ->
            val result = chain.proceed()
            val a = chain.getArg(0) as Application
            if (a.packageName == pkg && app == null) {
                app = a
                if (pkg == "com.nothing.wallpaper") StockEditor.seedFrom(a)
                report()
            }
            result
        }
    }

    /** Tells the app which features failed in this process. Before Application exists it waits for [hookAppCreate]. */
    private fun report() {
        app?.sendBroadcast(
            Intent(Keys.ACTION_STATUS)
                .setPackage(Keys.APP_PKG)
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                .putExtra(Keys.EXTRA_PKG, pkg)
                .putExtra(Keys.EXTRA_FAILED, failed.toTypedArray()),
        )
    }
}
