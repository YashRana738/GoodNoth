package dev.ntweaks.hook.clock

import android.util.Log
import io.github.libxposed.api.XposedInterface.HookHandle
import io.github.libxposed.api.XposedModule

/** Nothing's clock classes in one process. Names differ: SystemUI is readable, Wallpaper is R8-obfuscated. */
class ClockEnv(val provider: Class<*>, val baseView: Class<*>, val classLoader: ClassLoader)

object ClockEnvLocator {
    // Keeps its name in both apps; its superclass is the base clock view (NTClockView / obfuscated).
    private const val GENERAL_VIEW = "com.nothing.systemui.shared.clocks.view.GeneralClockView"
    private const val PROVIDER_TAG = "NTClockProvider"

    private fun baseView(cl: ClassLoader) = Class.forName(GENERAL_VIEW, false, cl).superclass!!

    fun systemUi(cl: ClassLoader) =
        ClockEnv(cl.loadClass("com.nothing.systemui.shared.clocks.NTClockProvider"), baseView(cl), cl)

    /**
     * The Wallpaper app's provider constructor logs `Log.d("NTClockProvider", "init")`. Catch that call, take
     * the constructing class from the stack, and hand it to [onReady] before the constructor returns.
     * If a clock view is built first, the tag has moved in an app update: [onMissing] runs once.
     */
    fun wallpaper(m: XposedModule, cl: ClassLoader, onMissing: () -> Unit, onReady: (ClockEnv) -> Unit) {
        val base = baseView(cl)
        val handles = mutableListOf<HookHandle>()
        var done = false
        fun finish() { done = true; handles.forEach { it.unhook() } }

        val logD = Log::class.java.getDeclaredMethod("d", String::class.java, String::class.java)
        handles += m.hook(logD).intercept { chain ->
            if (!done && chain.getArg(0) == PROVIDER_TAG && chain.getArg(1) == "init") {
                val provider = Throwable().stackTrace.asSequence()
                    .filter { it.methodName == "<init>" }
                    .mapNotNull { runCatching { Class.forName(it.className, false, cl) }.getOrNull() }
                    .firstOrNull { c -> c.declaredMethods.any { it.name == "getClocks" } }
                if (provider != null) {
                    finish()
                    onReady(ClockEnv(provider, base, cl))
                }
            }
            chain.proceed()
        }
        base.declaredConstructors.forEach { ctor ->
            handles += m.hook(ctor).intercept { chain ->
                if (!done) { finish(); onMissing() }
                chain.proceed()
            }
        }
    }
}
