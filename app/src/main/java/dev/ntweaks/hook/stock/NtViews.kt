package dev.ntweaks.hook.stock

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.TextView

/** Views for Nothing's editor built from its own layouts and styles, so they look like the rest of the sheet. */
object NtViews {
    private const val PKG = "com.nothing.wallpaper"

    fun id(ctx: Context, name: String, type: String = "id") = ctx.resources.getIdentifier(name, type, PKG)

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    /** A card with a title and a switch plus a line of tips below, like Expand widget area (`widget_list_head`). */
    fun switchRow(ctx: Context, title: String, tips: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LayoutInflater.from(ctx).inflate(id(ctx, "widget_list_head", "layout"), null, false)
        val card = row.findViewById<ViewGroup>(id(ctx, "card_view"))
        (card.getChildAt(0) as ViewGroup).getChildAt(0).let { (it as TextView).text = title }
        row.findViewById<TextView>(id(ctx, "expand_tips")).text = tips
        val switch = row.findViewById<CompoundButton>(id(ctx, "switch_view"))
        switch.isChecked = checked
        card.setOnClickListener { switch.toggle(); onChange(switch.isChecked) }
        return row
    }

    /** The switch inside a [switchRow], to follow changes made elsewhere. */
    fun switchOf(row: View): CompoundButton = row.findViewById(id(row.context, "switch_view"))

    /** A row of option buttons like Clock Size's: a filled tile each, the selected one outlined in the accent. */
    fun options(ctx: Context, labels: List<String>, onPick: (Int) -> Unit): LinearLayout {
        val gap = ctx.resources.getDimensionPixelSize(id(ctx, "nt_clock_choice_padding", "dimen"))
        return LinearLayout(ctx).apply {
            labels.forEachIndexed { i, label ->
                addView(TextView(ctx).apply {
                    text = label
                    gravity = Gravity.CENTER
                    setTextAppearance(id(ctx, "ntRobotoMediumTextAppearance.Primary", "style"))
                    background = LayerDrawable(arrayOf(
                        GradientDrawable().apply {
                            cornerRadius = dp(ctx, 20).toFloat()
                            setColor(ctx.getColor(id(ctx, "material_color_on_primary", "color")))
                        },
                        ctx.getDrawable(id(ctx, "bg_clock_edit_settings_item", "drawable")),
                    ))
                    setOnClickListener { onPick(i) }
                }, LinearLayout.LayoutParams(0, dp(ctx, 64), 1f).apply { if (i > 0) marginStart = gap })
            }
        }
    }

    /** Marks option [index] of an [options] row selected. */
    fun select(row: LinearLayout, index: Int) {
        for (i in 0 until row.childCount) row.getChildAt(i).isSelected = i == index
    }
}
