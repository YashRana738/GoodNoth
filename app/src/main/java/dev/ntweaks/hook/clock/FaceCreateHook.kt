package dev.ntweaks.hook.clock

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import dev.ntweaks.clock.FaceList
import io.github.libxposed.api.XposedModule
import java.util.Collections
import java.util.WeakHashMap

/**
 * Nothing's providers build NType 16B for IDs they don't know. While that runs for one of our IDs, swap the
 * inflated layout for the unlocked face's, or tag the views as one of NTweaks' faces for the draw hook. Every
 * face's views are tagged with its ID ([idOf]) for its own size and position.
 */
object FaceCreateHook {
    val faceOf = WeakHashMap<View, String>()
    val idOf = WeakHashMap<View, String>()
    val liveViews: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
    private val pending = ThreadLocal<String?>()

    fun install(m: XposedModule, env: ClockEnv) {
        val createClock = env.provider.declaredMethods.first { it.name == "createClock" && it.parameterCount == 1 }
        m.hook(createClock).intercept { chain ->
            val id = stringField(chain.getArg(0)) ?: return@intercept chain.proceed()
            pending.set(id)
            try { chain.proceed() } finally { pending.remove() }
        }

        val inflate = LayoutInflater::class.java.getDeclaredMethod("inflate", Int::class.java, ViewGroup::class.java, Boolean::class.java)
        m.hook(inflate).intercept { chain ->
            val layout = FaceList.LAYOUT_FOR[pending.get()] ?: return@intercept chain.proceed()
            val inflater = chain.thisObject as LayoutInflater
            val res = inflater.context.resources
            val target = res.getIdentifier(layout, "layout", inflater.context.packageName)
            if (target == 0 || res.getResourceEntryName(chain.getArg(0) as Int) != "clock_ntype_16b") return@intercept chain.proceed()
            chain.proceed(arrayOf(target, chain.getArg(1), chain.getArg(2)))
        }

        env.baseView.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain ->
                val result = chain.proceed()
                val view = chain.thisObject as View
                liveViews += view
                pending.get()?.let { id ->
                    idOf[view] = id
                    if (id in FaceList.CUSTOM) faceOf[view] = id
                }
                result
            }
        }
    }
}
