package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.Log
import android.view.View
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorResolver
import io.github.libxposed.api.XposedModule
import dev.ntweaks.render.DepthRenderer
import dev.ntweaks.render.DotSecondsRenderer
import dev.ntweaks.render.FaceRenderer
import dev.ntweaks.render.FaceState
import java.util.Calendar

/** Draws NTweaks' faces, recolours Nothing's, and makes the Depth face tall. */
object FaceDrawHook {
    private const val DOT = "NTWEAKS_DOT_SECONDS"
    private const val DEPTH = "NTWEAKS_DEPTH"

    /** The Nothing face view currently inside onDraw on this thread; its paints get recoloured. */
    private val drawing = ThreadLocal<View?>()
    private var dotRenderer: FaceRenderer? = null
    private var depthRenderer: Pair<Int, FaceRenderer>? = null
    private var loggedFailure = false
    private val lastDepthLoc = java.util.WeakHashMap<View, Long>()
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) {
        val base = env.baseView
        // The only Boolean (boxed) field is isRegionDark in both apps. isDoze/isScreenOff keep their names in
        // SystemUI; the Wallpaper picker never dozes, so missing fields read as false there.
        val regionDark = base.declaredFields.first { it.type == java.lang.Boolean::class.java }.apply { isAccessible = true }
        val asleep = base.declaredFields.filter { it.name == "isDoze" || it.name == "isScreenOff" }.onEach { it.isAccessible = true }

        fun dark(v: View) = regionDark.get(v) as Boolean? != false // Nothing treats "unknown" as dark
        fun dozing(v: View) = asleep.any { it.getBoolean(v) }
        fun state(v: View) = FaceState(Calendar.getInstance(), DateFormat.is24HourFormat(v.context), dozing(v), dark(v))

        fun colors() = ColorPrefs(
            prefs.getString(Keys.CLOCK_COLOR_MODE, "default")!!,
            prefs.getInt(Keys.CLOCK_COLOR, -1),
            prefs.getInt(Keys.CLOCK_ALPHA, 100),
            prefs.getString(Keys.CLOCK_COLOR_AOD, "white")!!,
        )

        fun recolor(v: View, original: Int) =
            ColorResolver.recolor(colors(), original, dark(v), dozing(v), monet(v, true), monet(v, false))

        m.hook(base.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            val face = FaceCreateHook.faceOf[v]
            if (face == null) {
                drawing.set(v)
                return@intercept try { chain.proceed() } finally { drawing.remove() }
            }
            val s = state(v)
            val drawn = runCatching {
                val nothing = if (s.regionDark || s.dozing) -1 else -0x1000000
                val color = ColorResolver.resolve(colors(), nothing, s.regionDark, s.dozing, monet(v, true), monet(v, false))
                val r = renderer(face, prefs)
                if (r is DepthRenderer) {
                    val loc = DepthMask.locate(v)
                    r.subjectTop = { x0, x1 -> DepthMask.subjectTop(v, loc[0] + x0, loc[0] + x1, loc[1])?.minus(loc[1]) }
                    // The layout depends on where the clock sits over the subject; while Nothing animates it
                    // (wake, unlock, shade), keep redrawing until it stops moving.
                    val packed = loc[0].toLong() shl 32 or (loc[1].toLong() and 0xFFFFFFFF)
                    if (lastDepthLoc.put(v, packed) != packed) v.postInvalidateDelayed(150)
                }
                r.draw(chain.getArg(0) as Canvas, v.width, v.height, s, color)
            }
            drawn.exceptionOrNull()?.let {
                if (!loggedFailure) { loggedFailure = true; m.log(Log.ERROR, Keys.TAG, "renderer $face failed", it) }
                return@intercept chain.proceed()
            }
            if (face == DOT && !s.dozing) v.postInvalidateDelayed(1000 - System.currentTimeMillis() % 1000)
            null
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
            if (FaceCreateHook.faceOf[v] == DEPTH) setMeasured.invoke(v, v.measuredWidth, (v.measuredHeight * 1.8f).toInt())
            result
        }

        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in Keys.CLOCK_KEYS) FaceCreateHook.liveViews.toList().forEach { v -> v.post { v.invalidate() } }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    private fun monet(v: View, dark: Boolean) =
        v.context.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)

    private fun renderer(face: String, prefs: SharedPreferences): FaceRenderer = when (face) {
        DOT -> dotRenderer ?: DotSecondsRenderer(Typeface.createFromFile("/system/fonts/Ndot-57.otf")).also { dotRenderer = it }
        else -> {
            val weight = ClockStyle.read(prefs.all, face).weight
            depthRenderer?.takeIf { it.first == weight }?.second
                ?: DepthRenderer(weight).also { depthRenderer = weight to it }
        }
    }
}
