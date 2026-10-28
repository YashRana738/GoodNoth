package dev.ntweaks.hook.stock

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.DateStyle
import dev.ntweaks.clock.DateText
import dev.ntweaks.clock.FaceList
import dev.ntweaks.hook.DateHook
import dev.ntweaks.hook.clock.FontLoader
import io.github.libxposed.api.XposedModule
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap

/**
 * The editor preview's date line (Nothing's `TopAreaView`, which draws its date string `r` with paint `L`) styled like
 * the lock screen's by [DateHook], while the preview shows the custom clock.
 */
object PreviewDate {
    private const val VIEWS = "com.nothing.wallpaper.picker.lockscreen.ui.view"
    private var face: String? = null // the face the preview shows
    private val views: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
    private var fonts: FontLoader? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val host = cl.loadClass("$VIEWS.ClockHostEditPreview")
        val setUp = host.declaredMethods.first { it.name == "a" && it.parameterCount == 5 && it.parameterTypes[0] == Boolean::class.java }
        m.hook(setUp).intercept { chain ->
            chain.getArg(1)?.let { model -> face = runCatching { model.javaClass.getMethod("e").invoke(model) as String? }.getOrNull() }
            redraw()
            chain.proceed()
        }

        val top = cl.loadClass("$VIEWS.TopAreaView")
        val date = top.getDeclaredField("r").apply { isAccessible = true }
        val paint = top.getDeclaredField("L").apply { isAccessible = true }
        m.hook(top.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            views += v
            val original = date.get(v) as String?
            if (face != FaceList.DEPTH || original == null) return@intercept chain.proceed()
            val all = prefs.all
            val s = DateStyle.read(all)
            val p = paint.get(v) as Paint
            val size = p.textSize
            val color = p.color
            val typeface = p.typeface
            date.set(v, if (s.show) DateText.text(s, original, Date(), Locale.getDefault()).toString() else "")
            p.textSize = size * s.sizePct / 100f
            if (s.font == "clock") {
                val c = ClockStyle.read(all)
                p.typeface = (fonts ?: FontLoader(m, v.context).also { fonts = it }).typeface(c.font, c.weight)
            }
            p.color = DateHook.color(v.context, color, all)
            try { chain.proceed() } finally {
                date.set(v, original)
                p.textSize = size
                p.color = color
                p.typeface = typeface
            }
        }

        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key in Keys.DATE_KEYS || Keys.isClock(key)) redraw()
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    private fun redraw() = views.toList().forEach(View::invalidate)
}
