package dev.ntweaks.hook.clock

import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.animation.PathInterpolator
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

/**
 * Glides the AOD clock group (clock, date, notification icons) between Nothing's resting spots, centred or up top
 * under a new notification, instead of snapping. SystemUI only.
 */
object AodShift {
    private const val JUMP = 48f // px; burn-in nudges stay instant
    private const val QUIET_MS = 100L // a step this long after the last is a move, not a transition frame
    private const val MS = 450L

    private lateinit var emit: Method
    private var collector: Any? = null
    private var cont: Any? = null
    private var target = 0f
    private var offset = 0f // shown minus target, eased to 0
    private var last = 0L
    private var replaying = false
    private var anim: ValueAnimator? = null

    fun install(m: XposedModule, cl: ClassLoader) {
        // Nothing's one collector for KeyguardRootViewModel.translationY; it sets the burn-in layer and its neighbours.
        emit = cl.loadClass("com.android.systemui.keyguard.ui.binder.KeyguardRootViewBinder\$bind\$2\$1\$4\$1")
            .declaredMethods.first { it.name == "emit" && it.parameterTypes.firstOrNull() == Float::class.javaPrimitiveType }
        m.hook(emit).intercept { chain ->
            if (replaying) return@intercept chain.proceed()
            val to = chain.getArg(0) as Float
            val now = SystemClock.uptimeMillis()
            val quiet = now - last > QUIET_MS
            last = now
            val fresh = collector !== chain.thisObject
            collector = chain.thisObject
            cont = chain.getArg(1)
            val shown = target + offset * k()
            target = to
            when {
                fresh -> { stop(); offset = 0f; chain.proceed() }
                quiet && Math.abs(shown - to) > JUMP -> { offset = shown - to; start(); chain.proceed(arrayOf(shown, cont)) }
                anim != null -> chain.proceed(arrayOf(to + offset * k(), cont))
                else -> chain.proceed()
            }
        }
    }

    private fun k() = anim?.animatedValue as? Float ?: 0f

    // Detached first: a cancelled animator's end would snap to the target.
    private fun stop() { anim.also { anim = null }?.cancel() }

    private fun start() {
        stop()
        anim = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = MS
            interpolator = PathInterpolator(0.4f, 0f, 0f, 1f)
            addUpdateListener { a -> if (anim === a) apply(target + offset * (a.animatedValue as Float)) }
            doOnEnd { if (anim === this) { anim = null; offset = 0f; apply(target); cont = null } }
            start()
        }
    }

    private fun apply(y: Float) {
        val c = collector ?: return
        replaying = true
        runCatching { emit.invoke(c, y, cont) }.onFailure { stop() }
        replaying = false
    }

    private fun ValueAnimator.doOnEnd(f: () -> Unit) = addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(a: android.animation.Animator) = f()
    })
}
