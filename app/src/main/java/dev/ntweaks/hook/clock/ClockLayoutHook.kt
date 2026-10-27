package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * Size and position for the large lock screen clock, every face: Nothing's faces are scaled as views (pivot
 * top-centre), NTweaks' measure bigger instead (FaceDrawHook) so they stay crisp; both are moved by translation.
 */
object ClockLayoutHook {
    private var large: WeakReference<View>? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        m.hook(env.baseView.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { apply(chain.thisObject as View, prefs) } }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in Keys.CLOCK_KEYS) FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.requestLayout(); apply(v, prefs) } } // NTweaks faces re-measure
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /** The large clock's bottom edge on screen after scale and offset, or null before one is laid out. */
    fun clockBottom(): Int? {
        val v = large?.get()?.takeIf { it.isAttachedToWindow } ?: return null
        val loc = IntArray(2).also(v::getLocationOnScreen) // includes translation; scale is about the top edge
        return loc[1] + (v.height * v.scaleY).toInt()
    }

    private fun apply(v: View, prefs: SharedPreferences) {
        if (!isLarge(v)) return
        large = WeakReference(v)
        val face = FaceCreateHook.faceOf[v]
        val style = ClockStyle.read(prefs.all, face)
        val screen = v.resources.displayMetrics
        val scale = if (face != null) 1f else style.scale // NTweaks faces already measured at this scale
        v.pivotX = v.width / 2f
        v.pivotY = 0f
        v.scaleX = scale
        v.scaleY = scale
        v.translationX = style.dx * screen.widthPixels
        v.translationY = style.dy * screen.heightPixels
        // Let a bigger or moved clock draw outside its slot.
        (v.parent as? ViewGroup)?.clipChildren = false
        ((v.parent as? View)?.parent as? ViewGroup)?.clipChildren = false
    }

    private fun isLarge(v: View) = v.id != View.NO_ID &&
        runCatching { v.resources.getResourceEntryName(v.id) == "lockscreen_clock_view_large" }.getOrDefault(false)
}
