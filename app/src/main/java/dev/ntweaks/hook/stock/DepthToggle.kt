package dev.ntweaks.hook.stock

import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method

/**
 * Nothing's depth effect toggle in the editor (EditWallpaperViewModel `j7.j`, its `a1` toggleDepthState). Warp needs
 * the subject Nothing cuts out for depth, which it only does, and saves on Done, with depth on.
 */
object DepthToggle {
    private const val STATE = "com.nothing.wallpaper.picker.lockscreen.depth.DepthEffectState"
    private var vm: WeakReference<Any>? = null
    private lateinit var flow: Field // L: the MutableStateFlow of DepthEffectState
    private lateinit var toggle: Method

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass("j7.j")
        flow = c.getDeclaredField("L").apply { isAccessible = true }
        toggle = c.getDeclaredMethod("a1")
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { vm = WeakReference(chain.thisObject) } }
        }
    }

    /** Turns depth on when it's off; not applicable or unavailable stays as it is. */
    fun on() {
        val v = vm?.get() ?: return
        if (state(v)?.javaClass?.simpleName == "DepthOff") toggle.invoke(v)
    }

    // The flow's obfuscated value holder: whichever of its fields holds a DepthEffectState.
    private fun state(v: Any): Any? {
        val f = flow.get(v) ?: return null
        return generateSequence<Class<*>>(f.javaClass) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .mapNotNull { runCatching { it.isAccessible = true; it.get(f) }.getOrNull() }
            .firstOrNull { s -> generateSequence<Class<*>>(s.javaClass) { it.superclass }.any { it.name == STATE } }
    }
}
