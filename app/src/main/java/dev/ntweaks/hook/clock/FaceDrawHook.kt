package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.os.SystemClock
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorResolver
import dev.ntweaks.clock.DigitAnim
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.WarpKey
import dev.ntweaks.render.DepthRenderer
import dev.ntweaks.render.DotSecondsRenderer
import dev.ntweaks.render.FaceRenderer
import dev.ntweaks.render.FaceState
import dev.ntweaks.render.GlassFill
import io.github.libxposed.api.XposedModule
import java.util.Calendar
import java.util.WeakHashMap

/** Draws NTweaks' faces (animated, Depth warped and morphing on AOD), recolours Nothing's, sizes NTweaks' faces. */
object FaceDrawHook {
    /** Per clock view: its renderer, the minute animation, Nothing's doze amount and the Depth warp cache. */
    private class ViewState {
        var style: ClockStyle? = null
        var renderer: FaceRenderer? = null
        var shown: String? = null
        var prev: String? = null
        var animStart = 0L
        var doze: Float? = null
        var warpKey: WarpKey? = null
        var pendingKey: WarpKey? = null
        var observer: android.view.ViewTreeObserver? = null // where watchMoves listens
    }

    /** The Nothing face view currently inside onDraw on this thread; its paints get recoloured. */
    private val drawing = ThreadLocal<View?>()
    private val states = WeakHashMap<View, ViewState>()
    private val ndot by lazy { Typeface.createFromFile("/system/fonts/Ndot-57.otf") }
    private var fonts: FontLoader? = null
    private var loggedFailure = false
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        val base = env.baseView
        // The only Boolean (boxed) field is isRegionDark in both apps. isDoze/isScreenOff keep their names in
        // SystemUI; the Wallpaper picker never dozes, so missing fields read as false there.
        val regionDark = base.declaredFields.first { it.type == java.lang.Boolean::class.java }.apply { isAccessible = true }
        val asleep = base.declaredFields.filter { it.name == "isDoze" || it.name == "isScreenOff" }.onEach { it.isAccessible = true }

        fun dark(v: View) = regionDark.get(v) as Boolean? != false // Nothing treats "unknown" as dark
        fun dozing(v: View) = asleep.any { it.getBoolean(v) }

        fun colors() = ColorPrefs.read(prefs.all)

        fun recolor(v: View, original: Int) =
            ColorResolver.recolor(colors(), original, dark(v), dozing(v), monet(v, true), monet(v, false))

        m.hook(base.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            val face = FaceCreateHook.faceOf[v]
            if (face == null) {
                drawing.set(v)
                return@intercept try { chain.proceed() } finally { drawing.remove() }
            }
            val st = states.getOrPut(v) { ViewState() }
            val asleepNow = dozing(v)
            val drawn = runCatching {
                val style = ClockStyle.read(prefs.all, face)
                val r = renderer(m, v, st, face, style)
                val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, prefs.getInt(Keys.PREVIEW_SHIFT, 0).coerceIn(-1, 1)) }
                val is24 = DateFormat.is24HourFormat(v.context)
                val text = r.text(FaceState(cal, is24, asleepNow, dark(v)))
                val now = SystemClock.uptimeMillis()
                if (text != st.shown) { st.prev = st.shown; st.shown = text; st.animStart = now }
                val progress = if (st.prev == null) 1f else DigitAnim.progress(now - st.animStart, asleepNow, style.anim)
                val s = FaceState(cal, is24, asleepNow, dark(v), st.doze ?: if (asleepNow) 1f else 0f, st.prev, progress, style.anim)

                val nothing = if (s.regionDark || s.dozing) -1 else -0x1000000
                val ink = ColorResolver.ink(colors(), nothing, s.regionDark, s.dozing) { monet(v, it) }
                if (r is DepthRenderer) { watchMoves(v, st); warpIfSettled(v, st, r, text, cal, asleepNow, style) }
                r.draw(chain.getArg(0) as Canvas, v.width, v.height, s, ink, glass(m, prefs, v, ink))
                if (progress < 1f) v.postInvalidateOnAnimation()
            }
            drawn.exceptionOrNull()?.let {
                if (!loggedFailure) { loggedFailure = true; m.log(Log.ERROR, Keys.TAG, "renderer $face failed", it) }
                return@intercept chain.proceed()
            }
            if (face == FaceList.DOT && !asleepNow) v.postInvalidateDelayed(1000 - System.currentTimeMillis() % 1000)
            null
        }

        // Nothing calls this every frame of the AOD <-> wake animation; Depth morphs with it.
        runCatching { base.getDeclaredMethod("onDozeAmountChanged", Float::class.java, Float::class.java) }.getOrNull()?.let { doze ->
            m.hook(doze).intercept { chain ->
                val v = chain.thisObject as View
                if (FaceCreateHook.faceOf[v] != null) {
                    states.getOrPut(v) { ViewState() }.doze = chain.getArg(1) as Float
                    v.invalidate()
                }
                chain.proceed()
            }
        }

        // Nothing's faces build a white/black PorterDuffColorFilter inside drawClock; some use Paint.setColor.
        m.hook(PorterDuffColorFilter::class.java.getConstructor(Int::class.java, PorterDuff.Mode::class.java)).intercept { chain ->
            val v = drawing.get() ?: return@intercept chain.proceed()
            chain.proceed(arrayOf(recolor(v, chain.getArg(0) as Int), chain.getArg(1)))
        }
        m.hook(Paint::class.java.getMethod("setColor", Int::class.java)).intercept { chain ->
            val v = drawing.get() ?: return@intercept chain.proceed()
            chain.proceed(arrayOf(recolor(v, chain.getArg(0) as Int)))
        }

        val setMeasured = View::class.java.getDeclaredMethod("setMeasuredDimension", Int::class.java, Int::class.java).apply { isAccessible = true }
        m.hook(base.getDeclaredMethod("onMeasure", Int::class.java, Int::class.java)).intercept { chain ->
            val result = chain.proceed()
            val v = chain.thisObject as View
            // NTweaks' faces resize by measuring (crisp text), taller and narrower apart; Nothing's are scaled as
            // views by ClockLayoutHook.
            FaceCreateHook.faceOf[v]?.let { face ->
                val st = ClockStyle.read(prefs.all, face)
                setMeasured.invoke(v, (v.measuredWidth * st.width).toInt(), (v.measuredHeight * st.scale).toInt())
            }
            result
        }

        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (Keys.isClock(key)) FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.invalidate() } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /**
     * Measures the subject again only when something it depends on changed and has stayed put for a frame
     * (wake and unlock animations move the clock every frame), and never while dozing.
     */
    private fun warpIfSettled(v: View, st: ViewState, r: DepthRenderer, text: String, cal: Calendar, dozing: Boolean, style: ClockStyle) {
        val loc = rest(v)
        val mask = DepthMask.maskKey(v)
        val key = WarpKey(
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE), loc[0], loc[1], v.width, v.height,
            mask?.first ?: 0, mask?.second ?: 0, mask?.third ?: 0, style.hashCode(),
        )
        if (!key.needsRecompute(st.warpKey, dozing, st.doze ?: 0f)) { st.pendingKey = null; return }
        if (key != st.pendingKey) { st.pendingKey = key; v.postInvalidateOnAnimation(); return }
        val t0 = SystemClock.uptimeMillis()
        r.warp(v.width, v.height, text) { x0, x1 -> DepthMask.subjectTop(v, loc[0] + x0, loc[0] + x1, loc[1], loc[1] + v.height)?.minus(loc[1]) }
        Log.d(Keys.TAG, "depth warp at y=${loc[1]} in ${SystemClock.uptimeMillis() - t0} ms")
        st.warpKey = key
        st.pendingKey = null
    }

    /**
     * Unlock and re-lock move the clock's parents, which doesn't redraw it: a warp measured mid-move stuck until
     * the next minute. Check the position on every frame of the window and redraw once it moved.
     */
    private fun watchMoves(v: View, st: ViewState) {
        val vto = v.viewTreeObserver
        if (st.observer === vto) return
        st.observer = vto
        val ref = java.lang.ref.WeakReference(v)
        vto.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val view = ref.get()
                if (view == null || states[view]?.observer !== vto) { if (vto.isAlive) vto.removeOnPreDrawListener(this); return true }
                val key = states[view]?.warpKey ?: return true
                val loc = rest(view)
                if (key.movedTo(loc[0], loc[1])) view.invalidate()
                return true
            }
        })
    }

    /**
     * Where the clock rests, in the coordinates the subject is measured in (screen, or the editor preview): its own
     * translation left out, since Nothing slides it in from below with that when the lock screen comes back.
     */
    private fun rest(v: View): IntArray = DepthMask.locate(v).also {
        it[0] = WarpKey.resting(it[0], v.translationX)
        it[1] = WarpKey.resting(it[1], v.translationY)
    }

    /** The wallpaper behind [v] for glass ink, or null (no glass, or no frame yet: the plain fallback draws). */
    private fun glass(m: XposedModule, prefs: SharedPreferences, v: View, ink: dev.ntweaks.clock.Ink): GlassFill? {
        if (ink !is dev.ntweaks.clock.Ink.Glass) return null
        val small = GlassSource.frame(m, prefs.getLong(Keys.GLASS_VERSION, 0L)) ?: return null
        val at = DepthMask.locate(v)
        return GlassFill(small, v.resources.displayMetrics.widthPixels / small.width.toFloat(), at[0], at[1])
    }

    private fun monet(v: View, dark: Boolean) =
        v.context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)

    private fun renderer(m: XposedModule, v: View, st: ViewState, face: String, style: ClockStyle): FaceRenderer {
        st.renderer?.takeIf { st.style == style }?.let { return it }
        val loader = fonts ?: FontLoader(m, v.context).also { fonts = it }
        val r = if (face == FaceList.DOT) DotSecondsRenderer(ndot)
        else DepthRenderer(loader.typeface(style.font, style.weight), style, v.resources.displayMetrics.density)
        st.renderer = r
        st.style = style
        st.warpKey = null
        return r
    }
}
