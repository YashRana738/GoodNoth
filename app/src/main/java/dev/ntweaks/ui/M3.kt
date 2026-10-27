package dev.ntweaks.ui

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.R as MR
import dev.ntweaks.R

/** Material 3 Expressive pieces built in code: section headers, segmented row groups, connected choice buttons. */
object M3 {
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun color(v: View, attr: Int) = MaterialColors.getColor(v, attr)

    fun header(c: Context, text: CharSequence) = TextView(c).apply {
        this.text = text
        setTextAppearance(MR.style.TextAppearance_Material3_TitleSmall_Emphasized)
        setTextColor(color(this, androidx.appcompat.R.attr.colorPrimary))
        setPadding(dp(c, 20), dp(c, 24), dp(c, 20), dp(c, 8))
    }

    class Row(
        val icon: Int? = null,
        val title: CharSequence,
        val summary: CharSequence? = null,
        val trailing: View? = null,
        val onClick: (() -> Unit)? = null,
    )

    /** One segmented list: large corners at the group's ends, small ones between, 2 dp apart. */
    fun group(c: Context, rows: List<Row>): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        rows.forEachIndexed { i, row ->
            val layout = ListItemLayout(c)
            val card = ListItemCardView(c, null, MR.attr.listItemCardViewSegmentedStyle)
            card.addView(content(c, row))
            row.onClick?.let { click -> card.isClickable = true; card.setOnClickListener { click() } }
            layout.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            layout.updateAppearance(i, rows.size)
            addView(layout, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (i > 0) topMargin = dp(c, 2) })
        }
    }

    private fun content(c: Context, row: Row) = LinearLayout(c).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(c, 72)
        setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12))
        row.icon?.let { res ->
            addView(ImageView(c).apply {
                setImageResource(res)
                imageTintList = android.content.res.ColorStateList.valueOf(color(this, MR.attr.colorOnSecondaryContainer))
                val bg = color(this, MR.attr.colorSecondaryContainer)
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(bg)
                }
                val p = dp(c, 8)
                setPadding(p, p, p, p)
            }, LinearLayout.LayoutParams(dp(c, 40), dp(c, 40)).apply { marginEnd = dp(c, 16) })
        }
        addView(LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(c).apply {
                text = row.title
                setTextAppearance(MR.style.TextAppearance_Material3_BodyLarge)
                setTextColor(color(this, MR.attr.colorOnSurface))
            })
            row.summary?.let { s ->
                addView(TextView(c).apply {
                    text = s
                    setTextAppearance(MR.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(color(this, MR.attr.colorOnSurfaceVariant))
                })
            }
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.trailing?.let {
            val lp = (it.layoutParams as? LinearLayout.LayoutParams) ?: LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
            addView(it, lp.apply { marginStart = dp(c, 12) }) // keeps a size the caller set (e.g. a colour swatch)
        }
    }

    /** An Expressive connected button group, one choice always selected; [icons] optional. */
    fun choices(c: Context, labels: Array<String>, values: Array<String>, current: String, icons: List<Int>? = null, onPick: (String) -> Unit) =
        MaterialButtonToggleGroup(c).apply {
            isSingleSelection = true
            isSelectionRequired = true
            values.forEachIndexed { i, v ->
                val b = LayoutInflater.from(c).inflate(R.layout.m3_toggle_button, this, false) as MaterialButton
                b.id = View.generateViewId()
                b.text = labels[i]
                icons?.let { b.setIconResource(it[i]) }
                addView(b)
                if (v == current) check(b.id)
            }
            addOnButtonCheckedListener { _, id, checked -> if (checked) onPick(values[indexOfChild(findViewById(id))]) }
        }

    /** A titled control: emphasized label above it. */
    fun labelled(c: Context, title: CharSequence, control: View) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 4), dp(c, 12), dp(c, 4), dp(c, 4))
        addView(TextView(c).apply {
            text = title
            setTextAppearance(MR.style.TextAppearance_Material3_LabelLarge_Emphasized)
            setTextColor(color(this, MR.attr.colorOnSurfaceVariant))
            setPadding(dp(c, 4), 0, 0, dp(c, 8))
        })
        addView(control, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}
