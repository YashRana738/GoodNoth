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
 * top-centre), NTweaks' measure bigger instead (FaceDrawHook) so they stay crisp; both are moved by layout offset.
 */
object ClockLayoutHook {
    private var large: WeakReference<View>? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        m.hook(env.baseView.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { apply(chain.thisObject as View, prefs, chain.getArg(1) as Int, chain.getArg(2) as Int) } }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key)) FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.requestLayout() } } // re-measure (NTweaks faces), then onLayout applies
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /** The large clock's bottom edge on screen after scale and offset, or null before one is laid out. */
    fun clockBottom(): Int? {
        val v = large?.get()?.takeIf { it.isAttachedToWindow } ?: return null
        val loc = IntArray(2).also(v::getLocationOnScreen) // includes the offset; scale is about the top edge
        return loc[1] + (v.height * v.scaleY).toInt()
    }

    /** After onLayout: [l], [t] is the frame the parent gave the clock. */
    private fun apply(v: View, prefs: SharedPreferences, l: Int, t: Int) {
        if (!isLockClock(v)) return
        if (v.isShown || large?.get()?.isShown != true) large = WeakReference(v)
        val face = FaceCreateHook.faceOf[v]
        val style = ClockStyle.read(prefs.all, FaceCreateHook.idOf[v] ?: face)
        val screen = v.resources.displayMetrics
        val scale = if (face != null) 1f else style.scale // NTweaks faces already measured at this scale
        v.pivotX = v.width / 2f
        v.pivotY = 0f
        v.scaleX = scale
        v.scaleY = scale
        // Moved by its layout position, not translation: Nothing slides the clock in with translation (wake,
        // re-lock), and the warp ignores translation to measure where the clock rests. The parent sets the frame
        // again on every layout, so the offset doesn't add up.
        val centre = (((v.parent as? View)?.width ?: 0) - 2 * l - v.width).coerceAtLeast(0) / 2 // a narrowed face sits mid-slot
        v.offsetLeftAndRight(l + centre + (style.dx * screen.widthPixels).toInt() - v.left)
        v.offsetTopAndBottom(t + (style.dy * screen.heightPixels).toInt() - v.top)
        // Let a bigger or moved clock draw outside its slot.
        (v.parent as? ViewGroup)?.clipChildren = false
        ((v.parent as? View)?.parent as? ViewGroup)?.clipChildren = false
    }

    /** Both lock screen slots: with notifications showing, the face sits in lockscreen_clock_view, not _large. */
    private fun isLockClock(v: View) = v.id != View.NO_ID &&
        runCatching { v.resources.getResourceEntryName(v.id) in SLOTS }.getOrDefault(false)

    private val SLOTS = setOf("lockscreen_clock_view_large", "lockscreen_clock_view")
}
