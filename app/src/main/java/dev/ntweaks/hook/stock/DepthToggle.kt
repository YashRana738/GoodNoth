package dev.ntweaks.hook.stock

import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.FaceList
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Nothing's depth effect toggle in the editor (EditWallpaperViewModel `j7.j`, its `a1` toggleDepthState). Warp needs
 * the subject Nothing cuts out for depth, which it only does, and saves on Done, with depth on.
 *
 * Nothing also refuses depth when the subject covers too much of the clock (`BitmapOpaqueUtil.e`, measured from the
 * clock's drawn pixels once per editing session). Warp is what keeps the digits off the subject, so with it on our
 * face never overlaps too much; measured before the first warp, a tall clock did, and depth (and so Warp) was off.
 *
 * The two stay matched: turning depth off in Nothing's effects turns Warp off (it has nothing to bend around), and
 * turning depth back on brings it back.
 */
object DepthToggle {
    private const val STATE = "com.nothing.wallpaper.picker.lockscreen.depth.DepthEffectState"
    private var vm: WeakReference<Any>? = null
    private lateinit var flow: Field // L: the MutableStateFlow of DepthEffectState
    private lateinit var toggle: Method
    private lateinit var recheck: Method // Y: checkDepthApplicable, from the depth bitmap
    private lateinit var bitmap: Field // O: the depth bitmap
    private var warpOffByDepth = false

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass("j7.j")
        flow = c.getDeclaredField("L").apply { isAccessible = true }
        toggle = c.getDeclaredMethod("a1")
        recheck = c.getDeclaredMethod("Y", android.graphics.Bitmap::class.java).apply { isAccessible = true }
        bitmap = c.getDeclaredField("O").apply { isAccessible = true }
        m.hook(toggle).intercept { chain ->
            val was = state(chain.thisObject)?.javaClass?.simpleName
            chain.proceed().also {
                val now = state(chain.thisObject)?.javaClass?.simpleName
                val warp = ClockStyle.read(StockEditor.draft.all).warp
                if (was == "DepthOn" && now == "DepthOff" && warp) { warpOffByDepth = true; setWarp(false) }
                else if (now == "DepthOn" && warpOffByDepth) { warpOffByDepth = false; if (!warp) setWarp(true) }
            }
        }
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { vm = WeakReference(chain.thisObject) } }
        }
        val opaque = cl.loadClass("com.nothing.wallpaper.common.bitmap.BitmapOpaqueUtil")
        val overlap = opaque.declaredMethods.first { it.name == "e" && it.parameterCount == 4 && it.parameterTypes[0] == android.graphics.Bitmap::class.java }
        m.hook(overlap).intercept { chain ->
            val verdict = chain.proceed() as Enum<*>?
            val warping = EditorBox.face == FaceList.DEPTH && ClockStyle.read(StockEditor.draft.all).warp
            if (warping && verdict?.name == "EXCEEDED") verdict.declaringJavaClass.enumConstants.first { it.name == "SATISFIED" } else verdict
        }
    }

    private fun setWarp(on: Boolean) = StockEditor.draft.edit().putBoolean(dev.ntweaks.Keys.CLOCK_WARP, on).apply()

    /** Turns depth on when it's off; not applicable or unavailable stays as it is, unless only the overlap stood in the way. */
    fun on() {
        val v = vm?.get() ?: return
        warpOffByDepth = false
        val s = state(v)
        when (s?.javaClass?.simpleName) {
            "DepthOff" -> toggle.invoke(v)
            // Measured while Warp was off: measure again, off the main thread as Nothing does, now that it can't overlap.
            "DepthNotApplicable" -> if (s.toString().contains("OVERLAP_TOO_MUCH")) {
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                Thread {
                    runCatching { bitmap.get(v)?.let { recheck.invoke(v, it) } }
                    main.post { if (state(v)?.javaClass?.simpleName == "DepthOff") toggle.invoke(v) }
                }.start()
            }
        }
    }

    // The flow's obfuscated value holder: whichever of its fields holds a DepthEffectState.
    private fun state(v: Any): Any? {
        val f = flow.get(v) ?: return null
        return generateSequence<Class<*>>(f.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .mapNotNull { runCatching { it.isAccessible = true; it.get(f) }.getOrNull() }
            .firstOrNull { s -> generateSequence<Class<*>>(s.javaClass) { it.superclass }.any { it.name == STATE } }
    }
}
