package dev.ntweaks.hook.clock

import android.view.View
import dev.ntweaks.clock.FaceList
import io.github.libxposed.api.XposedModule
import java.util.Collections
import java.util.WeakHashMap

/**
 * Nothing's providers build NType 16B for IDs they don't know. While that runs for the custom clock's ID, tag
 * the views it creates so the draw hook renders them ([faceOf]).
 */
object FaceCreateHook {
    val faceOf = WeakHashMap<View, String>()
    val liveViews: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
    private val pending = ThreadLocal<String?>()

    fun install(m: XposedModule, env: ClockEnv) {
        val createClock = env.provider.declaredMethods.first { it.name == "createClock" && it.parameterCount == 1 }
        m.hook(createClock).intercept { chain ->
            val id = stringField(chain.getArg(0)) ?: return@intercept chain.proceed()
            pending.set(id)
            try { chain.proceed() } finally { pending.remove() }
        }

        env.baseView.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain ->
                val result = chain.proceed()
                val view = chain.thisObject as View
                liveViews += view
                if (pending.get() == FaceList.DEPTH) faceOf[view] = FaceList.DEPTH
                result
            }
        }
    }
}
