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
    /** Whether the Always-on display sub-page is open and the preview is showing the black-screen AOD state. */
    var aodPreview = false
        private set
    /** Live 0..1 doze progress in the editor preview (0 lock screen, 1 black-screen AOD). */
    var previewDoze = 0f
        private set
    /** The preview clock's own way to and from AOD, as on the lock screen. */
    val motion = dev.ntweaks.clock.AodMotion()
    private var aodAnim: ValueAnimator? = null
    private val stockBg = java.util.WeakHashMap<View, android.graphics.drawable.Drawable?>() // wallpaper parents blacked out for AOD
    private var host: WeakReference<View>? = null // ClockHostEditPreview
    private var bottom = 0f // the box's bottom on screen, animated
    private var lastTop = 0f
    private var shown: Mode? = null // the mode the preview shows
    private var anim: ValueAnimator? = null
    private val hostTops = java.util.WeakHashMap<View, Float>()
    private val guarded: MutableSet<View> = java.util.Collections.newSetFromMap(java.util.WeakHashMap())

    fun install(m: XposedModule, cl: ClassLoader) {
        val hostClass = cl.loadClass("$VIEWS.ClockHostEditPreview")
        val setUp = hostClass.declaredMethods.first { it.name == "a" && it.parameterCount == 5 && it.parameterTypes[0] == Boolean::class.java }
        m.hook(setUp).intercept { chain ->
            val h = chain.thisObject as View
            StockEditor.seedFrom(h.context)
            // A new preview: animations of the old one would drive it, then snap.
            if (host?.get() !== h) { anim?.cancel(); aodAnim?.cancel(); bottom = 0f; lastTop = 0f; shown = null }
            host = WeakReference(h)
            guardWidgets(h)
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
                        cardWidgets(h)
                        guardWidgets(h)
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

        // The carousel cards too: Expand is read from the settings after they first laid out.
        StockEditor.expandListeners += { update(animate = true); hostTops.keys.toList().forEach(::cardWidgets) }
    }

    private fun awakeMode(): Mode? = ClockSettings.modeFor(StockEditor.expand, face)

    private fun mode(): Mode? = if (aodPreview && face == FaceList.DEPTH) Mode.AOD else awakeMode()

    /** Switches the editor preview between the awake lock screen and the live black-screen AOD preview. */
    fun setAodPreview(on: Boolean) {
        if (aodPreview == on) return
        aodPreview = on
        update(animate = true)
        animateDoze(if (on) 1f else 0f)
    }

    /** Replays the full lock-screen -> black-screen AOD transition in the editor preview. */
    fun replayAodTransition() {
        val h = host?.get() ?: return
        aodPreview = true
        shown = Mode.AOD
        top(h)?.let { t -> lastTop = t; bottom = target(h, Mode.AOD, t) }
        aodAnim?.cancel()
        previewDoze = 0f
        val style = ClockStyle.read(StockEditor.draft.all)
        motion.jump(0f)
        motion.go(1f, android.view.animation.AnimationUtils.currentAnimationTimeMillis(), style)
        applyAodVisuals(h, 0f)
        redraw(h)
        aodAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = style.aodMs
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                previewDoze = it.animatedValue as Float
                applyAodVisuals(h, previewDoze)
                redraw(h)
            }
            start()
        }
    }

    private fun animateDoze(to: Float) {
        val h = host?.get() ?: run { previewDoze = to; return }
        aodAnim?.cancel()
        val style = ClockStyle.read(StockEditor.draft.all)
        if (kotlin.math.abs(previewDoze - to) < 0.01f) {
            previewDoze = to
            motion.jump(to)
            applyAodVisuals(h, to)
            redraw(h)
            return
        }
        motion.go(to, android.view.animation.AnimationUtils.currentAnimationTimeMillis(), style)
        aodAnim = ValueAnimator.ofFloat(previewDoze, to).apply {
            duration = style.aodMs
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                previewDoze = it.animatedValue as Float
                applyAodVisuals(h, previewDoze)
                redraw(h)
            }
            start()
        }
    }

    private fun applyAodVisuals(h: View, doze: Float) {
        val s = ClockStyle.sCurve(doze)
        val root = h.rootView
        listOf("wallpaper_image", "wallpaper_depth_image").forEach { name ->
            root.findViewById<View>(NtViews.id(h.context, name))?.let { w ->
                // Black behind the fading wallpaper, Nothing's own background back once it's fully shown again. Only
                // the bottom layer's card: the depth layer's is full screen above the clock and would black it out.
                (w.parent as? View)?.takeIf { name == "wallpaper_image" }?.let { p ->
                    if (s > 0f) { if (p !in stockBg) stockBg[p] = p.background; p.setBackgroundColor(android.graphics.Color.BLACK) }
                    else if (p in stockBg) p.background = stockBg.remove(p)
                }
                w.alpha = 1f - s
            }
        }
        val showWidgets = awakeMode()?.expanded != true
        listOf("workspace", "accessibility_layout").mapNotNull { root.findViewById<View>(NtViews.id(h.context, it)) }.forEach { w ->
            w.animate().cancel()
            val a = if (showWidgets) 1f - s else 0f
            w.alpha = a
            w.visibility = if (a > 0.01f) View.VISIBLE else View.INVISIBLE
        }
        PreviewDate.redraw()
        clock()?.invalidate()
    }

    /**
     * The mode and frame for a custom clock view [v] in one of Nothing's previews, including the live S-curve
     * transition between the awake lock-screen frame and the AOD frame while [motion] runs.
     */
    fun editorTarget(v: View, all: Map<String, *>): Pair<Mode, Frame>? {
        val (m, b) = box(v) ?: return null
        val h = host?.get()
        if (h == null || ! (v === clock() || generateSequence(v.parent) { it.parent }.any { it === h })) {
            return m to ClockBox.frame(b, ClockBox.read(all, m))
        }
        val style = ClockStyle.read(all)
        val q = motion.size(android.view.animation.AnimationUtils.currentAnimationTimeMillis(), style)
        if (previewDoze <= 0f && q == 0f) return m to ClockBox.frame(b, ClockBox.read(all, m))
        if (previewDoze >= 1f && q == 1f) return Mode.AOD to ClockBox.clampedFrame(b, ClockBox.read(all, Mode.AOD)) // as on the lock screen
        val t = top(h) ?: return m to ClockBox.frame(b, ClockBox.read(all, m))
        val left = ClockLayoutHook.resting(v.parent as View)[0].toFloat()
        val awMode = awakeMode() ?: Mode.SMALL
        val awBox = moved(Frame(left, t, left + h.width, target(h, awMode, t)), h, awMode)
        val awWhole = ClockBox.frame(awBox, ClockBox.read(all, awMode))
        val awFrame = FaceDrawHook.reach(v, awWhole)?.takeIf { it < awWhole.h }?.let { awWhole.copy(b = awWhole.t + it) } ?: awWhole
        val aodBox = moved(Frame(left, t, left + h.width, target(h, Mode.AOD, t)), h, Mode.AOD)
        val aodTarget = ClockBox.clampedFrame(aodBox, ClockBox.read(all, Mode.AOD))
        return Mode.AOD to style.aodFrame(awFrame, aodTarget, q, aodBox)
    }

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
            return mode to moved(Frame(left, top, left + h.width, bottom), h, mode)
        }
        val mode = ClockSettings.modeFor(StockEditor.expand, FaceList.DEPTH) ?: return null
        return mode to moved(Frame(left, top, left + h.width, target(h, mode, top)), h, mode)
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
        // Where the clock is laid out from (box() and editorTarget), so outline and touches line up with it.
        val left = ClockLayoutHook.resting(clock()?.parent as? View ?: h)[0].toFloat()
        return mode to moved(Frame(left, top, left + h.width, bottom), h, mode)
    }

    /**
     * The lowest the clock at layout [l] can reach in [box]: its box's bottom, or with Warp where its tallest digit
     * would stop above the subject.
     */
    fun reach(box: Frame, l: ClockBox.Layout): Float {
        if (aodPreview) return box.b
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

    /** Whether [v] is inside the editor's preview (not one of Customisation's cards). */
    fun inEditor(v: View): Boolean = host?.get()?.let { h -> generateSequence<Any>(v) { (it as? View)?.parent }.any { it === h } } == true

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
        return ClockLayoutHook.resting(date)[1] + date.height - DATE_PAD_DP * h.resources.displayMetrics.density + PreviewDate.drop(date)
    }

    // ponytail: measured on the Phone 2 (preview date 5px taller below its text than the lock screen's); measure the text if it drifts
    private const val DATE_PAD_DP = 2f // the preview date's extra room under its text, so the box starts where the lock screen's does

    private fun moved(box: Frame, h: View, mode: Mode) = StockEditor.draft.all.let { all ->
        ClockBox.moved(box, ClockBox.offset(all), h.resources.displayMetrics.density, ClockBox.read(all, mode))
    }

    private fun target(h: View, mode: Mode, top: Float) =
        ClockBox.bottom(mode, top, h.resources.displayMetrics.density, h.rootView.height, ClockLayoutHook.fodTop())

    private fun update(animate: Boolean) {
        val h = host?.get() ?: return
        val mode = mode()
        if (mode == shown && anim?.isRunning == true) return // already on its way there
        shown = mode
        if (!aodPreview) widgets(h, show = mode?.expanded != true, animate)
        anim?.cancel()
        if (mode == null) { bottom = 0f; lastTop = 0f; shiftWidgets(h, 0f); return } // Nothing's own border and layout
        val t = top(h) ?: run { bottom = 0f; return } // not laid out yet: onMeasure places the box once it is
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
    /** A carousel card (Customisation) showing the custom face hides its widgets when the clock is expanded; a Nothing face keeps them. */
    private fun cardWidgets(h: View, onlyHide: Boolean = false) {
        if (FaceCreateHook.liveViews.none { c -> FaceCreateHook.faceOf[c] != null && generateSequence(c.parent) { it.parent }.any { it === h } }) return
        val show = ClockSettings.modeFor(StockEditor.expand, FaceList.DEPTH)?.expanded != true
        if (!show || !onlyHide) widgets(h, show, animate = false)
    }

    /**
     * Nothing shows a preview's widgets once they load, which can be after the clock laid out: on any layout of [h]'s
     * window, widgets that should be hidden under an expanded custom clock are hidden again.
     */
    private fun guardWidgets(h: View) {
        if (h in guarded) return
        guarded += h
        val ref = WeakReference(h)
        val vto = h.viewTreeObserver
        val onLayout = object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                val v = ref.get()
                // A gone card stops listening: otherwise every card ever shown keeps scanning on each layout.
                if (v == null || !v.isAttachedToWindow) { guarded.remove(v); if (vto.isAlive) vto.removeOnGlobalLayoutListener(this); return }
                if (v !== host?.get()) cardWidgets(v, onlyHide = true)
                else if (!aodPreview && anim?.isRunning != true && mode()?.expanded == true) widgets(v, show = false, animate = false)
            }
        }
        vto.addOnGlobalLayoutListener(onLayout)
    }

    /** The preview's widgets [gapDp] under its clock [v] at [f] while Small, as on the lock screen: never below where the biggest clock ends. */
    fun widgetsUnder(v: View, mode: Mode, f: Frame, gapDp: Int) {
        val h = host?.get() ?: return
        if (v !== clock()) return
        val area = area(h)?.takeIf { it.isLaidOut } ?: return
        val stock = ClockLayoutHook.resting(area)[1] + nothingTop(area)
        val lowest = box(v)?.second?.b ?: return
        val dy = if (mode == Mode.SMALL && !aodPreview) minOf(f.b + gapDp * h.resources.displayMetrics.density, lowest) - stock else 0f
        shiftWidgets(h, dy)
    }

    /**
     * Moves the widget pages and their outline (accessibility_layout) [dy] from where Nothing put them. Nothing sets the
     * workspace's translation as its sheet slides and only adds to a page's, so ours rides on the pages.
     */
    private fun shiftWidgets(h: View, dy: Float) {
        val ws = h.rootView.findViewById<View>(NtViews.id(h.context, "workspace")) as? android.view.ViewGroup ?: return
        for (i in 0 until ws.childCount) {
            val page = ws.getChildAt(i)
            val was = shifted[page] ?: 0f
            if (was != dy) { page.translationY += dy - was; shifted[page] = dy }
        }
        area(h)?.let { it.translationY = nothingTop(it) + dy; areaShift = dy }
    }

    private fun area(h: View) = h.rootView.findViewById<View>(NtViews.id(h.context, "accessibility_layout"))

    /** Nothing places the widget area by setting accessibility_layout's translation outright: its value, without ours. */
    private fun nothingTop(area: View): Float =
        area.translationY.let { now -> if (now == areaBase + areaShift) areaBase else now }.also { areaBase = it }

    private var areaBase = Float.NaN
    private var areaShift = 0f
    private val shifted = java.util.WeakHashMap<View, Float>()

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
