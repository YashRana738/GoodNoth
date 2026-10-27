package dev.ntweaks.hook

import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.util.Log
import dev.ntweaks.BuildConfig
import dev.ntweaks.Keys
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

class ModuleMain : XposedModule() {
    override fun onPackageLoaded(param: PackageLoadedParam) {
        if (!param.isFirstPackage) return
        val cl = param.defaultClassLoader
        val prefs = getRemotePreferences(Keys.PREFS_GROUP)
        val features = when (param.packageName) {
            "com.android.systemui" -> listOf(
                Feature(Keys.F_SB_CLOCK) { StatusBarClock.install(this, cl, prefs) },
            )
            "com.nothing.wallpaper" -> emptyList()
            else -> return
        } + debugFeatures(cl)

        val failed = runAll(features) { id, t -> log(Log.ERROR, Keys.TAG, "feature $id failed", t) }
        log(Log.INFO, Keys.TAG, "${param.packageName}: ${features.size - failed.size}/${features.size} features, failed=$failed")
        reportStatus(param.packageName, failed)
    }

    private fun debugFeatures(cl: ClassLoader) =
        if (BuildConfig.DEBUG) listOf(Feature(Keys.F_DEBUG_BOGUS) { cl.loadClass("dev.ntweaks.DoesNotExist") })
        else emptyList()

    /** Tells the app which features failed, once the hooked process has an Application to send from. */
    private fun reportStatus(pkg: String, failed: List<String>) {
        val onCreate = Instrumentation::class.java.getDeclaredMethod("callApplicationOnCreate", Application::class.java)
        hook(onCreate).intercept { chain ->
            val result = chain.proceed()
            val app = chain.getArg(0) as Application
            if (app.packageName == pkg) {
                app.sendBroadcast(
                    Intent(Keys.ACTION_STATUS)
                        .setPackage(Keys.APP_PKG)
                        .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                        .putExtra(Keys.EXTRA_PKG, pkg)
                        .putExtra(Keys.EXTRA_FAILED, failed.toTypedArray()),
                )
            }
            result
        }
    }
}
