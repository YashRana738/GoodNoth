package dev.ntweaks.hook

import android.content.SharedPreferences
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockPattern
import io.github.libxposed.api.XposedModule
import java.util.Collections
import java.util.Date
import java.util.WeakHashMap

/** Phase 0 demo: replaces the status bar clock text with a user pattern. */
object StatusBarClock {
    private val live: MutableSet<TextView> = Collections.newSetFromMap(WeakHashMap())
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val clock = cl.loadClass("com.android.systemui.statusbar.policy.Clock")
        val getSmallTime = clock.getDeclaredMethod("getSmallTime")
        val showSeconds = clock.getDeclaredField("mShowSeconds").apply { isAccessible = true }
        val updateShowSeconds = clock.getDeclaredMethod("updateShowSeconds").apply { isAccessible = true }
        val updateClock = clock.getDeclaredMethod("updateClock").apply { isAccessible = true }

        fun pattern() = prefs.getString(Keys.SB_CLOCK_PATTERN, "").orEmpty()

        fun syncSeconds(view: TextView) {
            val want = ClockPattern.hasSeconds(pattern())
            if (showSeconds.getBoolean(view) != want) {
                showSeconds.setBoolean(view, want)
                updateShowSeconds.invoke(view)
            }
        }

        m.hook(getSmallTime).intercept { chain ->
            val stock = chain.proceed()
            val view = chain.thisObject as TextView
            live.add(view)
            runCatching { syncSeconds(view) } // the tuner resets it when the view reattaches
            ClockPattern.format(pattern(), Date(), view.textLocale) ?: stock
        }

        val main = android.os.Handler(android.os.Looper.getMainLooper())
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != Keys.SB_CLOCK_PATTERN) return@OnSharedPreferenceChangeListener
            main.post { live.toList().forEach { v -> runCatching { syncSeconds(v); updateClock.invoke(v) } } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }
}
