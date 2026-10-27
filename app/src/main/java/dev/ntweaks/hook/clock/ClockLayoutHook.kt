package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import dev.ntweaks.Keys
import io.github.libxposed.api.XposedModule

/** Places the custom clock in the lock screen's clock slots. Nothing's own faces are left as Nothing lays them out. */
object ClockLayoutHook {
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        m.hook(env.baseView.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { apply(chain.thisObject as View) } }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key)) FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.requestLayout() } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    private fun apply(v: View) {
        if (FaceCreateHook.faceOf[v] == null || !isLockClock(v)) return
        // Let the custom clock draw outside its slot.
        (v.parent as? ViewGroup)?.clipChildren = false
        ((v.parent as? View)?.parent as? ViewGroup)?.clipChildren = false
    }

    /** Both lock screen slots: with notifications showing, the face sits in lockscreen_clock_view, not _large. */
    private fun isLockClock(v: View) = v.id != View.NO_ID &&
        runCatching { v.resources.getResourceEntryName(v.id) in SLOTS }.getOrDefault(false)

    private val SLOTS = setOf("lockscreen_clock_view_large", "lockscreen_clock_view")
}
