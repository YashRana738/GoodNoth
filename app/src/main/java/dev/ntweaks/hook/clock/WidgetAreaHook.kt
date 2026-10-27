package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewTreeObserver
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.hidesWidgets
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/** Hides Nothing's lock screen widgets area under big clocks (hide_widgets auto/on/off). SystemUI only. */
object WidgetAreaHook {
    private const val FACE_SETTING = "lock_screen_custom_clock_face"
    private var container: WeakReference<View>? = null
    private var hide = false
    private var requested = View.VISIBLE // what Nothing last asked for; restored when we stop hiding
    private var visibleTop = Int.MAX_VALUE // the container's top while it was last laid out visible
    private var face: String? = null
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
            if (key in Keys.CLOCK_KEYS) container?.get()?.let { c -> c.post { update(c, prefs) } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    private fun attach(c: View, prefs: SharedPreferences) {
        if (container?.get() === c) return
        container = WeakReference(c)
        requested = c.visibility
        val resolver = c.context.contentResolver
        fun readFace() {
            face = Settings.Secure.getString(resolver, FACE_SETTING)?.let { Regex("\"clockId\":\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
        }
        readFace()
        resolver.registerContentObserver(Settings.Secure.getUriFor(FACE_SETTING), false, object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { readFace(); update(c, prefs) }
        })
        // Clock size, position and face changes all end in a layout pass.
        c.viewTreeObserver.addOnGlobalLayoutListener(ViewTreeObserver.OnGlobalLayoutListener { update(c, prefs) })
        update(c, prefs)
    }

    private fun update(c: View, prefs: SharedPreferences) {
        if (c.visibility != View.GONE && c.isLaidOut) visibleTop = IntArray(2).also(c::getLocationOnScreen)[1]
        val style = ClockStyle.read(prefs.all, face)
        val now = hidesWidgets(style.hideWidgets, face, ClockLayoutHook.clockBottom() ?: 0, visibleTop)
        if (now == hide) return
        hide = now
        c.visibility = if (now) View.GONE else requested
    }
}
