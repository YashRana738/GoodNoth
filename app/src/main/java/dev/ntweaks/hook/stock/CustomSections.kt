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
import dev.ntweaks.clock.ClockPattern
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
 * The custom clock's settings on its page, shared by every mode: Colour, Font and Effects ([build]'s style pane) and
 * Date (its settings pane). Each control writes [StockEditor.draft], which the preview follows; every control re-reads
 * the draft when it changes (discard included).
 */
object CustomSections {
    private val DATE_PATTERNS = listOf("", "EEEE d MMMM", "d MMM", "EEE d", "dd/MM", "EEEE")
    private val ANIMS = listOf("none", "slide", "fade", "roll", "blur")

    private val draft get() = StockEditor.draft
    private val refreshers = mutableListOf<() -> Unit>()
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshers.forEach { it() } }
    private val handler = Handler(Looper.getMainLooper())

    /** The style pane and the settings pane's Date section. */
    fun build(ctx: Context, m: XposedInterface): Pair<View, View> {
        refreshers.clear()
        draft.unregisterOnSharedPreferenceChangeListener(listener)
        draft.registerOnSharedPreferenceChangeListener(listener)
        fun column() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val style = column().apply { colour(ctx, this); font(ctx, m, this); effects(ctx, this) }
        val settings = column().apply { date(ctx, this) }
        refreshers.forEach { it() }
        return style to settings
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
        col.addView(NtViews.header(ctx, "Colour"))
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
        col.addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(circles) })
        refreshers += { NtViews.select(circles, presets.indexOfFirst { it.id == ColorPresets.selected(draft.all, presets) }) }

        col.addView(NtViews.caption(ctx, "Custom"))
        val modes = listOf("custom", "monet", "gradient", "glass")
        val custom = NtViews.options(ctx, listOf("Solid", "Monet", "Gradient", "Glass"), perRow = 4) { i -> put(Keys.CLOCK_COLOR_MODE to modes[i]) }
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

        refreshers += {
            val c = ColorPrefs.read(draft.all)
            NtViews.select(custom, modes.indexOf(c.mode))
            solid.visibility = shown(c.mode == "custom")
            monet.visibility = shown(c.mode == "monet")
            NtViews.select(source, sources.indexOf(c.monetSource))
            seed.visibility = shown(c.monetSource == "accent")
            gradient.visibility = shown(c.mode == "gradient")
            NtViews.select(dir, if (c.vertical) 0 else 1)
        }

        // Glass swaps Opacity for how see-through it is, and adds how blurred the wallpaper is.
        val opacity = slider(ctx, "Opacity", 0, 100, 1, "%", Keys.CLOCK_ALPHA) { ColorPrefs.read(it).alpha }
        val clear = slider(ctx, "Transparency", 0, 80, 1, "%", Keys.CLOCK_GLASS_CLEAR) { ColorPrefs.read(it).clear }
        val blur = slider(ctx, "Blur", 0, 100, 1, "%", Keys.CLOCK_GLASS_BLUR) { ColorPrefs.read(it).blur }
        listOf(opacity, clear, blur).forEach(col::addView)
        refreshers += {
            val glass = ColorPrefs.read(draft.all).mode == "glass"
            opacity.visibility = shown(!glass)
            clear.visibility = shown(glass)
            blur.visibility = shown(glass)
        }
        col.addView(NtViews.caption(ctx, "Always-on display"))
        val aods = listOf("follow", "white")
        val aod = NtViews.options(ctx, listOf("Same colour", "White"), perRow = 2) { i -> put(Keys.CLOCK_COLOR_AOD to aods[i]) }
        col.addView(aod)
        refreshers += { NtViews.select(aod, aods.indexOf(ColorPrefs.read(draft.all).aod)) }
    }

    private fun font(ctx: Context, m: XposedInterface, col: LinearLayout) {
        col.addView(NtViews.header(ctx, "Font"))
        col.addView(slider(ctx, "Weight", 100, 900, 100, "", Keys.CLOCK_WEIGHT) { ClockStyle.read(it).weight })
        val imported = runCatching { m.listRemoteFiles().filter { it.startsWith(FontImport.PREFIX) }.sorted().map(FontSpec::Imported) }.getOrDefault(emptyList())
        // ponytail: every phone font loads up front; a lazy list if the phone ships many more
        val specs = FontImport.BUNDLED + FontImport.nothing() + imported + FontImport.phone()
        val loader = FontLoader(m, ctx)
        val tiles = LinearLayout(ctx).apply {
            specs.forEachIndexed { i, spec ->
                addView(fontTile(ctx, spec, loader).apply { setOnClickListener { put(Keys.CLOCK_FONT to spec.encode()) } },
                    LinearLayout.LayoutParams(NtViews.dp(ctx, 96), NtViews.dp(ctx, 80)).apply { if (i > 0) marginStart = NtViews.dp(ctx, 8) })
            }
        }
        col.addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(tiles) }, gapAbove(ctx))
        refreshers += { NtViews.select(tiles, specs.indexOf(ClockStyle.read(draft.all).font)) }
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

    private fun effects(ctx: Context, col: LinearLayout) {
        col.addView(NtViews.header(ctx, "Effects"))
        col.addView(NtViews.caption(ctx, "Digit animation"))
        val anim = NtViews.options(ctx, listOf("None", "Slide", "Fade", "Roll", "Blur")) { i ->
            put(Keys.CLOCK_ANIM to ANIMS[i])
            // A minute ahead and back, so the preview plays the animation.
            put(Keys.PREVIEW_SHIFT to 1)
            handler.postDelayed({ put(Keys.PREVIEW_SHIFT to 0) }, 1200)
        }
        col.addView(anim)
        refreshers += { NtViews.select(anim, ANIMS.indexOf(ClockStyle.read(draft.all).anim)) }
        col.addView(slider(ctx, "Gap", 0, 48, 1, " dp", Keys.CLOCK_GAP) { ClockStyle.read(it).gapDp })
        val warp = NtViews.switchRow(ctx, "Warp", "Bends the digits around the wallpaper's subject.", true) { put(Keys.CLOCK_WARP to it) }
        col.addView(warp, gapAbove(ctx))
        refreshers += { NtViews.switchOf(warp).isChecked = ClockStyle.read(draft.all).warp }
    }

    private fun date(ctx: Context, col: LinearLayout) {
        col.addView(NtViews.header(ctx, "Date"))
        val show = NtViews.switchRow(ctx, "Show date", "", true) { put(Keys.DATE_SHOW to it) }
        col.addView(show)
        col.addView(NtViews.caption(ctx, "Format"))
        val now = Date()
        val labels = DATE_PATTERNS.map { if (it.isEmpty()) "Stock" else SimpleDateFormat(it, Locale.getDefault()).format(now) } + "Custom…"
        val format = NtViews.options(ctx, labels, perRow = 2) { i ->
            if (i < DATE_PATTERNS.size) put(Keys.DATE_PATTERN to DATE_PATTERNS[i]) else customPattern(ctx)
        }
        col.addView(format)
        val caps = NtViews.switchRow(ctx, "All caps", "", false) { put(Keys.DATE_CAPS to it) }
        col.addView(caps, gapAbove(ctx))
        col.addView(NtViews.caption(ctx, "Font"))
        val fonts = listOf("stock", "clock")
        val font = NtViews.options(ctx, listOf("Stock", "Clock's"), perRow = 2) { i -> put(Keys.DATE_FONT to fonts[i]) }
        col.addView(font)
        col.addView(slider(ctx, "Size", 80, 160, 5, "%", Keys.DATE_SIZE) { DateStyle.read(it).sizePct })
        col.addView(NtViews.caption(ctx, "Colour"))
        val colours = listOf("stock", "clock", "custom")
        val colour = NtViews.options(ctx, listOf("Stock", "Clock's", "Custom")) { i -> put(Keys.DATE_COLOR_MODE to colours[i]) }
        col.addView(colour)
        val custom = colourRow(ctx, "Date colour", Keys.DATE_COLOR) { DateStyle.read(draft.all).color }
        col.addView(custom)
        refreshers += {
            val d = DateStyle.read(draft.all)
            NtViews.switchOf(show).isChecked = d.show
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
    private fun slider(ctx: Context, label: String, min: Int, max: Int, step: Int, unit: String, key: String, read: (Map<String, *>) -> Int): View {
        val title = NtViews.caption(ctx, label)
        val bar = SeekBar(ctx).apply {
            this.max = (max - min) / step
            onUserChange { p -> put(key to min + p * step) }
        }
        refreshers += {
            val v = read(draft.all)
            title.text = "$label  $v$unit"
            bar.progress = (v - min) / step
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
        val pad = NtViews.dp(ctx, 20)
        val row = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = NtViews.tileBackground(ctx)
            setPadding(pad, 0, pad, 0)
            addView(TextView(ctx).apply {
                setTextAppearance(NtViews.id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
                text = label
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(View(ctx).apply { background = dot }, LinearLayout.LayoutParams(NtViews.dp(ctx, 28), NtViews.dp(ctx, 28)))
            setOnClickListener { ColourPicker.show(ctx, read(ColorPrefs.read(draft.all))) { put(key to it) } }
        }
        refreshers += { dot.setColor(read(ColorPrefs.read(draft.all))) }
        return LinearLayout(ctx).apply { addView(row, LinearLayout.LayoutParams(-1, NtViews.dp(ctx, 56))); setPadding(0, NtViews.dp(ctx, 8), 0, 0) }
    }

    private fun gapAbove(ctx: Context) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = NtViews.dp(ctx, 8) }

    private fun shown(b: Boolean) = if (b) View.VISIBLE else View.GONE
}
