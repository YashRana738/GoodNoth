package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.graphics.Canvas
import android.os.SystemClock
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.Frame
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorResolver
import dev.ntweaks.clock.DigitAnim
import dev.ntweaks.clock.GateState
import dev.ntweaks.clock.GlassParams
import dev.ntweaks.clock.TiltMath
import dev.ntweaks.clock.WarpKey
import dev.ntweaks.render.DepthRenderer
import dev.ntweaks.render.FaceState
import dev.ntweaks.render.GlassInput
import io.github.libxposed.api.XposedModule
import java.util.Calendar
import java.util.WeakHashMap

/** Draws the custom clock: animated, warped around the subject and morphing on AOD. */
object FaceDrawHook {
    /** Per clock view: its renderer, the minute animation, Nothing's doze amount and the Depth warp cache. */
    private class ViewState {
        var style: ClockStyle? = null
        var renderer: DepthRenderer? = null
        var shown: String? = null
        var prev: String? = null
        var animStart = 0L
        var doze: Float? = null
        var reported: Float? = null // Nothing's last doze amount as it gave it; [doze] may be forced by onDozeChanged
        var displayDoze = 0f
        var lastDozeMs = 0L
        var lastAmountMs = 0L // Nothing's last doze report
        var awakeSince = 0L // when the screen was first seen on while the doze still said AOD; 0 otherwise
        val motion = dev.ntweaks.clock.AodMotion() // the clock's own way to and from AOD
        var motionSet = false
        var warpKey: WarpKey? = null
        var pendingKey: WarpKey? = null
        var drawnX = Int.MIN_VALUE
        var drawnY = Int.MIN_VALUE
        var observer: android.view.ViewTreeObserver? = null // where watchMoves listens
        var detachWatched = false
        // reach()'s last few answers: the editor asks for the clock's frame and the box's every frame of a drag.
        val reach = object : LinkedHashMap<List<Any?>, Int>() {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<List<Any?>, Int>) = size > 4
        }
    }

    private val states = WeakHashMap<View, ViewState>()

    /** How tall [v]'s tallest digit would be in frame [f] on screen (its bottom the most room there is); null before it drew. */
    fun reach(v: View, f: Frame): Int? {
        val st = states[v] ?: return null
        val r = st.renderer ?: return null
        val text = st.shown ?: return null
        val l = f.l.toInt(); val t = f.t.toInt(); val h = f.h.toInt()
        val key = listOf(l, t, f.w.toInt(), h, text, r, DepthMask.maskKey(v))
        return st.reach.getOrPut(key) {
            r.heights(f.w.toInt(), h, text) { x0, x1 -> DepthMask.subjectTop(v, l + x0, l + x1, t, t + h)?.minus(t) }.max()
        }
    }
    private var fonts: FontLoader? = null
    private var power: android.os.PowerManager? = null
    private var onCheckTilt: ((View) -> Unit)? = null
    private var loggedFailure = false
    private var loggedGlass = false // why the glass is or isn't drawn, once a process
    private var glassFailed = false // a shader or node failure turns liquid glass off until the next sleep
    private const val STALE_DOZE_MS = 1500L
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    /** Nothing's doze amount for clock [v]: 0 awake, 1 on AOD (or live preview doze in the editor). */
    fun doze(v: View): Float {
        if (v === dev.ntweaks.hook.stock.EditorBox.clock()) return dev.ntweaks.hook.stock.EditorBox.previewDoze
        return states[v]?.displayDoze ?: 0f
    }

    private fun isEditor(v: View) = v === dev.ntweaks.hook.stock.EditorBox.clock()

    /** How far clock [v]'s size is from awake (0) to AOD (1) as [style]'s transition carries it; past either end for a bounce. */
    fun aodSize(v: View, style: ClockStyle): Float {
        if (v === dev.ntweaks.hook.stock.EditorBox.clock()) return dev.ntweaks.hook.stock.EditorBox.motion.size(now(), style)
        return states[v]?.motion?.size(now(), style) ?: 0f
    }

    /** Whether clock [v] is still in its transition to or from AOD (a spring may swing on after Nothing's doze ends). */
    private fun moving(v: View, style: ClockStyle): Boolean {
        if (v === dev.ntweaks.hook.stock.EditorBox.clock()) return dev.ntweaks.hook.stock.EditorBox.motion.moving(now(), style)
        return states[v]?.motion?.moving(now(), style) == true
    }

    /** The frame's time while drawing, so layout and draw agree. */
    private fun now() = android.view.animation.AnimationUtils.currentAnimationTimeMillis()

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        val base = env.baseView
        // The only Boolean (boxed) field is isRegionDark in both apps. isDoze/isScreenOff keep their names in
        // SystemUI; the Wallpaper picker never dozes, so missing fields read as false there.
        val regionDark = base.declaredFields.first { it.type == java.lang.Boolean::class.java }.apply { isAccessible = true }
        val asleep = base.declaredFields.filter { it.name == "isDoze" || it.name == "isScreenOff" }.onEach { it.isAccessible = true }

        fun dark(v: View) = regionDark.get(v) as Boolean? != false // Nothing treats "unknown" as dark
        fun dozing(v: View) = asleep.any { it.getBoolean(v) }

        fun colors() = ColorPrefs.read(prefs.all)
        val tilt = if (env.provider.name.startsWith("com.nothing.systemui")) TiltLight() else null
        fun updateTilt(v: View, st: ViewState, c: ColorPrefs = colors(), asleepNow: Boolean = dozing(v)) {
            val t = tilt ?: return
            val pm = power ?: v.context.getSystemService(android.os.PowerManager::class.java).also { power = it }
            val doze = if (asleepNow) 1f else (st.doze ?: 0f)
            val shown = FaceCreateHook.faceOf[v] != null && v.isAttachedToWindow && v.isShown && v.windowVisibility == View.VISIBLE
            t.update(v, GateState(if (c.tilt) c.liquid else 0, pm?.isInteractive == true, doze, shown, liveWallpaper = false))
        }
        onCheckTilt = { v -> states[v]?.let { updateTilt(v, it) } }

        m.hook(base.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            val face = FaceCreateHook.faceOf[v] ?: return@intercept chain.proceed()
            val st = states.getOrPut(v) { ViewState() }
            val asleepNow = dozing(v)
            val drawn = runCatching {
                val style = ClockStyle.read(prefs.all)
                val r = renderer(m, v, st, style)
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, prefs.getInt(Keys.PREVIEW_SHIFT, 0).coerceIn(-1, 1)) }
                val is24 = DateFormat.is24HourFormat(v.context)
                val now = SystemClock.uptimeMillis()
                // A doze Nothing stopped reporting (a fingerprint unlock straight from AOD skips the wake on the hidden
                // clock) gives way to the view's own state: stuck on 1, the awake clock drew solid AOD ink, no glass.
                // The view's own flags can be as stale as the doze, so the screen being on and awake decides. Counted from
                // the screen coming on: from deep AOD Nothing starts its wake only once the panel is up, a quarter second in.
                // Any doze left over, not only 1: a fingerprint unlock mid-wake stops the reports part way.
                val pm = if ((st.doze ?: 0f) > 0f && !isEditor(v)) power ?: v.context.getSystemService(android.os.PowerManager::class.java).also { power = it } else null
                if (pm?.isInteractive != true) st.awakeSince = 0L
                else if (st.awakeSince == 0L) { st.awakeSince = now; v.postInvalidateDelayed(STALE_DOZE_MS + 50) }
                else if (now - st.awakeSince > STALE_DOZE_MS && now - st.lastAmountMs > STALE_DOZE_MS) st.doze = 0f
                val targetDoze = st.doze ?: if (asleepNow) 1f else 0f
                if (st.lastDozeMs == 0L) {
                    st.displayDoze = targetDoze
                    st.lastDozeMs = now
                } else if (kotlin.math.abs(targetDoze - st.displayDoze) > 0.002f) {
                    val dt = (now - st.lastDozeMs).coerceIn(1L, 64L)
                    val step = dt / 520f
                    st.displayDoze = if (targetDoze > st.displayDoze) minOf(targetDoze, st.displayDoze + step) else maxOf(targetDoze, st.displayDoze - step)
                    st.lastDozeMs = now
                } else {
                    st.displayDoze = targetDoze
                    st.lastDozeMs = now
                }
                val isEditorClock = v === dev.ntweaks.hook.stock.EditorBox.clock()
                val dozeAmount = if (isEditorClock) dev.ntweaks.hook.stock.EditorBox.previewDoze else st.displayDoze
                val onAod = dozeAmount >= 0.99f
                if (!isEditorClock) {
                    // Missed callbacks (a first draw, a restarted SystemUI) still end up where Nothing is.
                    if (!st.motionSet) { st.motionSet = true; st.motion.jump(if (targetDoze >= 0.5f) 1f else 0f) }
                    else if (!st.motion.moving(now(), style) && kotlin.math.abs(targetDoze - st.motion.to) > 0.5f) st.motion.go(if (targetDoze >= 0.5f) 1f else 0f, now(), style)
                }
                val motion = if (isEditorClock) dev.ntweaks.hook.stock.EditorBox.motion else st.motion
                r.currentWeight = style.aodWeightAt(motion.weight(now(), style))
                val text = r.text(FaceState(cal, is24, onAod, dark(v)))
                if (text != st.shown) { st.prev = st.shown; st.shown = text; st.animStart = now }
                val progress = if (st.prev == null) 1f else DigitAnim.progress(now - st.animStart, onAod, style.anim)
                val s = FaceState(cal, is24, onAod, dark(v), dozeAmount, st.prev, progress, style.anim)

                val nothing = if (s.regionDark || s.dozing) -1 else -0x1000000
                val colors = colors()
                val ink = ColorResolver.ink(colors, nothing, s.regionDark, s.dozing || (isEditorClock && dozeAmount > 0.5f)) { monet(v, it) }
                val screen = DepthMask.locate(v)
                st.drawnX = screen[0]
                st.drawnY = screen[1]
                watchMoves(v, st)
                warpIfSettled(v, st, r, text, cal, onAod, style, moving(v, style))
                // Liquid glass shows the wallpaper sharp, or blurred by its frost; with no wallpaper to show it falls back to frosted or plain.
                if (s.dozing && !isEditorClock) { Backdrop.asleep(); glassFailed = false } // a failure gets another go next wake
                updateTilt(v, st, colors, asleepNow)
                val lightDeg = if (colors.tilt) (tilt?.angle ?: TiltMath.EDITOR) else TiltMath.EDITOR
                val glassFade = 1f - ClockStyle.sCurve(dozeAmount)
                r.glass = if (s.dozing || glassFailed) null else GlassParams.of(colors.liquid, v.resources.displayMetrics.density, colors.bend, colors.curve, colors.split)?.let { p ->
                    Backdrop.shader(v, colors.frost)?.let {
                        GlassInput(p, it, lightDeg, glassFade, colors.tint, colors.tintAmount / 100f, colors.white / 100f)
                    }
                }
                val frosted = { if (!s.dozing && android.graphics.Color.alpha(ink.color) < 255) Backdrop.shader(v, colors.blur) else null }
                r.backdrop = if (r.glass == null) frosted() else null
                val canvas = chain.getArg(0) as Canvas
                if (colors.mode == "glass" && !s.dozing && !loggedGlass) {
                    loggedGlass = true
                    Log.i(Keys.TAG, "liquid glass: ${if (r.glass == null) "no wallpaper yet" else "on"}, hardware canvas ${canvas.isHardwareAccelerated}")
                }
                val saved = canvas.saveCount
                try {
                    r.draw(canvas, v.width, v.height, s, ink)
                } catch (e: Throwable) {
                    if (r.glass == null) throw e
                    glassFailed = true
                    m.log(Log.ERROR, Keys.TAG, "liquid glass failed, drawing without it", e)
                    canvas.restoreToCount(saved)
                    r.glass = null
                    r.backdrop = frosted()
                    r.draw(canvas, v.width, v.height, s, ink)
                }
                val dozeAnimating = (!isEditorClock && kotlin.math.abs(targetDoze - st.displayDoze) > 0.002f) || moving(v, style)
                if (progress < 1f || dozeAnimating || r.easing()) {
                    v.postInvalidateOnAnimation()
                    if (dozeAnimating) v.requestLayout()
                }
            }
            drawn.exceptionOrNull()?.let {
                if (!loggedFailure) { loggedFailure = true; m.log(Log.ERROR, Keys.TAG, "renderer $face failed", it) }
                return@intercept chain.proceed()
            }
            null
        }

        // Nothing calls this every frame of the AOD <-> wake animation; Depth morphs with it.
        runCatching { base.getDeclaredMethod("onDozeAmountChanged", Float::class.java, Float::class.java) }.getOrNull()?.let { doze ->
            m.hook(doze).intercept { chain ->
                val v = chain.thisObject as View
                if (FaceCreateHook.faceOf[v] != null) {
                    val st = states.getOrPut(v) { ViewState() }
                    val linear = (chain.getArg(0) as Float).coerceIn(0f, 1f)
                    // Which way Nothing is going starts our own transition there; it runs on whatever Nothing does next.
                    // Against what Nothing last said, not a doze forced to 0 or 1: the next sample read as a reversal.
                    val was = st.reported
                    if (was != null && linear != was) st.motion.go(if (linear > was) 1f else 0f, now(), ClockStyle.read(prefs.all))
                    st.motionSet = true
                    st.reported = linear
                    st.doze = linear
                    st.lastAmountMs = SystemClock.uptimeMillis()
                    // A hidden slot (Nothing keeps two) has nothing to smooth: it must already be on AOD when a
                    // notification on AOD moves the face into it.
                    if (!v.isShown) {
                        st.displayDoze = linear
                        st.lastDozeMs = SystemClock.uptimeMillis()
                        st.motion.jump(if (linear >= 0.5f) 1f else 0f)
                    } else if (kotlin.math.abs(linear - st.displayDoze) <= 0.22f) {
                        st.displayDoze = linear
                        st.lastDozeMs = SystemClock.uptimeMillis()
                    }
                    updateTilt(v, st)
                    v.invalidate()
                    v.requestLayout() // expanded clocks shrink to Nothing's slot on AOD (ClockLayoutHook)
                }
                chain.proceed()
            }
        }
        runCatching { base.getDeclaredMethod("onDozeChanged", Boolean::class.java) }.getOrNull()?.let { dozeChanged ->
            m.hook(dozeChanged).intercept { chain ->
                val v = chain.thisObject as View
                if (FaceCreateHook.faceOf[v] != null) {
                    val st = states.getOrPut(v) { ViewState() }
                    val d = chain.getArg(0) as Boolean
                    st.motion.go(if (d) 1f else 0f, now(), ClockStyle.read(prefs.all))
                    st.motionSet = true
                    st.lastAmountMs = SystemClock.uptimeMillis()
                    // Our own steps start now: from an old timestamp the first one jumped ahead of Nothing's doze.
                    st.lastDozeMs = SystemClock.uptimeMillis()
                    if (d && (st.doze ?: 0f) < 0.5f) st.doze = 1f
                    else if (!d && (st.doze ?: 1f) > 0.5f) st.doze = 0f
                    v.invalidate()
                    v.requestLayout()
                }
                chain.proceed()
            }
        }



        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key)) FaceCreateHook.liveViews.toList().forEach { v -> v.post { onCheckTilt?.invoke(v); v.invalidate() } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /**
     * Measures the subject again when something it depends on changed, never while dozing. A moved clock waits until
     * it has stayed put for a frame (wake and unlock animations move it every frame); a resized one (the editor's
     * Expand animation, Dynamic giving way to notifications) warps every frame, about a millisecond each.
     *
     * The lock screen clock measures its awake frame, not its view, so it can measure as a wake starts: the digits
     * morph to the right heights on the way, rather than snapping once the transition ends.
     */
    private fun warpIfSettled(v: View, st: ViewState, r: DepthRenderer, text: String, cal: Calendar, dozing: Boolean, style: ClockStyle, moving: Boolean) {
        val room = ClockLayoutHook.awakeRoom(v)
        val loc = origin(v)
        val w = room?.w?.toInt() ?: v.width
        // Against the clock's whole frame, not its view: the view may hug the last warp's tallest digit.
        val h = room?.h?.toInt() ?: ClockLayoutHook.fullHeight(v) ?: v.height
        val mask = DepthMask.maskKey(v)
        val key = WarpKey(
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE), loc[0], loc[1], w, h,
            mask?.first ?: 0, mask?.second ?: 0, mask?.third ?: 0, style.hashCode(),
        )
        // Elsewhere the shown doze and the clock's own transition count too: Nothing reports awake as a wake starts, and
        // a spring swings on after; a warp mid-transition measured a squeezed or bouncing clock.
        val doze = if (room != null) 0f else if (moving) 1f else maxOf(st.doze ?: 0f, doze(v))
        if (!key.needsRecompute(st.warpKey, dozing, doze)) { st.pendingKey = null; return }
        val ease = st.warpKey?.minute == key.minute // a minute change animates its own digits
        // Both lock screen slots measure the same frame: the one the face moves into takes the other's heights.
        shared?.takeIf { it.first == key }?.let { (_, heights) ->
            r.adopt(heights, ease)
            r.tallest()?.let { ClockLayoutHook.content(v, it) }
            st.warpKey = key
            st.pendingKey = null
            return
        }
        if (key != st.pendingKey && st.warpKey?.movedTo(loc[0], loc[1]) != false) { st.pendingKey = key; v.postInvalidateOnAnimation(); return }
        val t0 = SystemClock.uptimeMillis()
        r.warp(w, h, text, ease) { x0, x1 -> DepthMask.subjectTop(v, loc[0] + x0, loc[0] + x1, loc[1], loc[1] + h)?.minus(loc[1]) }
        r.tallest()?.let { ClockLayoutHook.content(v, it) }
        if (room != null) r.measured()?.let { shared = key to it }
        Log.d(Keys.TAG, "depth warp at y=${loc[1]} h=$h tallest=${r.tallest()} in ${SystemClock.uptimeMillis() - t0} ms")
        st.warpKey = key
        st.pendingKey = null
    }

    private var shared: Pair<WarpKey, IntArray>? = null // the lock screen clock's last measure, for whichever slot shows it

    /** Where Warp measures clock [v] from: its awake frame on the lock screen, else where it rests. */
    private fun origin(v: View): IntArray =
        ClockLayoutHook.awakeRoom(v)?.let { intArrayOf(Math.round(it.l), Math.round(it.t)) } ?: rest(v)

    /**
     * Unlock and re-lock move the clock's parents, which doesn't redraw it: a warp measured mid-move stuck until
     * the next minute. Check the position on every frame of the window and redraw once it moved.
     */
    private fun watchMoves(v: View, st: ViewState) {
        if (!st.detachWatched) {
            st.detachWatched = true
            v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(view: View) { check(view) }
                override fun onViewDetachedFromWindow(view: View) { check(view) }
            })
        }
        val vto = v.viewTreeObserver
        if (st.observer === vto) return
        st.observer = vto
        val ref = java.lang.ref.WeakReference(v)
        vto.addOnWindowFocusChangeListener { ref.get()?.let(::check) }
        vto.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val view = ref.get()
                val state = view?.let { states[it] }
                if (view == null || state?.observer !== vto) { if (vto.isAlive) vto.removeOnPreDrawListener(this); return true }
                check(view)
                if (!view.isShown) return true // the hidden slot: nothing to redraw, and the mask lookups cost every frame
                runCatching { moved(view, state) }
                return true
            }
        })
    }

    /** Listeners run outside any hook: a throw there would take SystemUI down. */
    private fun check(v: View) { runCatching { onCheckTilt?.invoke(v) } }

    private fun moved(view: View, state: ViewState) {
        val screen = DepthMask.locate(view)
        val movedOnScreen = screen[0] != state.drawnX || screen[1] != state.drawnY
        val key = state.warpKey
        val loc = origin(view)
        val mask = DepthMask.maskKey(view) ?: Triple(0, 0, 0) // the editor pans the subject under a still clock
        if (movedOnScreen || (key != null && (key.movedTo(loc[0], loc[1]) || mask != Triple(key.maskId, key.maskX, key.maskY)))) {
            view.invalidate()
        }
    }

    /**
     * Where the clock rests, in the coordinates the subject is measured in (screen, or the editor preview): its own
     * translation left out, since Nothing slides it in from below with that when the lock screen comes back.
     */
    private fun rest(v: View): IntArray = DepthMask.locate(v).also {
        it[0] = WarpKey.resting(it[0], v.translationX)
        it[1] = WarpKey.resting(it[1], v.translationY)
    }

    private fun monet(v: View, dark: Boolean) =
        v.context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)

    private fun renderer(m: XposedModule, v: View, st: ViewState, style: ClockStyle): DepthRenderer {
        st.renderer?.takeIf { st.style == style }?.let { return it }
        val loader = fonts ?: FontLoader(m, v.context).also { fonts = it }
        val r = DepthRenderer(loader.typeface(style.font, style.weight), style, v.resources.displayMetrics.density)
        st.renderer = r
        st.style = style
        st.warpKey = null
        return r
    }
}
