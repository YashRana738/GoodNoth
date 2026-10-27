package dev.ntweaks.editor

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Vibrator
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import dev.ntweaks.Keys
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Constructor

/**
 * Nothing's clock code, loaded from SystemUI into NTweaks, so the editor shows the real faces.
 * The module hooks [attach] and [setSubject] in this process and installs its clock hooks on the loaded code;
 * only framework types cross that boundary, because the module's classes live in another class loader.
 */
object ClockHost {
    private var provider: Any? = null
    private lateinit var createClock: java.lang.reflect.Method
    private lateinit var settings: Constructor<*>
    private lateinit var axes: Any

    /** Hooked by the module: clock hooks for [cl], reading [prefs]; Depth in views under [root] uses the preview subject. */
    @JvmStatic
    fun attach(cl: ClassLoader, prefs: SharedPreferences, root: View) {
        Log.v(Keys.TAG, "editor attach $cl") // a body, so ART can't inline the call away from the hook
    }

    /** Hooked by the module: Nothing's subject cut-out, placed at [at] in display coordinates; null clears it. */
    @JvmStatic
    fun setSubject(cutout: Bitmap?, at: Rect) {
        Log.v(Keys.TAG, "editor subject ${cutout?.width}x${cutout?.height} at $at")
    }

    /** Hooked by the module: the frame Glass digits show in the preview (the wallpaper at display size). */
    @JvmStatic
    fun setGlassFrame(frame: Bitmap?) {
        Log.v(Keys.TAG, "editor glass ${frame?.width}x${frame?.height}")
    }

    fun load(context: Context, prefs: SharedPreferences, root: View): Boolean = runCatching {
        // SystemUI's clocks call hidden framework methods (e.g. Nothing's Utils.isSupportNdot) that an app may not.
        HiddenApiBypass.addHiddenApiExemptions("L")
        val ctx = context.createPackageContext("com.android.systemui", Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY)
        val cl = ctx.classLoader
        attach(cl, prefs, root)
        provider = cl.loadClass("com.nothing.systemui.shared.clocks.NTClockProvider")
            .getConstructor(Context::class.java, LayoutInflater::class.java, Resources::class.java, Boolean::class.java, Vibrator::class.java)
            .newInstance(ctx, LayoutInflater.from(ctx), ctx.resources, false, context.getSystemService(Vibrator::class.java))
        val axisStyle = cl.loadClass("com.android.systemui.plugins.clocks.ClockAxisStyle")
        settings = cl.loadClass("com.android.systemui.plugins.clocks.ClockSettings")
            .getConstructor(String::class.java, java.lang.Integer::class.java, axisStyle)
        axes = axisStyle.getConstructor(Map::class.java).newInstance(emptyMap<String, Float>())
        // Through the interface, as SystemUI calls it: the hooks sit on that (bridge) method.
        createClock = cl.loadClass("com.android.systemui.plugins.clocks.ClockProvider").getMethod("createClock", settings.declaringClass)
        true
    }.getOrElse { Log.e(Keys.TAG, "editor: can't load SystemUI clocks", it); false }

    /** The large clock view for face [id], or null if it can't be built. */
    fun create(id: String): View? = runCatching {
        val p = provider ?: return null
        val controller = createClock.invoke(p, settings.newInstance(id, null, axes))!!
        val face = controller.javaClass.getMethod("getLargeClock").invoke(controller)!!
        (face.javaClass.getMethod("getView").invoke(face) as View).also(::tick)
    }.getOrElse { Log.e(Keys.TAG, "editor: can't create $id", it); null }

    /** Nothing's faces pick white or black digits from isRegionDark, which SystemUI sets; the only boxed Boolean field. */
    fun setDark(view: View, dark: Boolean) {
        runCatching {
            generateSequence<Class<*>>(view.javaClass) { it.superclass }
                .flatMap { it.declaredFields.asSequence() }
                .first { it.type == java.lang.Boolean::class.java }
                .apply { isAccessible = true }
                .set(view, dark)
        }.onFailure { Log.w(Keys.TAG, "editor: can't set region darkness", it) }
        view.invalidate()
    }

    /** Moves a clock from [create] to the current time. */
    fun tick(view: View) {
        runCatching {
            // refreshTime does nothing until SystemUI has given the view a format.
            view.javaClass.getMethod("refreshFormat", Boolean::class.java, java.util.Locale::class.java)
                .invoke(view, android.text.format.DateFormat.is24HourFormat(view.context), java.util.Locale.getDefault())
            view.javaClass.getMethod("refreshTime").invoke(view)
        }.onFailure { Log.w(Keys.TAG, "editor: tick failed", it) }
        view.invalidate()
    }
}
