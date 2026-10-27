package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockBox
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.Frame
import dev.ntweaks.hook.customClockActive
import io.github.libxposed.api.XposedModule

/**
 * While the custom clock is on, it fills the box on the lock screen (from under the date row to 35% of the screen)
 * at its saved size and position, and the notifications start below the box. Nothing's own faces are left alone.
 */
object ClockLayoutHook {
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly
    private var screenH = 0 // the keyguard window's height, from the last clock laid out
    private var density = 1f

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        val setMeasured = View::class.java.getDeclaredMethod("setMeasuredDimension", Int::class.java, Int::class.java).apply { isAccessible = true }
        m.hook(env.baseView.getDeclaredMethod("onMeasure", Int::class.java, Int::class.java)).intercept { chain ->
            val result = chain.proceed()
            val v = chain.thisObject as View
            target(v, prefs)?.let { f -> setMeasured.invoke(v, f.w.toInt(), f.h.toInt()) } // measured, not scaled: crisp text
            result
        }
        m.hook(env.baseView.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { place(chain.thisObject as View, prefs) } }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key) || key == ClockSettings.EXPAND || key == ClockSettings.FACE)
                FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.requestLayout() } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /** SystemUI: the notification stack's top on the keyguard is fed from a placeholder view's bounds. */
    fun installNotifications(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val vm = cl.loadClass("com.android.systemui.keyguard.ui.viewmodel.KeyguardRootViewModel")
        val bounds = vm.getDeclaredMethod("onNotificationContainerBoundsChanged", Float::class.java, Float::class.java, Boolean::class.java)
        m.hook(bounds).intercept { chain ->
            val top = chain.getArg(0) as Float
            if (screenH == 0 || !prefs.customClockActive()) return@intercept chain.proceed()
            val floor = ClockBox.bottom(screenH) + GAP_DP * density
            chain.proceed(arrayOf(maxOf(top, floor), chain.getArg(1), chain.getArg(2)))
        }
    }

    /** Where the custom clock goes on screen, or null when it isn't on or [v] isn't the lock screen clock. */
    private fun target(v: View, prefs: SharedPreferences): Frame? {
        if (FaceCreateHook.faceOf[v] == null || !isLockClock(v) || !prefs.customClockActive()) return null
        return box(v)?.let { ClockBox.frame(it, ClockBox.read(prefs.all)) }
    }

    /** The box in resting screen coordinates: full width, from the date row's bottom to 35% of the window. */
    private fun box(v: View): Frame? {
        val root = v.rootView
        screenH = root.height
        density = v.resources.displayMetrics.density
        val sliceId = v.resources.getIdentifier("keyguard_slice_view", "id", v.context.packageName)
        val slice = root.findViewById<View>(sliceId)?.takeIf { it.isLaidOut } ?: return null
        val top = resting(slice)[1] + slice.height
        val bottom = ClockBox.bottom(root.height)
        return if (bottom > top) Frame(0f, top.toFloat(), root.width.toFloat(), bottom.toFloat()) else null
    }

    /** After onLayout: moved by layout position, not translation, which Nothing animates (wake, re-lock). */
    private fun place(v: View, prefs: SharedPreferences) {
        val f = target(v, prefs) ?: return
        val parent = v.parent as? View ?: return
        val at = resting(parent)
        v.offsetLeftAndRight(f.l.toInt() - at[0] - v.left)
        v.offsetTopAndBottom(f.t.toInt() - at[1] - v.top)
        // Let the clock draw outside its slot.
        (parent as? ViewGroup)?.clipChildren = false
        (parent.parent as? ViewGroup)?.clipChildren = false
    }

    /** [v]'s top-left on screen without the translations Nothing animates on it and its parents. */
    private fun resting(v: View): IntArray {
        val loc = IntArray(2).also(v::getLocationOnScreen)
        var cur: View? = v
        while (cur != null) {
            loc[0] -= cur.translationX.toInt()
            loc[1] -= cur.translationY.toInt()
            cur = cur.parent as? View
        }
        return loc
    }

    /** Both lock screen slots: with notifications showing, the face sits in lockscreen_clock_view, not _large. */
    private fun isLockClock(v: View) = v.id != View.NO_ID &&
        runCatching { v.resources.getResourceEntryName(v.id) in SLOTS }.getOrDefault(false)

    private val SLOTS = setOf("lockscreen_clock_view_large", "lockscreen_clock_view")
    private const val GAP_DP = 16
}
