package dev.ntweaks.hook.clock

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap

/** In NTweaks' own process: when the editor loads SystemUI's clock code, install the clock hooks on it. */
object EditorBridge {
    fun install(m: XposedModule, appCl: ClassLoader, onClocks: (ClassLoader, SharedPreferences) -> Unit) {
        val host = appCl.loadClass("dev.ntweaks.editor.ClockHost")
        val seen = Collections.newSetFromMap(WeakHashMap<ClassLoader, Boolean>())
        m.hook(host.getDeclaredMethod("attach", ClassLoader::class.java, SharedPreferences::class.java, View::class.java)).intercept { chain ->
            DepthMask.previewRoot = WeakReference(chain.getArg(2) as View)
            val cl = chain.getArg(0) as ClassLoader
            if (seen.add(cl)) onClocks(cl, chain.getArg(1) as SharedPreferences)
            chain.proceed()
        }
        m.hook(host.getDeclaredMethod("setSubject", Bitmap::class.java, Rect::class.java)).intercept { chain ->
            DepthMask.setPreview(chain.getArg(0) as Bitmap?, chain.getArg(1) as Rect)
            chain.proceed()
        }
        m.hook(host.getDeclaredMethod("setGlassFrame", Bitmap::class.java)).intercept { chain ->
            GlassSource.override = chain.getArg(0) as Bitmap?
            chain.proceed()
        }
    }
}
