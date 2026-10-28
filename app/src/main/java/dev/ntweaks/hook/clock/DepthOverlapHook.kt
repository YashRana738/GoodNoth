package dev.ntweaks.hook.clock

import android.app.Application
import android.provider.Settings
import io.github.libxposed.api.XposedModule
import org.json.JSONObject

/**
 * The Wallpaper app refuses the depth effect when the subject covers too much of the clock (EXCEEDED) or none of it
 * (NO_OPAQUE: the subject sits too low). The Depth face is meant to sit behind the subject, so while it's the face
 * being edited, EXCEEDED passes. NO_OPAQUE always passes: a subject below the clock only draws over its own spot.
 */
object DepthOverlapHook {
    private const val DEPTH = "NTWEAKS_DEPTH"
    private var pickerFace: String? = null

    fun install(m: XposedModule, cl: ClassLoader, app: () -> Application?) {
        val util = cl.loadClass("com.nothing.wallpaper.common.bitmap.BitmapOpaqueUtil")
        val percentage = util.declaredClasses.first { it.isEnum && it.simpleName == "OpaquePercentage" }
        val values = percentage.enumConstants!!.associateBy { (it as Enum<*>).name }
        val satisfied = values.getValue("SATISFIED")
        // R8 renames the method (e(Bitmap, Rect, float, int) on 1.8.24); its return type stays.
        val check = util.declaredMethods.first { it.returnType == percentage && it.parameterCount == 4 }

        // The face shown in the editor: ClockHostView's (factory, clockId) setter.
        val host = cl.loadClass("com.nothing.wallpaper.picker.lockscreen.ui.view.ClockHostView")
        host.declaredMethods.filter { it.parameterCount == 2 && it.parameterTypes[1] == String::class.java }.forEach {
            m.hook(it).intercept { chain -> pickerFace = chain.getArg(1) as String; chain.proceed() }
        }

        m.hook(check).intercept { chain ->
            // Closing the editor recycles the depth bitmap while this check still runs on a worker: Nothing's race crashed the app.
            val bitmap = chain.getArg(0) as? android.graphics.Bitmap
            val result = try { chain.proceed() } catch (e: IllegalStateException) {
                if (bitmap?.isRecycled == true) return@intercept satisfied else throw e
            }
            val name = (result as Enum<*>).name
            if (name == "SATISFIED") result else values[verdict(name, currentFace(app()))] ?: result
        }
    }

    /** What the overlap check [result] becomes with [face] being edited. */
    fun verdict(result: String, face: String?): String = when {
        result == "NO_OPAQUE" -> "SATISFIED"
        result == "EXCEEDED" && face == DEPTH -> "SATISFIED"
        else -> result
    }

    private fun currentFace(app: Application?): String? = pickerFace ?: runCatching {
        JSONObject(Settings.Secure.getString(app!!.contentResolver, "lock_screen_custom_clock_face")).getString("clockId")
    }.getOrNull()
}
