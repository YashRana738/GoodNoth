package dev.ntweaks.hook.stock

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Space
import android.widget.TextView

/** Views for Nothing's editor built from its own layouts and styles, so they look like the rest of the sheet. */
object NtViews {
    private const val PKG = "com.nothing.wallpaper"
    private const val TILE = "nt_tile" // what [select] picks among

    private val ids = HashMap<String, Int>()

    // Asked every frame of a border redraw or AOD preview; getIdentifier is a slow lookup by name.
    fun id(ctx: Context, name: String, type: String = "id") = ids.getOrPut("$type/$name") { ctx.resources.getIdentifier(name, type, PKG) }

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    /** A section title, like Clock Style's. */
    fun header(ctx: Context, text: String) = TextView(ctx).apply {
        setTextAppearance(id(ctx, "NTClockEditTextAppearance", "style"))
        this.text = text
        setPadding(0, dp(ctx, 28), 0, dp(ctx, 12))
    }

    /** A line of secondary text, like the tips under Expand widget area. */
    fun caption(ctx: Context, text: String) = TextView(ctx).apply {
        setTextAppearance(id(ctx, "ntRobotoTextAppearance", "style"))
        setTextColor(ctx.getColor(id(ctx, "material_color_on_surface_variant", "color")))
        this.text = text
        setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 4))
    }

    /** A card with a title and a switch plus a line of tips below, like Expand widget area (`widget_list_head`). */
    fun switchRow(ctx: Context, title: String, tips: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LayoutInflater.from(ctx).inflate(id(ctx, "widget_list_head", "layout"), null, false)
        val card = row.findViewById<ViewGroup>(id(ctx, "card_view"))
        (card.getChildAt(0) as ViewGroup).getChildAt(0).let { (it as TextView).text = title }
        row.findViewById<TextView>(id(ctx, "expand_tips")).apply { text = tips; if (tips.isEmpty()) visibility = View.GONE }
        val switch = row.findViewById<CompoundButton>(id(ctx, "switch_view"))
        switch.isChecked = checked
        card.setOnClickListener { switch.toggle(); onChange(switch.isChecked) }
        return row
    }

    /** The switch inside a [switchRow], to follow changes made elsewhere. */
    fun switchOf(row: View): CompoundButton = row.findViewById(id(row.context, "switch_view"))

    /** Clock Size's filled tile, outlined in the accent while selected. */
    fun tileBackground(ctx: Context): Drawable = LayerDrawable(arrayOf(
        GradientDrawable().apply {
            cornerRadius = dp(ctx, 20).toFloat()
            setColor(ctx.getColor(id(ctx, "material_color_on_primary", "color")))
        },
        ctx.getDrawable(id(ctx, "bg_clock_edit_settings_item", "drawable")),
    ))

    /** Marks [v] as one of the choices [select] picks among. */
    fun tile(v: View) = v.apply { tag = TILE }

    /** Option buttons like Clock Size's, [perRow] to a row. */
    fun options(ctx: Context, labels: List<String>, perRow: Int = 3, onPick: (Int) -> Unit): LinearLayout {
        val gap = ctx.resources.getDimensionPixelSize(id(ctx, "nt_clock_choice_padding", "dimen"))
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            labels.chunked(perRow).forEachIndexed { r, chunk ->
                val row = LinearLayout(ctx)
                chunk.forEachIndexed { j, label ->
                    row.addView(tile(TextView(ctx).apply {
                        text = label
                        gravity = Gravity.CENTER
                        setTextAppearance(id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
                        // One line, shrunk to fit a long label ("Wednesday 28 October") rather than cut off.
                        maxLines = 1
                        setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
                        setAutoSizeTextTypeUniformWithConfiguration(dp(ctx, 11), textSize.toInt().coerceAtLeast(dp(ctx, 11) + 1), 1, android.util.TypedValue.COMPLEX_UNIT_PX)
                        background = tileBackground(ctx)
                        setOnClickListener { onPick(r * perRow + j) }
                    }), LinearLayout.LayoutParams(0, dp(ctx, 56), 1f).apply { if (j > 0) marginStart = gap })
                }
                repeat(perRow - chunk.size) { row.addView(Space(ctx), LinearLayout.LayoutParams(0, 0, 1f).apply { marginStart = gap }) }
                addView(row, LinearLayout.LayoutParams(-1, -2).apply { if (r > 0) topMargin = gap })
            }
        }
    }

    /** A colour circle (two colours: a gradient) ringed while selected. */
    fun swatch(ctx: Context, colors: List<Int>): View = tile(View(ctx).apply {
        fun oval(ring: Boolean) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (colors.size > 1) this.colors = colors.toIntArray() else setColor(colors[0])
            if (ring) setStroke(dp(ctx, 3), ctx.getColor(id(ctx, "system_on_surface", "color")))
            else setStroke(dp(ctx, 1), 0x33FFFFFF)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_selected), oval(true))
            addState(intArrayOf(), oval(false))
        }
    })

    /** Selects choice [index] among the [tile]s under [root], in layout order; -1 selects none. */
    fun select(root: View, index: Int) = tiles(root).forEachIndexed { i, v -> v.isSelected = i == index }

    private fun tiles(v: View): List<View> = if (v.tag == TILE) listOf(v)
        else (v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { tiles(g.getChildAt(it)) } }.orEmpty()

    /** Calls [f] with the progress the user drags to. */
    fun SeekBar.onUserChange(f: (Int) -> Unit) = setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) { if (user) f(p) }
        override fun onStartTrackingTouch(s: SeekBar) {}
        override fun onStopTrackingTouch(s: SeekBar) {}
    })
}
