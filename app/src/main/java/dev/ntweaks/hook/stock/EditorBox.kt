package dev.ntweaks.hook.stock

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.view.View
import android.view.animation.PathInterpolator
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockBox
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.ClockSettings.Mode
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.Frame
import dev.ntweaks.hook.clock.ClockLayoutHook
import dev.ntweaks.hook.clock.FaceCreateHook
import dev.ntweaks.hook.clock.FaceDrawHook
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * The custom clock's box in Nothing's editor preview, for the staged mode: from under the preview's date to
 * [ClockBox.bottom], as on the lock screen. Nothing's clock border follows it and, while the clock area is expanded,
 * the widget area fades out; both animate when the mode changes.
 * A stock face leaves Nothing's boxes alone.
 */
object EditorBox {
    private const val VIEWS = "com.nothing.wallpaper.picker.lockscreen.ui.view"
    private const val MS = 400L
    private val EASE = PathInterpolator(0.4f, 0f, 0f, 1f)

    /** The face the preview shows. */
    var face: String? = null
        private set
    private var host: WeakReference<View>? = null // ClockHostEditPreview
    private var bottom = 0f // the box's bottom on screen, animated
    private var lastTop = 0f
    private var shown: Mode? = null // the mode the preview shows
    private var anim: ValueAnimator? = null
    private val hostTops = java.util.WeakHashMap<View, Float>()

    fun install(m: XposedModule, cl: ClassLoader) {
        val hostClass = cl.loadClass("$VIEWS.ClockHostEditPreview")
        val setUp = hostClass.declaredMethods.first { it.name == "a" && it.parameterCount == 5 && it.parameterTypes[0] == Boolean::class.java }
        m.hook(setUp).intercept { chain ->
            val h = chain.thisObject as View
            StockEditor.seedFrom(h.context)
            if (host?.get() !== h) { bottom = 0f; lastTop = 0f }
            host = WeakReference(h)
            val was = face
            chain.getArg(1)?.let { model -> face = runCatching { model.javaClass.getMethod("e").invoke(model) as String? }.getOrNull() }
            // Nothing re-applies the face when Expand changes, maybe before our listener: that change animates too.
            chain.proceed().also { update(animate = face == was && shown != null) }
            if (face != was && face == FaceList.DEPTH && ClockStyle.read(StockEditor.draft.all).warp) DepthToggle.on()
        }

        // Nothing sizes the preview to its clock slot and the card around it clips: tall enough for the box instead.
        val setMeasured = View::class.java.getDeclaredMethod("setMeasuredDimension", Int::class.java, Int::class.java).apply { isAccessible = true }
        m.hook(hostClass.getDeclaredMethod("onMeasure", Int::class.java, Int::class.java)).intercept { chain ->
            chain.proceed().also {
                val h = chain.thisObject as View
                val t = top(h)
                if (shown != null && t != null && (bottom == 0f || (anim?.isRunning != true && kotlin.math.abs(t - lastTop) > 1f))) {
                    lastTop = t
                    bottom = target(h, shown!!, t)
                }
                val need = (bottom - ClockLayoutHook.resting(h)[1]).toInt()
                if (shown != null && bottom > 0f && need > h.measuredHeight) setMeasured.invoke(h, h.measuredWidth, need)
            }
        }
        val viewHostClass = cl.loadClass("$VIEWS.ClockHostView")
        listOf(hostClass, viewHostClass).map { cls ->
            generateSequence<Class<*>>(cls) { it.superclass }.firstNotNullOf { c ->
                runCatching { c.getDeclaredMethod("onLayout", Boolean::class.java, Int::class.java, Int::class.java, Int::class.java, Int::class.java) }.getOrNull()
            }
        }.distinct().forEach { onLayout ->
            m.hook(onLayout).intercept { chain ->
                chain.proceed().also {
                    val h = chain.thisObject as View
                    if (h.javaClass.name !in HOSTS) return@also
                    val t = top(h) ?: return@also
                    if (h === host?.get() && shown != null) {
                        if (bottom == 0f || (anim?.isRunning != true && kotlin.math.abs(t - lastTop) > 1f)) {
                            lastTop = t
                            bottom = target(h, shown!!, t)
                            h.post { redraw(h) }
                        }
                    } else if (h !== host?.get()) {
                        val mode = ClockSettings.modeFor(StockEditor.expand, FaceList.DEPTH)
                        widgets(h, show = mode?.expanded != true, animate = false)
                        val prev = hostTops[h]
                        if (prev == null || kotlin.math.abs(t - prev) > 1f) {
                            hostTops[h] = t
                            h.post { ClockLayoutHook.relayout() }
                        }
                    }
                }
            }
        }

        // The border and BoxGestures' outlines read the draft: redraw them when it changes (Reset size, say).
        StockEditor.draft.registerOnSharedPreferenceChangeListener { _, key -> if (Keys.isClock(key)) redrawBorder() }

        // The border is drawn to height `t` (set by ClockHostEditBorderView.d); ours while the custom clock shows.
        val border = cl.loadClass("$VIEWS.ClockHostEditBorderView")
        val height = border.getDeclaredField("t").apply { isAccessible = true }
        val drawable = border.getDeclaredField("s").apply { isAccessible = true }
        m.hook(border.getDeclaredMethod("onDraw", Canvas::class.java)).intercept { chain ->
            val v = chain.thisObject as View
            if (shown == null || bottom == 0f) return@intercept chain.proceed()
            val nothing = height.get(v)
            // The room the clock can really take: with Warp, down to where its tallest digit would stop.
            val reach = frame()?.let { (mode, box) -> reach(box, ClockBox.read(StockEditor.draft.all, mode)) } ?: bottom
            height.set(v, (reach - ClockLayoutHook.resting(v)[1]).toInt())
            try { chain.proceed() } finally { height.set(v, nothing) }
            BoxGestures.drawOn(v, chain.getArg(0) as Canvas, (drawable.get(v) as android.graphics.drawable.Drawable?)?.bounds)
            null
        }

        StockEditor.expandListeners += { update(animate = true) }
    }

    private fun mode(): Mode? = ClockSettings.modeFor(StockEditor.expand, face)

    /**
     * The mode and its box on screen for a custom clock view [v] in one of Nothing's previews; null elsewhere or for a
     * stock face. The editor's preview shows the staged mode; Nothing's lock screen page (ClockHostView, whose clocks
     * sit in a swipeable pager) the saved one. The box spans the clock's own page, so the pager's scroll can't shift it.
     */
    fun box(v: View): Pair<Mode, Frame>? {
        val h = generateSequence(v.parent) { it.parent }.filterIsInstance<View>().firstOrNull { it.javaClass.name in HOSTS } ?: return null
        StockEditor.seedFrom(v.context)
        val top = top(h) ?: return null
        val left = ClockLayoutHook.resting(v.parent as View)[0].toFloat()
        if (h === host?.get()) {
            val mode = shown ?: return null
            if (bottom == 0f || (anim?.isRunning != true && kotlin.math.abs(top - lastTop) > 1f)) {
                lastTop = top
                bottom = target(h, mode, top)
            }
            return mode to Frame(left, top, left + h.width, bottom)
        }
        val mode = ClockSettings.modeFor(StockEditor.expand, FaceList.DEPTH) ?: return null
        return mode to Frame(left, top, left + h.width, target(h, mode, top))
    }

    /** The editor preview's staged mode and its box on screen, while it shows the custom clock. */
    fun frame(): Pair<Mode, Frame>? {
        val h = host?.get()?.takeIf { it.isAttachedToWindow } ?: return null
        val mode = shown ?: return null
        val top = top(h) ?: return null
        if (bottom == 0f || (anim?.isRunning != true && kotlin.math.abs(top - lastTop) > 1f)) {
            lastTop = top
            bottom = target(h, mode, top)
        }
        val left = ClockLayoutHook.resting(h)[0].toFloat()
        return mode to Frame(left, top, left + h.width, bottom)
    }

    /**
     * The lowest the clock at layout [l] can reach in [box]: its box's bottom, or with Warp where its tallest digit
     * would stop above the subject.
     */
    fun reach(box: Frame, l: ClockBox.Layout): Float {
        val f = ClockBox.frame(box, l)
        val c = clock() ?: return box.b
        return FaceDrawHook.reach(c, f.copy(b = box.b))?.let { minOf(box.b, f.t + it) } ?: box.b
    }

    /** The preview's date on screen, around its text (the row spans the preview), while it shows the custom clock. */
    fun date(): Frame? {
        val h = host?.get()?.takeIf { shown != null } ?: return null
        val d = h.findViewById<View>(NtViews.id(h.context, "top_area"))?.takeIf { it.isLaidOut && it.isShown } ?: return null
        val at = ClockLayoutHook.resting(d)
        val row = Frame(at[0].toFloat(), at[1].toFloat(), (at[0] + d.width).toFloat(), (at[1] + d.height).toFloat())
        val half = (PreviewDate.width(d)?.takeIf { it > 0f } ?: return row) / 2 + 12 * h.resources.displayMetrics.density
        val mid = at[0] + d.width / 2f
        return row.copy(l = maxOf(row.l, mid - half), r = minOf(row.r, mid + half))
    }

    /** The custom clock's view in the editor preview. */
    fun clock(): View? = host?.get()?.let { h ->
        FaceCreateHook.liveViews.firstOrNull { c -> c.isAttachedToWindow && generateSequence(c.parent) { it.parent }.any { it === h } }
    }

    /** Redraws the box's border view (and what [BoxGestures] draws on it). */
    fun redrawBorder() {
        val h = host?.get() ?: return
        h.findViewById<View>(NtViews.id(h.context, "bgBorder"))?.invalidate()
    }

    private val HOSTS = setOf("$VIEWS.ClockHostEditPreview", "$VIEWS.ClockHostView")

    private fun top(h: View): Float? {
        val date = h.findViewById<View>(NtViews.id(h.context, "top_area"))?.takeIf { it.isLaidOut } ?: return null
        return ClockLayoutHook.resting(date)[1] + date.height - DATE_PAD_DP * h.resources.displayMetrics.density
    }

    // ponytail: measured on the Phone 2 (preview date 5px taller below its text than the lock screen's); measure the text if it drifts
    private const val DATE_PAD_DP = 2f // the preview date's extra room under its text, so the box starts where the lock screen's does

    private fun target(h: View, mode: Mode, top: Float) =
        ClockBox.bottom(mode, top, h.resources.displayMetrics.density, h.rootView.height, ClockLayoutHook.fodTop())

    private fun update(animate: Boolean) {
        val h = host?.get() ?: return
        val mode = mode()
        if (mode == shown && anim?.isRunning == true) return // already on its way there
        shown = mode
        widgets(h, show = mode?.expanded != true, animate)
        anim?.cancel()
        if (mode == null) { bottom = 0f; lastTop = 0f; return } // Nothing's own border and layout
        val t = top(h) ?: return
        lastTop = t
        val to = target(h, mode, t)
        if (!animate || bottom == 0f) { bottom = to; redraw(h); return }
        anim = ValueAnimator.ofFloat(bottom, to).apply {
            duration = MS
            interpolator = EASE
            addUpdateListener { bottom = it.animatedValue as Float; redraw(h) }
            start()
        }
    }

    private fun redraw(h: View) {
        h.requestLayout()
        h.findViewById<View>(NtViews.id(h.context, "bgBorder"))?.invalidate()
        ClockLayoutHook.relayout()
    }

    /** The widget area, faded out and untappable (invisible) while the clock area is expanded. */
    private fun widgets(h: View, show: Boolean, animate: Boolean) {
        listOf("workspace", "accessibility_layout").mapNotNull { h.rootView.findViewById<View>(NtViews.id(h.context, it)) }.forEach { w ->
            val to = if (show) 1f else 0f
            val settled = if (show) w.visibility == View.VISIBLE && w.alpha == 1f else w.visibility != View.VISIBLE
            if (settled) return@forEach
            w.animate().cancel()
            if (show) w.visibility = View.VISIBLE
            val hide = { if (!show) w.visibility = View.INVISIBLE }
            if (animate) w.animate().alpha(to).setDuration(MS).setInterpolator(EASE).withEndAction(hide).start()
            else { w.alpha = to; hide() }
        }
    }
}
