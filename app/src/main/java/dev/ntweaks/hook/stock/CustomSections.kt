package dev.ntweaks.hook.stock

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockBox
import dev.ntweaks.clock.ClockPattern
import dev.ntweaks.clock.ClockSettings.Mode
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPrefs
import dev.ntweaks.clock.ColorPresets
import dev.ntweaks.clock.DateStyle
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.hook.clock.FontLoader
import dev.ntweaks.hook.stock.NtViews.onUserChange
import dev.ntweaks.ui.FontImport
import io.github.libxposed.api.XposedInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The custom clock's settings on its page, shared by every mode. Style and Layout tabs each list tappable group tiles
 * that open their own sub-page: Font, Colour, Liquid glass and Animation under Style; Clock area (with Size), Depth
 * and Date under Layout. Each control writes [StockEditor.draft], which the preview follows; every control re-reads
 * the draft when it (or Expand) changes, discard included, and controls that would do nothing are hidden.
 */
object CustomSections {
    private val DATE_PATTERNS = listOf("", "EEEE d MMMM", "d MMM", "EEE d", "dd/MM", "EEEE")
    private val ANIMS = listOf("none", "slide", "fade", "roll", "blur")
    private val ANIM_LABELS = listOf("None", "Slide", "Fade", "Roll", "Blur")
    private val AOD_ANIMS = listOf("smooth", "weight_bounce", "size_bounce", "both_bounce", "elastic")
    private val AOD_ANIM_LABELS = listOf("Smooth", "Weight bounce", "Size bounce", "Wind-up", "Elastic")

    private val draft get() = StockEditor.draft
    private val refreshers = mutableListOf<() -> Unit>()
    // A drag writes four keys per frame: one refresh per frame, not one per key.
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> handler.removeCallbacks(refreshNow); handler.post(refreshNow) }
    private val refreshNow = Runnable { refresh() }
    private val handler = Handler(Looper.getMainLooper())
    private var listening = false
    private var fonts: FontLoader? = null // kept across sheet opens: every phone font loads once a process

    private fun refresh() = refreshers.forEach { it() }

    /** The sheet is gone: its controls stop following the draft (the next sheet builds its own). */
    fun release() {
        handler.removeCallbacks(refreshNow)
        draft.unregisterOnSharedPreferenceChangeListener(listener)
        refreshers.clear()
    }

    class Built(
        val styleList: View,
        val layoutList: View,
        val sizePane: View,
        val panes: Map<ClockSheet.Part, View>,
    )

    /** Builds the Style and Layout group lists, the Size section for Clock area, and each group's sub-page. */
    fun build(ctx: Context, m: XposedInterface): Built {
        refreshers.clear()
        draft.unregisterOnSharedPreferenceChangeListener(listener)
        draft.registerOnSharedPreferenceChangeListener(listener)
        if (!listening) { listening = true; StockEditor.expandListeners += { refresh() } }
        fun column() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val fontRow = pageRow(ctx, "Font") { ClockSheet.focus(ClockSheet.Part.FONT) }
        val colourRow = pageRow(ctx, "Colour") { ClockSheet.focus(ClockSheet.Part.COLOUR) }
        val glassRow = pageRow(ctx, "Liquid glass") { ClockSheet.focus(ClockSheet.Part.GLASS) }
        val animRow = pageRow(ctx, "Animation") { ClockSheet.focus(ClockSheet.Part.ANIMATION) }
        val aodRow = pageRow(ctx, "Always-on display") { ClockSheet.focus(ClockSheet.Part.AOD) }
        val styleList = column().apply {
            addView(fontRow.first)
            addView(colourRow.first)
            addView(glassRow.first)
            addView(animRow.first)
            addView(aodRow.first)
        }

        val depthRow = pageRow(ctx, "Depth") { ClockSheet.focus(ClockSheet.Part.DEPTH) }
        val dateRow = pageRow(ctx, "Date") { ClockSheet.focus(ClockSheet.Part.DATE) }
        val layoutList = column().apply {
            addView(depthRow.first)
            addView(dateRow.first)
        }

        val presets = ColorPresets.all(ctx.getColor(android.R.color.system_accent1_200), ctx.getColor(android.R.color.system_accent3_200))
        refreshers += {
            val all = draft.all
            val s = ClockStyle.read(all)
            val c = ColorPrefs.read(all)
            val d = DateStyle.read(all)
            fontRow.second.text = "${FontImport.label(s.font)} · ${s.weight}"
            val presetLabel = ColorPresets.selected(all, presets)?.let { id -> presets.firstOrNull { it.id == id }?.label }
            colourRow.second.text = when (c.mode) {
                "glass" -> "Liquid glass"
                "monet" -> if (c.monetSource == "accent") "Monet · Accent" else "Monet"
                "gradient" -> presetLabel ?: "Gradient"
                "custom" -> presetLabel ?: "Solid"
                else -> "Default"
            }
            glassRow.first.visibility = shown(c.mode == "glass")
            glassRow.second.text = "${c.liquid}%"
            animRow.second.text = ANIM_LABELS.getOrElse(ANIMS.indexOf(s.anim)) { "None" }
            val aodLayout = ClockBox.read(all, Mode.AOD)
            val aodH = ((aodLayout.scale.coerceIn(0.3f, 1f) * 100f) + 0.5f).toInt()
            val aodW = ((aodLayout.width.coerceIn(0.3f, 1f) * 100f) + 0.5f).toInt()
            aodRow.second.text = "${aodH}×${aodW}% · ${s.aodWeight}" // short: longer wraps the row's title
            depthRow.second.text = if (s.warp) "On · ${s.gapDp} dp" else "Off"
            dateRow.second.text = if (!d.show) "Off" else if (d.pattern.isEmpty()) "Stock"
                else runCatching { SimpleDateFormat(d.pattern, Locale.getDefault()).format(Date()) }.getOrDefault(d.pattern)
        }

        val panes = mapOf(
            ClockSheet.Part.FONT to column().apply { font(ctx, m, this) },
            ClockSheet.Part.COLOUR to column().apply { colour(ctx, this) },
            ClockSheet.Part.GLASS to column().apply { liquid(ctx, this) },
            ClockSheet.Part.ANIMATION to column().apply { animation(ctx, this) },
            ClockSheet.Part.AOD to column().apply { aod(ctx, this) },
            ClockSheet.Part.DEPTH to column().apply { depth(ctx, this) },
            ClockSheet.Part.DATE to column().apply { date(ctx, this) },
        )
        val sizePane = column().apply { size(ctx, this) }
        refresh()
        return Built(styleList, layoutList, sizePane, panes)
    }

    /** A tappable group tile: [label] on the left, current value summary + `›` on the right. */
    fun pageRow(ctx: Context, label: String, onClick: () -> Unit): Pair<View, TextView> {
        val value = TextView(ctx).apply {
            setTextAppearance(NtViews.id(ctx, "ntRobotoTextAppearance", "style"))
            setTextColor(ctx.getColor(NtViews.id(ctx, "material_color_on_surface_variant", "color")))
            textSize = 14f
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
        }
        val arrow = TextView(ctx).apply {
            setTextAppearance(NtViews.id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
            text = "›"
            textSize = 20f
            setPadding(NtViews.dp(ctx, 10), 0, 0, 0)
        }
        val trailing = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(value)
            addView(arrow)
        }
        return row(ctx, label, trailing, -2, onClick) to value
    }

    /** Liquid glass, a page of its own: the edge's height, curve, refraction and colour split, then the face. */
    private fun liquid(ctx: Context, col: LinearLayout) {
        col.addView(slider(ctx, "Height", 1, 100, 1, "%", Keys.CLOCK_LIQUID) { ColorPrefs.read(it).liquid })
        col.addView(slider(ctx, "Curve", 0, 100, 1, "%", Keys.CLOCK_LIQUID_CURVE) { ColorPrefs.read(it).curve })
        col.addView(slider(ctx, "Refraction", 0, 100, 1, "%", Keys.CLOCK_LIQUID_BEND) { ColorPrefs.read(it).bend })
        col.addView(slider(ctx, "Chromatic aberration", 0, 100, 1, "%", Keys.CLOCK_LIQUID_SPLIT) { ColorPrefs.read(it).split })
        col.addView(slider(ctx, "Frost", 0, 100, 1, "%", Keys.CLOCK_FROST) { ColorPrefs.read(it).frost })
        col.addView(slider(ctx, "White", 0, 100, 1, "%", Keys.CLOCK_LIQUID_WHITE) { ColorPrefs.read(it).white })
        col.addView(colourRow(ctx, "Tint", Keys.CLOCK_LIQUID_TINT) { it.tint })
        col.addView(slider(ctx, "Tint strength", 0, 100, 1, "%", Keys.CLOCK_LIQUID_TINT_AMOUNT) { ColorPrefs.read(it).tintAmount })
        val tilt = NtViews.switchRow(ctx, "Tilt light", "Moves the light and reflection as you tilt the phone.", true) { put(Keys.CLOCK_LIQUID_TILT to it) }
        col.addView(tilt, gapAbove(ctx))
        refreshers += { NtViews.switchOf(tilt).isChecked = ColorPrefs.read(draft.all).tilt }
    }

    private fun put(vararg kv: Pair<String, Any>) = put(kv.toMap())

    private fun put(values: Map<String, Any>) = draft.edit().apply {
        values.forEach { (k, v) ->
            when (v) {
                is Int -> putInt(k, v)
                is Boolean -> putBoolean(k, v)
                is Float -> putFloat(k, v)
                else -> putString(k, v.toString())
            }
        }
    }.apply()

    private fun colour(ctx: Context, col: LinearLayout) {
        val presets = ColorPresets.all(ctx.getColor(android.R.color.system_accent1_200), ctx.getColor(android.R.color.system_accent3_200))
        val size = NtViews.dp(ctx, 44)
        val circles = LinearLayout(ctx).apply {
            presets.forEachIndexed { i, p ->
                addView(NtViews.swatch(ctx, p.swatch).apply {
                    contentDescription = p.label
                    setOnClickListener { put(p.values) }
                }, LinearLayout.LayoutParams(size, size).apply { if (i > 0) marginStart = NtViews.dp(ctx, 12) })
            }
        }
        col.addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(circles) }, gapAbove(ctx))
        refreshers += { NtViews.select(circles, presets.indexOfFirst { it.id == ColorPresets.selected(draft.all, presets) }) }

        col.addView(NtViews.caption(ctx, "Custom"))
        val modes = listOf("custom", "monet", "gradient", "glass")
        val custom = NtViews.options(ctx, listOf("Solid", "Monet", "Gradient", "Liquid glass"), perRow = 2) { i -> put(Keys.CLOCK_COLOR_MODE to modes[i]) }
        col.addView(custom)
        val solid = colourRow(ctx, "Colour", Keys.CLOCK_COLOR) { it.color }
        col.addView(solid)

        val monet = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val sources = listOf("wallpaper", "accent")
        val source = NtViews.options(ctx, listOf("Wallpaper", "Accent"), perRow = 2) { i -> put(Keys.CLOCK_MONET_SOURCE to sources[i]) }
        monet.addView(source, gapAbove(ctx))
        val seed = colourRow(ctx, "Accent", Keys.CLOCK_MONET_SEED) { it.seed }
        monet.addView(seed)
        col.addView(monet)

        val gradient = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        gradient.addView(colourRow(ctx, "From", Keys.CLOCK_COLOR) { it.color })
        gradient.addView(colourRow(ctx, "To", Keys.CLOCK_COLOR2) { it.color2 })
        val dirs = listOf("vertical", "horizontal")
        val dir = NtViews.options(ctx, listOf("Vertical", "Horizontal", "Swap")) { i ->
            val c = ColorPrefs.read(draft.all)
            if (i < 2) put(Keys.CLOCK_GRADIENT_DIR to dirs[i]) else put(Keys.CLOCK_COLOR to c.color2, Keys.CLOCK_COLOR2 to c.color)
        }
        gradient.addView(dir, gapAbove(ctx))
        col.addView(gradient)

        // Liquid glass: clear digits that bend the wallpaper at their edges, set up on a page of their own.
        val glass = row(ctx, "Liquid glass", "›") { ClockSheet.focus(ClockSheet.Part.GLASS) }
        col.addView(glass)

        refreshers += {
            val c = ColorPrefs.read(draft.all)
            NtViews.select(custom, modes.indexOf(c.mode))
            solid.visibility = shown(c.mode == "custom")
            monet.visibility = shown(c.mode == "monet")
            NtViews.select(source, sources.indexOf(c.monetSource))
            seed.visibility = shown(c.monetSource == "accent")
            gradient.visibility = shown(c.mode == "gradient")
            glass.visibility = shown(c.mode == "glass")
            NtViews.select(dir, if (c.vertical) 0 else 1)
        }

        // See-through digits show the wallpaper behind them, blurred; blur only shows through see-through digits.
        // Liquid glass is see-through already, so the section goes in that mode.
        val seeThrough = NtViews.caption(ctx, "See-through")
        col.addView(seeThrough)
        val clear = slider(ctx, "Transparency", 0, 80, 1, "%", Keys.CLOCK_GLASS_CLEAR) { 100 - ColorPrefs.read(it).alpha }
        col.addView(clear)
        val blur = slider(ctx, "Blur", 0, 100, 1, "%", Keys.CLOCK_GLASS_BLUR) { ColorPrefs.read(it).blur }
        col.addView(blur)
        refreshers += {
            val c = ColorPrefs.read(draft.all)
            val frosted = c.mode != "glass"
            seeThrough.visibility = shown(frosted)
            clear.visibility = shown(frosted)
            blur.visibility = shown(frosted && c.alpha < 100)
        }
        col.addView(NtViews.caption(ctx, "Always-on display"))
        val aods = listOf("follow", "white")
        val aod = NtViews.options(ctx, listOf("Same colour", "White"), perRow = 2) { i -> put(Keys.CLOCK_COLOR_AOD to aods[i]) }
        col.addView(aod)
        refreshers += { NtViews.select(aod, aods.indexOf(ColorPrefs.read(draft.all).aod)) }
    }

    private fun font(ctx: Context, m: XposedInterface, col: LinearLayout) {
        val imported = runCatching { m.listRemoteFiles().filter { it.startsWith(FontImport.PREFIX) }.sorted().map(FontSpec::Imported) }.getOrDefault(emptyList())
        // ponytail: every phone font loads up front; a lazy list if the phone ships many more
        val specs = FontImport.BUNDLED + FontImport.nothing() + imported + FontImport.phone()
        val loader = fonts ?: FontLoader(m, ctx.applicationContext).also { fonts = it }
        val tiles = LinearLayout(ctx).apply {
            specs.forEachIndexed { i, spec ->
                addView(fontTile(ctx, spec, loader).apply { setOnClickListener { put(Keys.CLOCK_FONT to spec.encode()) } },
                    LinearLayout.LayoutParams(NtViews.dp(ctx, 96), NtViews.dp(ctx, 80)).apply { if (i > 0) marginStart = NtViews.dp(ctx, 8) })
            }
        }
        col.addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(tiles) }, gapAbove(ctx))
        refreshers += { NtViews.select(tiles, specs.indexOf(ClockStyle.read(draft.all).font)) }
        col.addView(slider(ctx, "Weight", 100, 900, 100, "", Keys.CLOCK_WEIGHT) { ClockStyle.read(it).weight }, gapAbove(ctx))
    }

    private fun fontTile(ctx: Context, spec: FontSpec, loader: FontLoader) = NtViews.tile(LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = NtViews.tileBackground(ctx)
        contentDescription = FontImport.label(spec)
        addView(TextView(ctx).apply {
            setTextAppearance(NtViews.id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
            text = "12"
            textSize = 26f
            typeface = loader.typeface(spec, 600)
        })
        addView(TextView(ctx).apply {
            setTextAppearance(NtViews.id(ctx, "ntRobotoTextAppearance", "style"))
            text = FontImport.label(spec)
            textSize = 11f
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            setPadding(NtViews.dp(ctx, 6), 0, NtViews.dp(ctx, 6), 0)
        })
    })

    private fun animation(ctx: Context, col: LinearLayout) {
        col.addView(NtViews.caption(ctx, "When the minute changes"))
        val anim = NtViews.options(ctx, ANIM_LABELS) { i ->
            put(Keys.CLOCK_ANIM to ANIMS[i])
            // A minute ahead and back, so the preview plays the animation.
            put(Keys.PREVIEW_SHIFT to 1)
            handler.postDelayed({ put(Keys.PREVIEW_SHIFT to 0) }, 1200)
        }
        col.addView(anim)
        refreshers += { NtViews.select(anim, ANIMS.indexOf(ClockStyle.read(draft.all).anim)) }
    }

    /** Always-on display: live black-screen preview, height & width, font weight, S-curve transition animation, and colour. */
    private fun aod(ctx: Context, col: LinearLayout) {
        col.addView(NtViews.caption(ctx, "Drag the clock in the preview or use the sliders below. The border shows the screen boundary."))
        col.addView(floatSlider(ctx, "Height", 30, 100, 5, "%",
            read = { ((ClockBox.read(it, Mode.AOD).scale.coerceIn(0.3f, 1f) * 100f) + 0.5f).toInt() },
            write = { pct ->
                val s = (pct / 100f).coerceIn(0.3f, 1f)
                val cur = ClockBox.read(draft.all, Mode.AOD)
                val dy = cur.dy.coerceIn(0f, maxOf(0f, 1f - s))
                put(Keys.layout(Keys.CLOCK_SCALE, Mode.AOD) to s, Keys.layout(Keys.CLOCK_DY, Mode.AOD) to dy)
            }))
        col.addView(floatSlider(ctx, "Width", 30, 100, 5, "%",
            read = { ((ClockBox.read(it, Mode.AOD).width.coerceIn(0.3f, 1f) * 100f) + 0.5f).toInt() },
            write = { pct ->
                val w = (pct / 100f).coerceIn(0.3f, 1f)
                val cur = ClockBox.read(draft.all, Mode.AOD)
                val maxDx = maxOf(0f, (1f - w) * 0.5f)
                val dx = cur.dx.coerceIn(-maxDx, maxDx)
                put(Keys.layout(Keys.CLOCK_WIDTH, Mode.AOD) to w, Keys.layout(Keys.CLOCK_DX, Mode.AOD) to dx)
            }))
        col.addView(NtViews.options(ctx, listOf("Reset size"), perRow = 1) { _ ->
            put(Keys.layout(Keys.CLOCK_DX, Mode.AOD) to 0f, Keys.layout(Keys.CLOCK_DY, Mode.AOD) to 0f,
                Keys.layout(Keys.CLOCK_SCALE, Mode.AOD) to ClockBox.AOD_DEFAULT_SCALE, Keys.layout(Keys.CLOCK_WIDTH, Mode.AOD) to 1f)
        }, gapAbove(ctx))
        col.addView(slider(ctx, "Font weight", 100, 900, 50, "", Keys.CLOCK_AOD_WEIGHT) { ClockStyle.read(it).aodWeight })
        col.addView(NtViews.caption(ctx, "Transition"))
        val anim = NtViews.options(ctx, AOD_ANIM_LABELS, perRow = 2) { i ->
            put(Keys.CLOCK_AOD_ANIM to AOD_ANIMS[i])
            EditorBox.replayAodTransition()
        }
        col.addView(anim)
        col.addView(NtViews.caption(ctx, "Colour"))
        val aods = listOf("follow", "white")
        val aodCol = NtViews.options(ctx, listOf("Same colour", "White"), perRow = 2) { i -> put(Keys.CLOCK_COLOR_AOD to aods[i]) }
        col.addView(aodCol)
        refreshers += {
            val all = draft.all
            NtViews.select(anim, AOD_ANIMS.indexOf(ClockStyle.read(all).aodAnim).coerceAtLeast(0))
            NtViews.select(aodCol, aods.indexOf(ColorPrefs.read(all).aod))
        }
    }

    /** The clock's size: set by dragging it in the preview, inside its mode's box. */
    private fun size(ctx: Context, col: LinearLayout) {
        val section = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        section.addView(NtViews.header(ctx, "Size"))
        section.addView(NtViews.caption(ctx, "Drag the clock in the preview: up or down for its height, sideways for its width, " +
            "or from a corner. The border shows the most room it can take."))
        section.addView(NtViews.options(ctx, listOf("Reset size"), perRow = 1) { _ ->
            val mode = EditorBox.frame()?.first ?: return@options
            put(Keys.layout(Keys.CLOCK_DX, mode) to 0f, Keys.layout(Keys.CLOCK_DY, mode) to 0f,
                Keys.layout(Keys.CLOCK_SCALE, mode) to 1f, Keys.layout(Keys.CLOCK_WIDTH, mode) to 1f)
        }, gapAbove(ctx))
        section.addView(NtViews.header(ctx, "Position"))
        section.addView(NtViews.caption(ctx, "Moves the clock in every clock size without resizing it. From the date starts where Nothing's clocks do."))
        section.addView(slider(ctx, "From the date", ClockBox.OFFSET_Y_MIN, ClockBox.OFFSET_MAX, 1, " dp", Keys.CLOCK_OFFSET_Y) { ClockBox.offset(it).y })
        section.addView(slider(ctx, "Left or right", -ClockBox.OFFSET_X_MAX, ClockBox.OFFSET_X_MAX, 1, " dp", Keys.CLOCK_OFFSET_X) { ClockBox.offset(it).x })
        section.addView(slider(ctx, "Widgets below the clock", 0, ClockBox.OFFSET_MAX, 1, " dp", Keys.CLOCK_WIDGET_GAP) { ClockBox.widgetGap(it) })
        section.addView(NtViews.options(ctx, listOf("Reset position"), perRow = 1) { _ ->
            put(Keys.CLOCK_OFFSET_Y to ClockBox.STOCK_TOP_DP, Keys.CLOCK_OFFSET_X to 0, Keys.CLOCK_WIDGET_GAP to ClockBox.WIDGET_GAP_DP)
        }, gapAbove(ctx))
        col.addView(section)
    }

    private fun depth(ctx: Context, col: LinearLayout) {
        // Warp is picked with the depth effect itself (DepthToggle adds it to Nothing's effects button).
        val off = NtViews.caption(ctx, "Warp bends the digits around the wallpaper's subject. Turn it on with the effects " +
            "button beside the wallpaper.")
        col.addView(off, gapAbove(ctx))
        val gap = slider(ctx, "Gap above the subject", 0, 48, 1, " dp", Keys.CLOCK_GAP) { ClockStyle.read(it).gapDp }
        col.addView(gap, gapAbove(ctx))
        refreshers += {
            val warping = ClockStyle.read(draft.all).warp
            off.visibility = shown(!warping)
            gap.visibility = shown(warping)
        }
    }

    private fun date(ctx: Context, col: LinearLayout) {
        val show = NtViews.switchRow(ctx, "Show date", "", true) { put(Keys.DATE_SHOW to it) }
        col.addView(show, gapAbove(ctx))
        val options = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL } // only matters with the date shown
        col.addView(options)
        options.addView(NtViews.caption(ctx, "Format"))
        val now = Date()
        val labels = DATE_PATTERNS.map { if (it.isEmpty()) "Stock" else SimpleDateFormat(it, Locale.getDefault()).format(now) } + "Custom…"
        val format = NtViews.options(ctx, labels, perRow = 2) { i ->
            if (i < DATE_PATTERNS.size) put(Keys.DATE_PATTERN to DATE_PATTERNS[i]) else customPattern(ctx)
        }
        options.addView(format)
        val caps = NtViews.switchRow(ctx, "All caps", "", false) { put(Keys.DATE_CAPS to it) }
        options.addView(caps, gapAbove(ctx))
        options.addView(NtViews.caption(ctx, "Font"))
        val fonts = listOf("stock", "clock")
        val font = NtViews.options(ctx, listOf("Stock", "Clock's"), perRow = 2) { i -> put(Keys.DATE_FONT to fonts[i]) }
        options.addView(font)
        options.addView(slider(ctx, "Size", 80, 160, 5, "%", Keys.DATE_SIZE) { DateStyle.read(it).sizePct })
        options.addView(NtViews.caption(ctx, "Colour"))
        val colours = listOf("stock", "clock", "custom")
        val colour = NtViews.options(ctx, listOf("Stock", "Clock's", "Custom")) { i -> put(Keys.DATE_COLOR_MODE to colours[i]) }
        options.addView(colour)
        val custom = colourRow(ctx, "Date colour", Keys.DATE_COLOR) { DateStyle.read(draft.all).color }
        options.addView(custom)
        refreshers += {
            val d = DateStyle.read(draft.all)
            NtViews.switchOf(show).isChecked = d.show
            options.visibility = shown(d.show)
            NtViews.select(format, DATE_PATTERNS.indexOf(d.pattern).takeIf { it >= 0 } ?: DATE_PATTERNS.size)
            NtViews.switchOf(caps).isChecked = d.caps
            NtViews.select(font, fonts.indexOf(d.font))
            NtViews.select(colour, colours.indexOf(d.colorMode))
            custom.visibility = shown(d.colorMode == "custom")
        }
    }

    private fun customPattern(ctx: Context) {
        val field = EditText(ctx).apply { setSingleLine(); setText(DateStyle.read(draft.all).pattern); hint = "EEE, d MMM" }
        val dialog = AlertDialog.Builder(ctx)
            .setTitle("Date pattern")
            .setView(LinearLayout(ctx).apply { setPadding(NtViews.dp(ctx, 24), 0, NtViews.dp(ctx, 24), 0); addView(field, LinearLayout.LayoutParams(-1, -2)) })
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        // Stays open on a pattern SimpleDateFormat rejects.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val p = field.text.toString()
            if (ClockPattern.isValid(p)) { put(Keys.DATE_PATTERN to p); dialog.dismiss() } else field.error = "Not a valid pattern"
        }
    }

    /** "[label]  [value][unit]" over a slider from [min] to [max] in [step]s, writing [key]. */
    private fun slider(ctx: Context, label: String, min: Int, max: Int, step: Int, unit: String, key: String, read: (Map<String, *>) -> Int): View =
        floatSlider(ctx, label, min, max, step, unit, read) { put(key to it) }

    private fun floatSlider(ctx: Context, label: String, min: Int, max: Int, step: Int, unit: String, read: (Map<String, *>) -> Int, write: (Int) -> Unit): View {
        val title = NtViews.caption(ctx, label)
        val bar = SeekBar(ctx).apply {
            this.max = (max - min) / step
            onUserChange { p -> write(min + p * step) }
        }
        val def = read(emptyMap<String, Any>())
        refreshers += {
            val v = read(draft.all)
            title.text = "$label  $v$unit  ($def$unit)"
            bar.progress = ((v - min) / step).coerceIn(0, (max - min) / step)
        }
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(bar, LinearLayout.LayoutParams(-1, NtViews.dp(ctx, 40)))
        }
    }

    /** A tile with [label] and the colour [read] gives; tapping it opens [ColourPicker] for [key]. */
    private fun colourRow(ctx: Context, label: String, key: String, read: (ColorPrefs) -> Int): View {
        val dot = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(NtViews.dp(ctx, 1), 0x33FFFFFF) }
        refreshers += { dot.setColor(read(ColorPrefs.read(draft.all))) }
        return row(ctx, label, View(ctx).apply { background = dot }, NtViews.dp(ctx, 28)) {
            ColourPicker.show(ctx, read(ColorPrefs.read(draft.all))) { put(key to it) }
        }
    }

    /** A tappable tile: [label], then [end] text. */
    private fun row(ctx: Context, label: String, end: String, onClick: () -> Unit) = row(ctx, label, TextView(ctx).apply {
        setTextAppearance(NtViews.id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
        text = end
        textSize = 20f
        gravity = Gravity.CENTER
    }, -2, onClick)

    /** A tappable tile: [label], then [end] at [endSize] square (-2: its own size). */
    private fun row(ctx: Context, label: String, end: View, endSize: Int, onClick: () -> Unit): View {
        val pad = NtViews.dp(ctx, 20)
        val row = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = NtViews.tileBackground(ctx)
            setPadding(pad, 0, pad, 0)
            addView(TextView(ctx).apply {
                setTextAppearance(NtViews.id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
                text = label
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(end, LinearLayout.LayoutParams(endSize, endSize))
            setOnClickListener { onClick() }
        }
        return LinearLayout(ctx).apply { addView(row, LinearLayout.LayoutParams(-1, NtViews.dp(ctx, 56))); setPadding(0, NtViews.dp(ctx, 8), 0, 0) }
    }

    private fun gapAbove(ctx: Context) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = NtViews.dp(ctx, 8) }

    private fun shown(b: Boolean) = if (b) View.VISIBLE else View.GONE
}
