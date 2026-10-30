package dev.ntweaks.hook.stock

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import dev.ntweaks.clock.FaceList
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Nothing's Clock face sheet (`ClockPickerPage`): the custom clock comes first in Clock Style with a pencil on its tile.
 * Tapping it once selects it; tapping it while selected opens its options over the stock sections, in Style and Layout
 * tabs: [CustomSections]' style pane, and Clock area (Expand clock area, Static / Dynamic) over the rest of its sections.
 * With the page open, tapping the preview's date or clock narrows it to that part's settings ([focus]); back widens it again.
 */
object ClockSheet {
    private const val VIEWS = "com.nothing.wallpaper.picker.lockscreen.ui.view"
    private const val PARAMS = "androidx.constraintlayout.widget.ConstraintLayout\$LayoutParams"
    private val STOCK = listOf("clock_style_text", "clockListView", "clock_size_text", "clockSize", "clock_align_text", "clockAlign")

    /** A page or preview part the sheet can narrow to. */
    enum class Part(val title: String, val layoutTab: Boolean = false) {
        CLOCK("Clock"),
        FONT("Font"),
        COLOUR("Colour"),
        GLASS("Liquid glass"),
        ANIMATION("Animation"),
        AOD("Always-on display"),
        AREA("Clock area", layoutTab = true),
        DEPTH("Depth", layoutTab = true),
        DATE("Date", layoutTab = true),
    }

    /** The part the page shows the settings of; null for all of them. */
    var focus: Part? = null
        private set

    private var page: WeakReference<ViewGroup>? = null
    private var tabs: LinearLayout? = null
    private var stylePane: View? = null
    private var layoutPane: View? = null
    private var panes: Map<Part, View> = emptyMap()
    private var tab = 0
    private var glassParent: Part? = null
    private var back: View? = null
    private var body: View? = null
    private var expandRow: View? = null
    private var expandSub: TextView? = null
    private var modes: LinearLayout? = null
    private var stockTitle: CharSequence? = null
    private var onBack: OnBackInvokedCallback? = null
    private val pencils = WeakHashMap<View, Pencil>()
    private val sized: MutableSet<View> = java.util.Collections.newSetFromMap(WeakHashMap())
    private var nothingOrder: List<String?> = emptyList() // clock ids as Nothing lists them
    private var shownOrder: List<String?> = emptyList() // as shown, the custom clock first

    fun install(m: XposedModule, cl: ClassLoader) {
        val list = cl.loadClass("$VIEWS.ClockSnapshotListView")
        val setClocks = list.declaredMethods.first { it.name == "i" && it.parameterCount == 2 && it.parameterTypes[0] == List::class.java }
        m.hook(setClocks).intercept { chain ->
            val clocks = chain.getArg(0) as List<*>
            val (custom, stock) = clocks.partition { idOf(it) == FaceList.DEPTH }
            nothingOrder = clocks.map(::idOf)
            shownOrder = (custom + stock).map(::idOf)
            chain.proceed(arrayOf(custom + stock, chain.getArg(1)))
        }
        // Nothing selects (and scrolls to) a tile by its index in its own order.
        m.hook(list.getDeclaredMethod("l", Int::class.java, Boolean::class.java)).intercept { chain ->
            val i = nothingOrder.getOrNull(chain.getArg(0) as Int)?.let(shownOrder::indexOf) ?: -1
            if (i < 0) chain.proceed() else chain.proceed(arrayOf(i, chain.getArg(1)))
        }

        // Tiles are recycled: every bind decides whether this one carries the pencil.
        val holder = cl.loadClass("$VIEWS.ClockSnapshotListView\$a\$a")
        val bind = cl.loadClass("$VIEWS.ClockSnapshotListView\$a").declaredMethods
            .first { it.parameterTypes.contentEquals(arrayOf(holder, Int::class.java)) }
        val itemView = generateSequence<Class<*>>(holder) { it.superclass }.flatMap { it.declaredFields.asSequence() }
            .first { it.type == View::class.java }.apply { isAccessible = true }
        m.hook(bind).intercept { chain ->
            chain.proceed().also {
                val tile = itemView.get(chain.getArg(0)) as View
                decorate(tile, idOf(tile.tag) == FaceList.DEPTH)
            }
        }

        val pageClass = cl.loadClass("$VIEWS.ClockPickerPage")
        val params = cl.loadClass(PARAMS)
        m.hook(pageClass.getDeclaredConstructor(Context::class.java, android.util.AttributeSet::class.java, Int::class.java))
            .intercept { chain -> chain.proceed().also { build(chain.thisObject as ViewGroup, params, m) } }

        // The sheet drags down to close unless a touch starts on the preview clock; on our page scrolled down, the
        // drag scrolls it back up instead (`D` is Launcher's AbstractSlideInView.mNoIntercept).
        val noIntercept = cl.loadClass("com.android.launcher3.views.e").getDeclaredField("D").apply { isAccessible = true }
        m.hook(cl.loadClass("$VIEWS.ClockPickerBottomSheet").getDeclaredMethod("k", MotionEvent::class.java)).intercept { chain ->
            chain.proceed().also {
                val e = chain.getArg(0) as MotionEvent
                val b = body
                if (e.actionMasked == MotionEvent.ACTION_DOWN && b != null && b.isShown && b.canScrollVertically(-1) && over(b, e)) {
                    noIntercept.setBoolean(chain.thisObject, true)
                }
            }
        }

        // With our page open, a touch on the preview's date or clock goes to the preview (BoxGestures), not to closing
        // the sheet. The sheet's own k sets the flag from Nothing's clock view first, then its base class reads it.
        m.hook(cl.loadClass("com.android.launcher3.views.e").getDeclaredMethod("k", MotionEvent::class.java)).intercept { chain ->
            val e = chain.getArg(0) as MotionEvent
            if (e.actionMasked == MotionEvent.ACTION_DOWN && isOpen() && BoxGestures.grabs(e.rawX, e.rawY)) {
                noIntercept.setBoolean(chain.thisObject, true)
            }
            chain.proceed()
        }
        // Dismissed (a tap or drag outside): the preview's part boxes go with it, and back is Nothing's again.
        m.hook(cl.loadClass("$VIEWS.ClockPickerBottomSheet").getDeclaredMethod("onDetachedFromWindow")).intercept { chain ->
            chain.proceed().also {
                page?.get()?.let { p -> onBack?.let { activity(p.context)?.onBackInvokedDispatcher?.unregisterOnBackInvokedCallback(it) } }
                onBack = null
                focus = null
                CustomSections.release()
                EditorBox.setAodPreview(false)
                EditorBox.redrawBorder()
            }
        }

        StockEditor.expandListeners += { refresh() }
    }

    private fun over(v: View, e: MotionEvent) = android.graphics.Rect().let { v.getGlobalVisibleRect(it) && it.contains(e.rawX.toInt(), e.rawY.toInt()) }

    private fun decorate(tile: View, custom: Boolean) {
        val had = pencils[tile]
        if (!custom) {
            had?.let { tile.overlay.remove(it); pencils.remove(tile); tile.setOnTouchListener(null) }
            return
        }
        if (had != null) return
        val pencil = Pencil(tile.context)
        pencils[tile] = pencil
        tile.overlay.add(pencil)
        pencil.setBounds(0, 0, tile.width, tile.height)
        // Once per tile: a recycled tile that turns custom again would stack another.
        if (sized.add(tile)) tile.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> pencils[v]?.setBounds(0, 0, v.width, v.height) }
        // The first tap selects the custom clock (Nothing's click); a tap while it's selected opens its page instead.
        var editing = false
        tile.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> editing = v.isSelected
                MotionEvent.ACTION_UP -> if (editing) open()
            }
            editing
        }
    }

    private fun build(page: ViewGroup, params: Class<*>, m: XposedModule) {
        this.page = WeakReference(page)
        val ctx = page.context
        // A sheet dismissed with our page open leaves its back callback behind.
        onBack?.let { activity(ctx)?.onBackInvokedDispatcher?.unregisterOnBackInvokedCallback(it) }
        onBack = null
        fun id(name: String) = NtViews.id(ctx, name)
        fun lp(w: Int, h: Int, vararg c: Pair<String, Int>) =
            (params.getConstructor(Int::class.java, Int::class.java).newInstance(w, h) as ViewGroup.MarginLayoutParams)
                .also { p -> c.forEach { (field, v) -> params.getField(field).setInt(p, v) } }

        back = ImageView(ctx).apply {
            setImageResource(NtViews.id(ctx, "nt_ic_arrow_back", "drawable"))
            setBackgroundResource(NtViews.id(ctx, "nt_control_background_material", "drawable"))
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = "Back"
            visibility = View.GONE
            setOnClickListener { back() }
            page.addView(this, lp(NtViews.dp(ctx, 48), NtViews.dp(ctx, 48), "topToTop" to PARENT, "bottomToTop" to id("top_guide"),
                "startToStart" to PARENT).apply { marginStart = NtViews.dp(ctx, 12) })
        }

        val pad = NtViews.dp(ctx, 24)
        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, 0, pad, pad) }
        val built = CustomSections.build(ctx, m)
        val areaRow = CustomSections.pageRow(ctx, "Clock area") { focus(Part.AREA) }
        expandSub = areaRow.second
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(areaRow.first)
            addView(built.layoutList)
        }
        val area = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        expandRow = NtViews.switchRow(ctx, "Expand clock area", "Turn on to expand the clock area and hide widgets.",
            StockEditor.expand != 0) { on -> StockEditor.setExpand(if (on) lastMode else 0) }
        area.addView(expandRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = NtViews.dp(ctx, 8) })
        modes = NtViews.options(ctx, listOf("Static", "Dynamic"), perRow = 2) { i -> lastMode = i + 1; StockEditor.setExpand(i + 1) }
        area.addView(modes, LinearLayout.LayoutParams(-1, -2).apply { topMargin = NtViews.dp(ctx, 8) })
        area.addView(NtViews.caption(ctx, "Static keeps the stock clock and widget area. Dynamic reaches down to the fingerprint icon " +
            "and gives up height when notifications need the room.").also { modesTip = WeakReference(it) })
        area.addView(built.sizePane)

        stylePane = built.styleList
        layoutPane = layout
        panes = built.panes + (Part.AREA to area)
        val tabs = NtViews.options(ctx, listOf("Style", "Layout"), perRow = 2) { i -> tab = i; show() }
        this.tabs = tabs
        tab = 0
        column.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = NtViews.dp(ctx, 4) })
        column.addView(built.styleList)
        column.addView(layout)
        panes.values.forEach(column::addView)
        show()
        body = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            visibility = View.GONE
            addView(column)
            page.addView(this, lp(0, 0, "topToBottom" to id("top_guide"), "bottomToBottom" to id("clockAlign"),
                "startToStart" to PARENT, "endToEnd" to PARENT))
        }
        refresh()
    }

    private var lastMode = 1
    private var modesTip: WeakReference<View>? = null

    /** Whether the custom clock page is up. */
    fun isOpen() = body?.isShown == true

    /** Narrows the page to [part]'s settings (null: all of them). */
    fun focus(part: Part?) {
        if (part == Part.GLASS) glassParent = focus.takeIf { it == Part.COLOUR }
        focus = part
        if (part?.layoutTab == true) tab = 1 else if (part != null && part != Part.CLOCK) tab = 0
        show()
        EditorBox.redrawBorder()
    }

    /**
     * Shows the panes for [tab] and [focus]: a sub-page on its own, or the Style / Layout group list.
     */
    private fun show() {
        val f = focus
        val sub = f != null && f != Part.CLOCK
        tabs?.let { NtViews.select(it, tab); it.visibility = if (sub) View.GONE else View.VISIBLE }
        stylePane?.visibility = if (!sub && tab == 0) View.VISIBLE else View.GONE
        layoutPane?.visibility = if (!sub && tab == 1) View.VISIBLE else View.GONE
        panes.forEach { (part, v) -> v.visibility = if (f == part) View.VISIBLE else View.GONE }
        page?.get()?.let { p -> p.findViewById<TextView>(NtViews.id(p.context, "clock_title")) }?.takeIf { body?.visibility == View.VISIBLE }
            ?.text = f?.title ?: "Custom clock"
        EditorBox.setAodPreview(f == Part.AOD && body?.visibility == View.VISIBLE)
        (body as? ScrollView)?.scrollTo(0, 0)
    }

    /** Back: from a sub-page to its parent page (Liquid glass returns to Colour when opened from there), then off the page. */
    private fun back() = when (focus) {
        Part.GLASS -> focus(glassParent)
        null -> close()
        else -> focus(null)
    }

    private fun open() {
        val p = page?.get() ?: return
        STOCK.forEach { p.findViewById<View>(NtViews.id(p.context, it))?.visibility = View.INVISIBLE }
        p.findViewById<TextView>(NtViews.id(p.context, "clock_title"))?.let { stockTitle = it.text }
        focus = null
        tab = 0
        back?.visibility = View.VISIBLE
        body?.visibility = View.VISIBLE
        show()
        refresh()
        EditorBox.redrawBorder()
        activity(p.context)?.onBackInvokedDispatcher?.let { d ->
            onBack = OnBackInvokedCallback { back() }.also { d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, it) }
        }
    }

    private fun close() {
        val p = page?.get() ?: return
        STOCK.forEach { p.findViewById<View>(NtViews.id(p.context, it))?.visibility = View.VISIBLE }
        stockTitle?.let { p.findViewById<TextView>(NtViews.id(p.context, "clock_title"))?.text = it }
        back?.visibility = View.GONE
        body?.visibility = View.GONE
        focus = null
        EditorBox.setAodPreview(false)
        EditorBox.redrawBorder()
        onBack?.let { activity(p.context)?.onBackInvokedDispatcher?.unregisterOnBackInvokedCallback(it) }
        onBack = null
    }

    private fun refresh() {
        val expand = StockEditor.expand
        if (expand != 0) lastMode = expand
        expandRow?.let { NtViews.switchOf(it).isChecked = expand != 0 }
        expandSub?.text = when (expand) { 1 -> "Static"; 2 -> "Dynamic"; else -> "Standard" }
        modes?.let { NtViews.select(it, expand - 1); it.visibility = if (expand != 0) View.VISIBLE else View.GONE }
        modesTip?.get()?.visibility = if (expand != 0) View.VISIBLE else View.GONE
    }

    private fun activity(ctx: Context): Activity? =
        generateSequence(ctx) { (it as? ContextWrapper)?.baseContext }.firstNotNullOfOrNull { it as? Activity }

    /** A clock list item's id (`T1.a.a()`). */
    private fun idOf(item: Any?): String? = runCatching { item!!.javaClass.getMethod("a").invoke(item) as String? }.getOrNull()

    private const val PARENT = 0

    /** The pencil centred on the custom clock's tile: Nothing's `ic_edit` on a dark disc. */
    private class Pencil(ctx: Context) : Drawable() {
        private val icon = ctx.getDrawable(NtViews.id(ctx, "ic_edit", "drawable"))!!.mutate().apply { setTint(Color.WHITE) }
        private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
        private val r = NtViews.dp(ctx, 22).toFloat()
        private val iconHalf = NtViews.dp(ctx, 12)

        override fun draw(canvas: Canvas) {
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            canvas.drawCircle(cx, cy, r, disc)
            icon.setBounds(cx.toInt() - iconHalf, cy.toInt() - iconHalf, cx.toInt() + iconHalf, cy.toInt() + iconHalf)
            icon.draw(canvas)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
