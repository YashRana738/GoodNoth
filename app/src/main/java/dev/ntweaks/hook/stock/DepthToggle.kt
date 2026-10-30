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
 * Warp is chosen with depth in Nothing's effects button (`E7.e`, a popup of `F7.f` rows): with the custom clock it
 * lists Depth, Warp and No Effect. Turning depth off turns Warp off too, so it can't come back on its own.
 */
object DepthToggle {
    private const val STATE = "com.nothing.wallpaper.picker.lockscreen.depth.DepthEffectState"
    private var vm: WeakReference<Any>? = null
    private lateinit var flow: Field // L: the MutableStateFlow of DepthEffectState
    private lateinit var toggle: Method
    private lateinit var recheck: Method // Y: checkDepthApplicable, from the depth bitmap
    private lateinit var bitmap: Field // O: the depth bitmap
    private const val WARP_TITLE = "Warp"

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
                if (was == "DepthOn" && now == "DepthOff" && warp) setWarp(false)
            }
        }
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { vm = WeakReference(chain.thisObject) } }
        }
        runCatching { effectsMenu(m, cl) }.onFailure { m.log(android.util.Log.WARN, dev.ntweaks.Keys.TAG, "Warp in the effects menu unavailable", it) }
        val opaque = cl.loadClass("com.nothing.wallpaper.common.bitmap.BitmapOpaqueUtil")
        val overlap = opaque.declaredMethods.first { it.name == "e" && it.parameterCount == 4 && it.parameterTypes[0] == android.graphics.Bitmap::class.java }
        m.hook(overlap).intercept { chain ->
            val verdict = chain.proceed() as Enum<*>?
            val warping = EditorBox.face == FaceList.DEPTH && ClockStyle.read(StockEditor.draft.all).warp
            if (warping && verdict?.name == "EXCEEDED") verdict.declaringJavaClass.enumConstants.first { it.name == "SATISFIED" } else verdict
        }
    }

    private fun effectsMenu(m: XposedModule, cl: ClassLoader) {
        val popup = cl.loadClass("E7.e")
        val row = cl.loadClass("F7.f")
        val type = cl.loadClass("E7.f")
        val make = row.getDeclaredConstructor(type, Int::class.java, String::class.java, Boolean::class.java, Boolean::class.java)
        val (rowType, rowIcon, rowTitle, rowSelected, rowEnabled) = listOf("a", "b", "c", "d", "e").map { n -> row.getDeclaredField(n).apply { isAccessible = true } }
        val depthOnF = popup.getDeclaredField("b").apply { isAccessible = true } // Nothing's depth switch
        fun ours() = EditorBox.face == FaceList.DEPTH
        fun copy(r: Any, title: String, selected: Boolean, t: Any = rowType.get(r)) =
            make.newInstance(t, rowIcon.getInt(r), title, selected, rowEnabled.getBoolean(r))

        // The rows: with depth available, Depth (plain) and Warp, then No Effect.
        m.hook(popup.getDeclaredMethod("c")).intercept { chain ->
            val rows = chain.proceed() as List<*>
            val depth = rows.firstOrNull { (rowType.get(it) as Enum<*>).name == "EFFECT_DEPTH_ON" }
            if (!ours() || depth == null) return@intercept rows
            val on = rowSelected.getBoolean(depth)
            val warp = ClockStyle.read(StockEditor.draft.all).warp
            val title = rowTitle.get(depth) as String
            rows.flatMap { if (it === depth) listOf(copy(it, title, on && !warp), copy(it, WARP_TITLE, on && warp)) else listOf(it) }
        }
        // A pick: Warp follows the row, and depth goes on as Nothing would (Warp also past its overlap check).
        val none = type.enumConstants.first { (it as Enum<*>).name == "EFFECT_NONE" }
        m.hook(popup.getDeclaredMethod("e", popup, Boolean::class.java, row)).intercept { chain ->
            val r = chain.getArg(2)
            if (!ours() || (rowType.get(r) as Enum<*>).name != "EFFECT_DEPTH_ON") return@intercept chain.proceed()
            val depthOn = depthOnF.getBoolean(chain.getArg(0))
            if (rowTitle.get(r) == WARP_TITLE) {
                setWarp(true)
                // Picked as if already chosen: Nothing only closes the popup; on() turns depth on, re-checking the overlap.
                chain.proceed(arrayOf(chain.getArg(0), true, copy(r, rowTitle.get(r) as String, true, none))).also { on() }
            } else {
                setWarp(false)
                chain.proceed(arrayOf(chain.getArg(0), depthOn, r))
            }
        }
    }

    private fun setWarp(on: Boolean) = StockEditor.draft.edit().putBoolean(dev.ntweaks.Keys.CLOCK_WARP, on).apply()

    /** Turns depth on when it's off; not applicable or unavailable stays as it is, unless only the overlap stood in the way. */
    fun on() {
        val v = vm?.get() ?: return
        val s = state(v)
        when (s?.javaClass?.simpleName) {
            "DepthOff" -> runCatching { toggle.invoke(v) }
            // Measured while Warp was off: measure again, off the main thread as Nothing does, now that it can't overlap.
            "DepthNotApplicable" -> if (s.toString().contains("OVERLAP_TOO_MUCH")) {
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                Thread {
                    runCatching { bitmap.get(v)?.let { recheck.invoke(v, it) } }
                    main.post { runCatching { if (state(v)?.javaClass?.simpleName == "DepthOff") toggle.invoke(v) } }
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
