package dev.ntweaks.hook.stock

import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockSettings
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
 * the lock screen's by [DateHook], while the preview shows the custom clock ([EditorBox.face]).
 */
object PreviewDate {
    private const val VIEWS = "com.nothing.wallpaper.picker.lockscreen.ui.view"
    private val views: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
    private val widths = WeakHashMap<View, Float>()

    /** How wide [v]'s line (prefix, date, alarm) was last drawn; Nothing centres it in the view. */
    fun width(v: View): Float? = widths[v]

    /**
     * How much lower [v]'s styled date ends than Nothing's own. Nothing centres the date in a row of fixed height, so a
     * larger or taller one reaches down into the clock; the lock screen's row grows instead, pushing the clock down.
     */
    fun drop(v: View): Float {
        // Worked out when asked, so the box is measured under the date it draws: learnt in onDraw it came a frame late.
        val p = (stockPaint ?: return 0f)(v) ?: return 0f
        val all = prefs?.all ?: return 0f
        val s = DateStyle.read(all)
        if (!custom(v) || !s.show) return 0f
        scratch.set(p)
        style(v, scratch, s, all)
        return kotlin.math.abs(scratch.ascent() + scratch.descent()) / 2 - kotlin.math.abs(p.ascent() + p.descent()) / 2
    }
    private val drops = WeakHashMap<View, Float>()
    private val scratch = Paint()
    private var stockPaint: ((View) -> Paint?)? = null
    private var prefs: SharedPreferences? = null
    private var fonts: FontLoader? = null

    /**
     * Whether date row [v] sits over the custom clock: the editor's preview shows the face being edited, Nothing's
     * other previews (Customisation's cards) the saved one.
     */
    private fun custom(v: View): Boolean =
        if (EditorBox.inEditor(v)) EditorBox.face == FaceList.DEPTH
        else ClockSettings.faceId(android.provider.Settings.Secure.getString(v.context.contentResolver, ClockSettings.FACE)) == FaceList.DEPTH

    private fun style(v: View, p: Paint, s: DateStyle, all: Map<String, *>) {
        p.textSize = p.textSize * s.sizePct / 100f
        if (s.font == "clock") {
            val c = ClockStyle.read(all)
            p.typeface = (fonts ?: FontLoader(m, v.context.applicationContext).also { fonts = it }).typeface(c.font, c.weight)
        }
    }
    private var m: XposedModule? = null
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val host = cl.loadClass("$VIEWS.ClockHostEditPreview")
        val setUp = host.declaredMethods.first { it.name == "a" && it.parameterCount == 5 && it.parameterTypes[0] == Boolean::class.java }
        m.hook(setUp).intercept { chain -> chain.proceed().also { redraw() } } // the face changed

        val top = cl.loadClass("$VIEWS.TopAreaView")
        val date = top.getDeclaredField("r").apply { isAccessible = true }
        val paint = top.getDeclaredField("L").apply { isAccessible = true }
        this.m = m
        this.prefs = prefs
        stockPaint = { v -> if (top.isInstance(v)) paint.get(v) as Paint? else null }
        val (prefix, alarm) = listOf("q", "s").map { top.getDeclaredField(it).apply { isAccessible = true } }
        val (gap, alarmGap) = listOf("A", "B").map { top.getDeclaredField(it).apply { isAccessible = true } }
        val icon = top.getDeclaredField("E").apply { isAccessible = true }
        // As onDraw sums it: prefix, gap, date and, with an alarm, its icon and time.
        fun width(v: View, p: Paint): Float {
            val a = alarm.get(v) as String?
            return p.measureText(prefix.get(v) as String? ?: "") + gap.getFloat(v) + p.measureText(date.get(v) as String) +
                if (a.isNullOrEmpty()) 0f else (icon.get(v) as android.graphics.Rect).width() + p.measureText(a) + 2 * alarmGap.getFloat(v)
        }
        m.hook(top.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            views += v
            val original = date.get(v) as String?
            if (original == null || !custom(v)) return@intercept chain.proceed()
            val all = prefs.all
            val s = DateStyle.read(all)
            val p = paint.get(v) as Paint
            val size = p.textSize
            val color = p.color
            val typeface = p.typeface
            val stockHalf = kotlin.math.abs(p.ascent() + p.descent()) / 2
            date.set(v, if (s.show) DateText.text(s, original, Date(), Locale.getDefault()).toString() else "")
            style(v, p, s, all)
            val baseColor = DateHook.color(v.context, if (EditorBox.previewDoze > 0.5f) -1 else color, all)
            p.color = if (EditorBox.previewDoze > 0.5f && dev.ntweaks.clock.ColorPrefs.read(all).aod == "white") -1 else baseColor
            widths[v] = width(v, p)
            val drop = if (s.show) kotlin.math.abs(p.ascent() + p.descent()) / 2 - stockHalf else 0f
            if (kotlin.math.abs(drop - (drops[v] ?: 0f)) > 0.5f) { drops[v] = drop; v.post { v.requestLayout() } } // the clock box starts under it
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

    fun redraw() = views.toList().forEach(View::invalidate)
}
