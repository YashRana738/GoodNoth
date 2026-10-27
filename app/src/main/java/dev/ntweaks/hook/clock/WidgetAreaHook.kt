package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.view.View
import dev.ntweaks.clock.ClockSettings
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/** Hides Nothing's lock screen widgets area while Expand clock area is on. SystemUI only; [prefs] is SecurePrefs. */
object WidgetAreaHook {
    private var container: WeakReference<View>? = null
    private var hide = false
    private var requested = View.VISIBLE // what Nothing last asked for; restored when we stop hiding
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val section = cl.loadClass("com.nothing.systemui.keyguard.ui.view.layout.sections.NTWidgetContainerSection")
        val bindData = section.declaredMethods.first { it.name == "bindData" && it.parameterCount == 1 }
        m.hook(bindData).intercept { chain ->
            val result = chain.proceed()
            val parent = chain.getArg(0) as View
            val id = parent.resources.getIdentifier("nt_widget_host_view_container", "id", parent.context.packageName)
            parent.findViewById<View>(id)?.let { c -> attach(c, prefs) }
            result
        }
        // Nothing's binder keeps setting the container VISIBLE/INVISIBLE; keep it GONE while hidden.
        m.hook(View::class.java.getMethod("setVisibility", Int::class.java)).intercept { chain ->
            if (chain.thisObject !== container?.get()) return@intercept chain.proceed()
            if (chain.getArg(0) != View.GONE || !hide) requested = chain.getArg(0) as Int
            if (hide) chain.proceed(arrayOf(View.GONE)) else chain.proceed()
        }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ClockSettings.EXPAND || key == ClockSettings.FACE) container?.get()?.let { c -> c.post { update(c, prefs) } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    private fun attach(c: View, prefs: SharedPreferences) {
        if (container?.get() === c) return
        container = WeakReference(c)
        requested = c.visibility
        update(c, prefs)
    }

    private fun update(c: View, prefs: SharedPreferences) {
        val now = ClockSettings.customActive(prefs.getBoolean(ClockSettings.EXPAND, false), prefs.getString(ClockSettings.FACE, null))
        if (now == hide) return
        hide = now
        c.visibility = if (now) View.GONE else requested
    }
}
