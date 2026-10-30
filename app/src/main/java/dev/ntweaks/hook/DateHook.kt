package dev.ntweaks.hook

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorResolver
import dev.ntweaks.clock.DateStyle
import dev.ntweaks.clock.DateText
import dev.ntweaks.hook.clock.FontLoader
import io.github.libxposed.api.XposedModule
import java.util.Date
import java.util.Locale
import java.util.WeakHashMap

/**
 * Styles the lock screen date line. KeyguardSliceProvider formats it (text is replaced there); the keyguard slice
 * view shows it in a TextView under `row`, whose size, colour and font are set again whenever it rebinds.
 */
object DateHook {
    private class Original(var size: Float, var color: Int?, val typeface: android.graphics.Typeface?, val shadow: FloatArray, val shadowColor: Int) {
        var applied = -1f // the size we last set
    }

    private val views = WeakHashMap<TextView, Original>()
    @Volatile private var lastDate: String? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly
    private var fonts: FontLoader? = null

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val provider = cl.loadClass("com.android.systemui.keyguard.KeyguardSliceProvider")
        val update = provider.getDeclaredMethod("updateClockLocked").apply { isAccessible = true }
        val attached = provider.getDeclaredMethod("getAttachedInstance")

        m.hook(provider.getDeclaredMethod("getFormattedDateLocked")).intercept { chain ->
            val original = chain.proceed() as String
            DateText.text(DateStyle.read(settings(prefs)), original, Date(), Locale.getDefault()).toString().also { lastDate = it }
        }

        val setText = TextView::class.java.getDeclaredMethod(
            "setText", CharSequence::class.java, TextView.BufferType::class.java, Boolean::class.javaPrimitiveType, Int::class.javaPrimitiveType,
        ).apply { isAccessible = true }
        // Every TextView in SystemUI, some built off the main thread (notification rows): the date is only on it, and
        // the WeakHashMap isn't safe to touch from elsewhere.
        m.hook(setText).intercept { chain ->
            val result = chain.proceed()
            val tv = chain.thisObject as TextView
            if (Looper.myLooper() === Looper.getMainLooper() && isDate(tv)) style(m, tv, prefs)
            result
        }
        m.hook(TextView::class.java.getMethod("setTextColor", Int::class.javaPrimitiveType)).intercept { chain ->
            val tv = chain.thisObject as TextView
            if (Looper.myLooper() !== Looper.getMainLooper()) return@intercept chain.proceed()
            val o = views[tv] ?: return@intercept chain.proceed()
            o.color = chain.getArg(0) as Int
            chain.proceed(arrayOf(color(tv.context, o.color ?: Color.WHITE, settings(prefs))))
        }

        val main = Handler(Looper.getMainLooper())
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key !in Keys.DATE_KEYS && !Keys.isClock(key) && key != ClockSettings.EXPAND && key != ClockSettings.FACE) return@OnSharedPreferenceChangeListener
            main.post {
                runCatching { attached.invoke(null)?.let { p -> synchronized(p) { update.invoke(p) } } } // new text → rebind
                views.keys.toList().forEach { runCatching { style(m, it, prefs) } } // same text: restyle in place
            }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /** The custom clock's settings while it's on; otherwise none, which reads as Nothing's stock date. */
    private fun settings(prefs: SharedPreferences): Map<String, *> = if (prefs.clockMode() != null) prefs.all else emptyMap<String, Any>()

    /** The date TextView: inside keyguard_slice_view > row, showing the text we last formatted. */
    private fun isDate(tv: TextView): Boolean {
        if (views.containsKey(tv)) return true
        val date = lastDate ?: return false
        if (tv.text?.length != date.length || tv.text.toString() != date) return false // cheap before the id lookups
        val row = tv.parent as? View ?: return false
        val slice = row.parent as? View ?: return false
        val res = tv.resources
        if (rowId == 0) {
            rowId = res.getIdentifier("row", "id", "com.android.systemui")
            sliceId = res.getIdentifier("keyguard_slice_view", "id", "com.android.systemui")
        }
        return row.id != View.NO_ID && row.id == rowId && slice.id == sliceId
    }

    private var rowId = 0
    private var sliceId = 0

    private fun style(m: XposedModule, tv: TextView, prefs: SharedPreferences) {
        val o = views.getOrPut(tv) {
            Original(tv.textSize, tv.currentTextColor, tv.typeface, floatArrayOf(tv.shadowRadius, tv.shadowDx, tv.shadowDy), tv.shadowColor)
        }
        val s = DateStyle.read(settings(prefs))
        tv.visibility = if (s.show) View.VISIBLE else View.GONE
        // Not ours any more: Nothing sized it again (font scale, display size), so that's the stock size now.
        if (o.applied >= 0f && kotlin.math.abs(tv.textSize - o.applied) > 0.5f) o.size = tv.textSize
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, o.size * s.sizePct / 100f)
        o.applied = tv.textSize
        tv.typeface = if (s.font == "clock") {
            val c = ClockStyle.read(settings(prefs))
            (fonts ?: FontLoader(m, tv.context).also { fonts = it }).typeface(c.font, c.weight)
        } else o.typeface
        tv.setTextColor(o.color ?: tv.currentTextColor) // goes through the setTextColor hook
        if (prefs.clockMode() != null) tv.setShadowLayer(0f, 0f, 0f, 0)
        else tv.setShadowLayer(o.shadow[0], o.shadow[1], o.shadow[2], o.shadowColor)
    }

    /** The date's colour under the custom clock's settings [all], given Nothing's own ([nothing]). */
    fun color(ctx: Context, nothing: Int, all: Map<String, *>): Int {
        val s = DateStyle.read(all)
        return when (s.colorMode) {
            "custom" -> s.color
            "clock" -> ColorResolver.ink(ColorPrefs.read(all), nothing, Color.luminance(nothing) > 0.5f, false) { dark ->
                ctx.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)
            }.color
            else -> nothing
        }
    }
}
