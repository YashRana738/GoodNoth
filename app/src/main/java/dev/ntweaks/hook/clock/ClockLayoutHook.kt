package dev.ntweaks.hook.clock

import android.animation.ValueAnimator
import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockBox
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.ClockSettings.Mode
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.Frame
import dev.ntweaks.hook.clockMode
import dev.ntweaks.hook.stock.EditorBox
import io.github.libxposed.api.XposedModule

/**
 * While the custom clock is the face, it sits in its mode's box on the lock screen (from under the date row; see
 * [ClockBox.bottom]) at that mode's saved size and position. Expanded, the notifications start just below the clock;
 * small, the widgets keep their stock place. On AOD an expanded clock shrinks to Nothing's own clock slot (the Small
 * size and position) with Nothing's doze animation, rather than growing to fill its box. Nothing's own faces are
 * left alone.
 */
object ClockLayoutHook {
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly
    private var clockBottom = 0f // the custom clock's awake bottom on screen, from the last time it was placed
    private var awakeBottom = 0f
    private var stackBottom = 0f // where the notifications go under the clock: its awake bottom eased to its AOD one
    private var widgetTop = 0f // small: where Nothing's widgets go, under the clock
    private var shownBottom = 0f // the showing clock's bottom on screen as last placed, AOD size and bounce included
    private var aodEase = 0f // how far the shown clock is eased toward AOD, without its bounce
    private var limit = 0f // dynamic: the lowest the notifications may reach, from SystemUI's last stack fit
    private var want = 0f // dynamic: the height the notifications want there, with nothing held back (animated)
    private var wantTarget = 0f
    private var wantAnim: ValueAnimator? = null
    private var measuring = false
    private var smallShift = 0f // small: how far below the clock's bottom Nothing's widgets (and what follows them) belong
    private var density = 1f
    private var lastMode: Mode? = null // the lock screen clock's mode, its frame now, and the move between modes
    private var shown: Frame? = null
    private var modeFrom = Frame(0f, 0f, 0f, 0f)
    private var modeAnim: ValueAnimator? = null
    private var lastPlaced: String? = null // the last placement logged
    private val full = java.util.WeakHashMap<View, Int>() // lock screen clock: its frame's height before hugging its digits
    private val tallest = java.util.WeakHashMap<View, Int>() // its tallest digit, from the last warp
    private val rooms = java.util.WeakHashMap<View, Frame>() // lock screen clock: its awake frame before hugging, on screen

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        val setMeasured = View::class.java.getDeclaredMethod("setMeasuredDimension", Int::class.java, Int::class.java).apply { isAccessible = true }
        m.hook(env.baseView.getDeclaredMethod("onMeasure", Int::class.java, Int::class.java)).intercept { chain ->
            val result = chain.proceed()
            val v = chain.thisObject as View
            target(v, prefs)?.let { (_, f) -> setMeasured.invoke(v, f.w.toInt(), f.h.toInt()) } // measured, not scaled: crisp text
            result
        }
        m.hook(env.baseView.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { place(chain.thisObject as View, prefs) } }
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key) || key == ClockSettings.EXPAND || key == ClockSettings.FACE) relayout()
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /**
     * SystemUI: the notification stack's top on the keyguard is fed from a placeholder view's bounds; expanded, it follows
     * the clock. Small, Nothing pins the widgets to the clock's bottom, so they and the notifications go back down by
     * the room the clock left in its box.
     */
    fun installSystemUi(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val vm = cl.loadClass("com.android.systemui.keyguard.ui.viewmodel.KeyguardRootViewModel")
        val bounds = vm.getDeclaredMethod("onNotificationContainerBoundsChanged", Float::class.java, Float::class.java, Boolean::class.java)
        m.hook(bounds).intercept { chain ->
            val mode = prefs.clockMode()
            if (clockBottom == 0f || mode == null) return@intercept chain.proceed()
            val top = if (mode.expanded) (if (stackBottom > 0f) stackBottom else clockBottom) + GAP_DP * density else chain.getArg(0) as Float + smallShift
            chain.proceed(arrayOf(top, chain.getArg(1), chain.getArg(2)))
        }
        // Dynamic: SystemUI fits the stack into the space under the clock; the clock gives up only what it lacks.
        val calc = cl.loadClass("com.android.systemui.statusbar.notification.stack.NotificationStackSizeCalculator")
        val stack = cl.loadClass("com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout")
        val fit = calc.getDeclaredMethod("computeMaxKeyguardNotifications", stack, Float::class.java, Float::class.java, Float::class.java)
        val height = calc.getDeclaredMethod("computeHeight", stack, Int::class.java, Float::class.java)
        m.hook(fit).intercept { chain ->
            if (measuring || clockBottom == 0f || prefs.clockMode() != Mode.DYNAMIC) return@intercept chain.proceed()
            val shelf = chain.getArg(3) as Float
            // With room for everything: how many the policy shows and their height (fit sets the stack's save-space flag).
            val all = try { measuring = true; fit.invoke(chain.thisObject, chain.getArg(0), 1e6f, shelf, shelf) as Int } finally { measuring = false }
            val wanted = height.invoke(chain.thisObject, chain.getArg(0), all, shelf) as Float
            val result = chain.proceed()
            val lowest = clockBottom + GAP_DP * density + chain.getArg(1) as Float
            if (Math.abs(lowest - limit) > 1) { limit = lowest; relayout() }
            if (Math.abs(wanted - wantTarget) > 1) animateWant(wanted)
            result
        }
        // Nothing lays a 10% black scrim over the whole lock screen (ScrimState.KEYGUARD), dimming the wallpaper.
        val scrim = cl.loadClass("com.android.systemui.statusbar.phone.ScrimState")
        m.hook(scrim.getDeclaredMethod("setScrimBehindAlphaKeyguard", Float::class.java)).intercept { chain -> chain.proceed(arrayOf(0f)) }
        val root = cl.loadClass("com.android.systemui.keyguard.ui.view.KeyguardRootView")
        val constraint = cl.loadClass("androidx.constraintlayout.widget.ConstraintLayout")
        m.hook(constraint.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java))
            .intercept { chain ->
                chain.proceed().also {
                    if (!root.isInstance(chain.thisObject)) return@also
                    val mode = prefs.clockMode() ?: return@also
                    if (mode == Mode.SMALL) pinWidgets(chain.thisObject as View)
                    iconsUnder(chain.thisObject as View)
                }
            }
    }

    /** The clock follows the stack as notifications come and go, with the stack's own motion. */
    private fun animateWant(to: Float) {
        wantTarget = to
        wantAnim?.cancel()
        wantAnim = ValueAnimator.ofFloat(want, to).apply {
            duration = 360
            interpolator = PathInterpolator(0.4f, 0f, 0f, 1f)
            addUpdateListener { want = it.animatedValue as Float; relayout() }
            start()
        }
    }

    fun relayout() = FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.requestLayout() } }

    /** The lock screen clock [v]'s frame height (with room made for notifications), which Warp measures against; null elsewhere. */
    fun fullHeight(v: View): Int? = full[v]

    /** The lock screen clock [v]'s awake frame on screen before it hugs its digits, wherever the view is now; null elsewhere. */
    fun awakeRoom(v: View): Frame? = rooms[v]

    /** Warp found [v]'s tallest digit [h] tall: the clock (and so the notifications under it) hugs it. */
    fun content(v: View, h: Int) {
        if (full[v] == null || tallest[v] == h) return
        tallest[v] = h
        v.requestLayout() // asked from onDraw: posted, the new heights drew squashed into the old frame for a frame
    }

    private fun pinWidgets(root: View) {
        if (widgetTop == 0f) return
        val w = root.findViewById<View>(sysId(root, "nt_widget_host_view_container")) ?: return
        w.offsetTopAndBottom(widgetTop.toInt() - resting(w)[1])
    }

    /**
     * The AOD notification icons under the clock and widgets where we put them, with Nothing's margin: it lays them
     * under where the two were laid out, before we moved them.
     */
    private fun iconsUnder(root: View) {
        if (shownBottom == 0f) return
        val icons = root.findViewById<View>(sysId(root, "aod_notification_icon_container")) ?: return
        val w = root.findViewById<View>(sysId(root, "nt_widget_host_view_container"))?.takeIf { it.visibility == View.VISIBLE && it.height > 0 }
        val above = maxOf(shownBottom, w?.let { (resting(it)[1] + it.height).toFloat() } ?: 0f)
        val margin = root.resources.getDimensionPixelSize(root.resources.getIdentifier("keyguard_status_view_bottom_margin", "dimen", root.context.packageName))
        icons.offsetTopAndBottom(above.toInt() + margin - resting(icons)[1])
    }

    private fun sysId(v: View, name: String) = v.resources.getIdentifier(name, "id", v.context.packageName)

    /** The mode and where the custom clock goes on screen, or null when it isn't the face or [v] isn't the lock screen clock. */
    private fun target(v: View, prefs: SharedPreferences): Pair<Mode, Frame>? {
        if (FaceCreateHook.faceOf[v] == null) return null
        EditorBox.editorTarget(v, prefs.all)?.let { return it }
        if (!isLockClock(v)) return null
        val mode = prefs.clockMode() ?: return null
        val offset = ClockBox.offset(prefs.all)
        val whole = box(v, mode)?.let { ClockBox.read(prefs.all, mode).let { l -> ClockBox.frame(moved(it, offset, l), l) } } ?: return null
        val room = if (mode != Mode.DYNAMIC || limit == 0f) whole
            else ClockBox.collapse(whole, limit, want, GAP_DP * density, ClockBox.SLOT_DP * density)
        full[v] = room.h.toInt()
        rooms[v] = room
        val awake = follow(mode, tallest[v]?.takeIf { it < room.h }?.let { room.copy(b = room.t + it) } ?: room)
        // Only the slot that shows feeds the notifications: Nothing keeps both clock slots laid out.
        val feeds = feeds(v)
        if (feeds) { awakeBottom = awake.b; stackBottom = awake.b; aodEase = 0f }
        val style = ClockStyle.read(prefs.all)
        val doze = FaceDrawHook.doze(v)
        val q = FaceDrawHook.aodSize(v, style) // the clock's own transition, which may swing on after Nothing's doze
        if (doze <= 0f && q == 0f) return mode to awake
        val aodBox = box(v, Mode.AOD)?.let { moved(it, offset, ClockBox.read(prefs.all, Mode.AOD)) } ?: return mode to awake
        val aodTarget = ClockBox.clampedFrame(aodBox, ClockBox.read(prefs.all, Mode.AOD))
        // On AOD the notifications sit under the AOD clock, following it in without its bounce.
        if (feeds) ClockStyle.sCurve(doze).let { e -> stackBottom = awake.b + (aodTarget.b - awake.b) * e; aodEase = e }
        return mode to style.aodFrame(awake, aodTarget, q, aodBox)
    }

    private fun moved(box: Frame, offset: ClockBox.Offset, l: ClockBox.Layout) = ClockBox.moved(box, offset, density, l)

    /** [mode]'s box in resting screen coordinates: full width, from the date row's bottom. Nothing lays the widgets from it unmoved. */
    private fun box(v: View, mode: Mode): Frame? {
        val root = v.rootView
        density = v.resources.displayMetrics.density
        val sliceId = sliceIds.getOrPut(v.context.packageName) { v.resources.getIdentifier("keyguard_slice_view", "id", v.context.packageName) }
        val slice = root.findViewById<View>(sliceId)?.takeIf { it.isLaidOut } ?: run {
            // Nothing lays the clock out again only on its own events: until the date row is laid out, ask again.
            if (v.isShown && !retrying) { retrying = true; v.postDelayed({ retrying = false; v.requestLayout() }, 200) }
            return null
        }
        val top = (resting(slice)[1] + slice.height).toFloat()
        return Frame(0f, top, root.width.toFloat(), ClockBox.bottom(mode, top, density, root.height, fodTop()))
    }

    /** The fingerprint icon's top on screen (`config_udfps_sensor_props` is x, y, radius), or null without one. */
    // ponytail: in the panel's native pixels; scale by the display mode if a lower resolution is ever used
    fun fodTop(): Float? = fod

    private val fod by lazy {
        runCatching {
            val res = android.content.res.Resources.getSystem()
            res.getIntArray(res.getIdentifier("config_udfps_sensor_props", "array", "android")).takeIf { it.size >= 3 }?.let { (it[1] - it[2]).toFloat() }
        }.getOrNull()
    }

    /** The lock screen clock eases to a new mode's frame (Done in the editor) instead of jumping. */
    private fun follow(mode: Mode, f: Frame): Frame {
        val from = shown
        if (lastMode != null && mode != lastMode && from != null) {
            modeAnim?.cancel()
            modeFrom = from
            modeAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 360
                interpolator = PathInterpolator(0.4f, 0f, 0f, 1f)
                addUpdateListener { relayout() }
                start()
            }
        }
        lastMode = mode
        val t = modeAnim?.takeIf { it.isRunning }?.animatedValue as Float?
        return (if (t == null) f else ClockBox.lerp(modeFrom, f, t)).also { shown = it }
    }

    /** After onLayout: moved by layout position, not translation, which Nothing animates (wake, re-lock). */
    private fun place(v: View, prefs: SharedPreferences) {
        val (mode, f) = target(v, prefs) ?: return
        val parent = v.parent as? View ?: return
        val at = resting(parent)
        v.offsetLeftAndRight(f.l.toInt() - at[0] - v.left)
        v.offsetTopAndBottom(f.t.toInt() - at[1] - v.top)
        val line = "place ${if (isLockClock(v)) "lock" else "editor"} $mode frame=$f parentAt=${at.toList()} size=${v.width}x${v.height} root=${v.rootView.width}"
        if (line != lastPlaced) { lastPlaced = line; android.util.Log.d(Keys.TAG, line) }
        // Let the clock draw outside its slot.
        generateSequence(parent as? ViewGroup) { it.parent as? ViewGroup }.take(4).forEach { it.clipChildren = false; it.clipToPadding = false }
        // Nothing Wallpaper's previews share the lock screen's ids but have no date row: box() would keep asking for a layout.
        if (v.context.packageName != SYSTEMUI) { EditorBox.widgetsUnder(v, mode, f, ClockBox.widgetGap(prefs.all)); return }
        if (!feeds(v)) return // the hidden slot mustn't move the notifications
        clockBottom = if (awakeBottom > 0f) awakeBottom else f.b
        shownBottom = f.b
        val box = box(v, mode) ?: return
        // Small: the widgets ride the clock's bottom, bounce and all, never below where the biggest clock ends; on AOD
        // they clear an AOD clock taller than that.
        val under = f.b + ClockBox.widgetGap(prefs.all) * density
        widgetTop = minOf(under, maxOf(box.b + ClockBox.offset(prefs.all).y * density, f.b + (under - f.b) * aodEase))
        smallShift = widgetTop - box.t - f.h // Nothing lays the widgets out under the clock's measured height, at the box's top
    }

    /** [v]'s top-left in its root view, without the translations Nothing animates on it and its parents. */
    fun resting(v: View): IntArray {
        var x = 0
        var y = 0
        var cur: View? = v
        while (cur != null && cur !== v.rootView) {
            x += cur.left
            y += cur.top
            val p = cur.parent as? View
            if (p != null) {
                x -= p.scrollX
                y -= p.scrollY
            }
            cur = p
        }
        return intArrayOf(x, y)
    }

    /**
     * Whether lock screen clock [v] places the notifications and widgets. While Nothing crossfades its two slots both
     * show; only the more visible one does, or they flickered between the two slots' bottoms.
     */
    private fun feeds(v: View): Boolean {
        if (!v.isShown) return false
        val mine = alpha(v)
        return FaceCreateHook.liveViews.none { o -> o !== v && o.isShown && isLockClock(o) && alpha(o) > mine }
    }

    private fun alpha(v: View): Float = generateSequence(v) { it.parent as? View }.fold(1f) { a, p -> a * p.alpha }

    /** Both lock screen slots: with notifications showing, the face sits in lockscreen_clock_view, not _large. */
    private fun isLockClock(v: View) = v.id != View.NO_ID &&
        lockIds.getOrPut(v.id) { runCatching { v.resources.getResourceEntryName(v.id) in SLOTS }.getOrDefault(false) }

    // Both asked on every measure and layout of both clock slots; the lookups by name are slow.
    private val lockIds = HashMap<Int, Boolean>()
    private val sliceIds = HashMap<String, Int>()
    private var retrying = false

    private val SLOTS = setOf("lockscreen_clock_view_large", "lockscreen_clock_view")
    private const val GAP_DP = 12
    private const val SYSTEMUI = "com.android.systemui"
}
