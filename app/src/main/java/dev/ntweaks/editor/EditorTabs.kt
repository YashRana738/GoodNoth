package dev.ntweaks.editor

import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.slider.Slider
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.ui.ColorDialog
import dev.ntweaks.ui.M3
import com.google.android.material.R as MR

/** Face · Font · Colour · Style, Material 3 Expressive. Every control writes to [draft]; [onChange] redraws the preview. */
class EditorTabs(
    private val a: LockEditorActivity,
    private val draft: DraftPrefs,
    private val applied: String?,
    private val onChange: () -> Unit,
    private val importFont: () -> Unit,
) {
    private val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val content = FrameLayout(a)
    private var tab = 0
    private var face: String? = null
    private var faceRow: View? = null // built once: every card is a real clock
    private val faceCards = HashMap<String, MaterialCardView>()
    private val samples = HashMap<FontSpec, Typeface?>()
    private val tabs = M3.choices(a, a.resources.getStringArray(R.array.editor_tabs), TAB_IDS, TAB_IDS[0]) { select(TAB_IDS.indexOf(it)) }

    /** The panel: a large-cornered sheet with the tab group on top. */
    val view = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        val surface = M3.color(this, MR.attr.colorSurfaceContainerHigh)
        background = MaterialShapeDrawable(ShapeAppearanceModel.builder().setTopLeftCornerSize(px(28f)).setTopRightCornerSize(px(28f)).build()).apply {
            fillColor = ColorStateList.valueOf(surface)
        }
        setPadding(px(16), px(16), px(16), 0)
        addView(tabs, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        addView(content, LinearLayout.LayoutParams(MATCH_PARENT, px(300)))
    }

    /** The preview now shows face [id]: Font and Style only apply to NTweaks' own faces. */
    fun onFace(id: String) {
        face = id
        val custom = id in FaceList.CUSTOM
        tabs.getChildAt(1).visibility = if (custom && id != FaceList.DOT) View.VISIBLE else View.GONE // Dot keeps Ndot
        tabs.getChildAt(3).visibility = if (custom) View.VISIBLE else View.GONE
        faceCards.forEach { (fid, card) -> card.isChecked = fid == id }
        val shown = tabs.getChildAt(tab).visibility == View.VISIBLE
        if (!shown) tabs.check(tabs.getChildAt(0).id) else select(tab)
    }

    fun refresh() = select(tab)

    private fun select(i: Int) {
        tab = i
        content.removeAllViews()
        content.addView(when (i) {
            0 -> faceRow ?: faces().also { faceRow = it }
            1 -> fonts()
            2 -> scroll(colourTab())
            else -> scroll(styleTab())
        }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        draft.edit().apply(block).apply()
        onChange()
    }

    private fun current() = ClockStyle.read(draft.all, face)

    // ---- Face ---------------------------------------------------------------------------------------------------

    private fun faces(): View {
        val row = LinearLayout(a).apply { setPadding(0, px(16), 0, 0) }
        FaceList.NAMES.forEach { (id, name) ->
            val inner = ClockHost.create(id)?.let { clock ->
                clock.id = View.NO_ID // keep the editor's size and position hooks off the mini clocks
                ClockHost.setDark(clock, night)
                MiniClock(clock)
            } ?: TextView(a).apply {
                text = name
                gravity = Gravity.CENTER
                setTextAppearance(MR.style.TextAppearance_Material3_TitleMedium_Emphasized)
            }
            val card = MaterialCardView(a, null, MR.attr.materialCardViewFilledStyle).apply {
                radius = px(24f)
                isCheckable = true
                checkedIcon = null
                strokeWidth = px(3)
                setStrokeColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(M3.color(this, androidx.appcompat.R.attr.colorPrimary), 0)))
                setCardBackgroundColor(M3.color(this, MR.attr.colorSurfaceContainerHighest))
                isChecked = id == face
                addView(inner, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                setOnClickListener { a.show(id) }
            }
            faceCards[id] = card
            row.addView(LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(card, LinearLayout.LayoutParams(px(104), px(132)))
                addView(TextView(a).apply {
                    text = name
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setTextAppearance(MR.style.TextAppearance_Material3_LabelLarge)
                }, LinearLayout.LayoutParams(px(112), WRAP_CONTENT).apply { topMargin = px(8) })
                if (id == applied) addView(TextView(a).apply {
                    setText(R.string.current)
                    gravity = Gravity.CENTER
                    setTextAppearance(MR.style.TextAppearance_Material3_LabelSmall_Emphasized)
                    setTextColor(M3.color(this, androidx.appcompat.R.attr.colorPrimary))
                })
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = px(8) })
        }
        return HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    /** A full-width clock laid out at its real size and scaled down into the card. */
    private inner class MiniClock(private val clock: View) : FrameLayout(a) {
        private val fullW = a.resources.displayMetrics.widthPixels

        init { addView(clock) }

        override fun onMeasure(w: Int, h: Int) {
            clock.measure(MeasureSpec.makeMeasureSpec(fullW, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h))
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val ch = clock.measuredHeight.coerceAtLeast(1)
            clock.layout(0, 0, fullW, ch)
            val s = minOf(width * 0.85f / fullW, height * 0.85f / ch)
            clock.pivotX = 0f
            clock.pivotY = 0f
            clock.scaleX = s
            clock.scaleY = s
            clock.translationX = (width - fullW * s) / 2
            clock.translationY = (height - ch * s) / 2
        }
    }

    // ---- Font ---------------------------------------------------------------------------------------------------

    private fun fonts(): View {
        val st = current()
        val specs = FontImport.BUNDLED + FontImport.imported() + FontImport.phone()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        col.addView(M3.labelled(a, a.getString(R.string.font_weight), slider(100f, 900f, 50f, st.weight.toFloat()) { write { putInt(Keys.CLOCK_WEIGHT, it.toInt()) } }))
        val list = ListView(a).apply {
            divider = ColorDrawable(0)
            dividerHeight = px(2)
            selector = ColorDrawable(0)
            setPadding(0, px(8), 0, px(16))
            clipToPadding = false
        }
        list.adapter = object : BaseAdapter() {
            override fun getCount() = specs.size + 1
            override fun getItem(p: Int) = specs.getOrNull(p)
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup): View {
                val layout = (convert as? ListItemLayout) ?: fontRow()
                val card = layout.getChildAt(0) as ListItemCardView
                val row = card.getChildAt(0) as LinearLayout
                val icon = row.getChildAt(0) as ImageView
                val name = row.getChildAt(1) as TextView
                val sample = row.getChildAt(2) as TextView
                val spec = specs.getOrNull(p)
                val selected = spec == st.font
                card.isChecked = selected
                icon.visibility = if (spec == null || selected) View.VISIBLE else View.GONE
                icon.setImageResource(if (spec == null) R.drawable.ic_add else R.drawable.ic_check)
                name.text = if (spec == null) a.getString(R.string.import_font) else FontImport.label(spec)
                sample.text = if (spec == null) "" else "12:45"
                sample.typeface = spec?.let { samples.getOrPut(it) { FontImport.typeface(a, it) } }
                layout.updateAppearance(p, count)
                return layout
            }
        }
        list.setOnItemClickListener { _, _, p, _ ->
            val spec = specs.getOrNull(p) ?: return@setOnItemClickListener importFont()
            write { putString(Keys.CLOCK_FONT, spec.encode()) }
            refresh()
        }
        col.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        return col
    }

    private fun fontRow() = ListItemLayout(a).apply {
        val card = ListItemCardView(a, null, MR.attr.listItemCardViewSegmentedStyle).apply { isCheckable = true; isClickable = false; isFocusable = false }
        card.addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(64)
            setPadding(px(16), px(8), px(20), px(8))
            addView(ImageView(a).apply { imageTintList = ColorStateList.valueOf(M3.color(this, androidx.appcompat.R.attr.colorPrimary)) },
                LinearLayout.LayoutParams(px(24), px(24)).apply { marginEnd = px(12) })
            addView(TextView(a).apply { setTextAppearance(MR.style.TextAppearance_Material3_BodyLarge) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(TextView(a).apply { textSize = 24f; setTextColor(M3.color(this, MR.attr.colorOnSurface)) })
        })
        addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    // ---- Colour -------------------------------------------------------------------------------------------------

    private fun colourTab(): View = column(
        M3.labelled(a, a.getString(R.string.clock_color_mode), M3.choices(a, a.resources.getStringArray(R.array.color_mode_names),
            a.resources.getStringArray(R.array.color_mode_values), draft.getString(Keys.CLOCK_COLOR_MODE, "default")!!) {
            write { putString(Keys.CLOCK_COLOR_MODE, it) }
        }),
        M3.group(a, listOf(M3.Row(R.drawable.ic_palette, a.getString(R.string.clock_color), "#%06X".format(draft.getInt(Keys.CLOCK_COLOR, -1) and 0xFFFFFF),
            swatch(draft.getInt(Keys.CLOCK_COLOR, -1))) {
            ColorDialog.show(a, draft.getInt(Keys.CLOCK_COLOR, -1)) { c ->
                write { putInt(Keys.CLOCK_COLOR, c); putString(Keys.CLOCK_COLOR_MODE, "custom") }
                refresh()
            }
        })).apply { setPadding(0, px(12), 0, 0) },
        M3.labelled(a, a.getString(R.string.clock_alpha), slider(0f, 100f, 5f, draft.getInt(Keys.CLOCK_ALPHA, 100).toFloat()) { write { putInt(Keys.CLOCK_ALPHA, it.toInt()) } }),
        M3.labelled(a, a.getString(R.string.clock_color_aod), M3.choices(a, a.resources.getStringArray(R.array.aod_names),
            a.resources.getStringArray(R.array.aod_values), draft.getString(Keys.CLOCK_COLOR_AOD, "white")!!) {
            write { putString(Keys.CLOCK_COLOR_AOD, it) }
        }),
    )

    private fun swatch(color: Int) = View(a).apply {
        background = MaterialShapeDrawable(ShapeAppearanceModel.builder().setAllCornerSizes(px(12f)).build()).apply {
            fillColor = ColorStateList.valueOf(color or 0xFF000000.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(px(36), px(36))
    }

    // ---- Style --------------------------------------------------------------------------------------------------

    private fun styleTab(): View {
        val st = current()
        val warp = MaterialSwitch(a).apply { isChecked = st.warp; setOnCheckedChangeListener { _, on -> write { putBoolean(Keys.CLOCK_WARP, on) } } }
        return column(
            M3.group(a, listOf(M3.Row(R.drawable.ic_tune, a.getString(R.string.warp), a.getString(R.string.warp_summary), warp) { warp.toggle() }))
                .apply { setPadding(0, px(16), 0, 0) },
            M3.labelled(a, a.getString(R.string.gap), slider(0f, 48f, 1f, st.gapDp.toFloat(), " dp") { write { putInt(Keys.CLOCK_GAP, it.toInt()) } }),
            M3.labelled(a, a.getString(R.string.digit_anim), M3.choices(a, a.resources.getStringArray(R.array.anim_names),
                a.resources.getStringArray(R.array.anim_values), st.anim) { write { putString(Keys.CLOCK_ANIM, it) } }),
            M3.labelled(a, a.getString(R.string.hide_widgets), M3.choices(a, a.resources.getStringArray(R.array.widgets_names),
                a.resources.getStringArray(R.array.widgets_values), st.hideWidgets) { write { putString(Keys.HIDE_WIDGETS, it) } }),
        )
    }

    // ---- building blocks ----------------------------------------------------------------------------------------

    private fun px(v: Int) = M3.dp(a, v)
    private fun px(v: Float) = v * a.resources.displayMetrics.density

    private fun scroll(v: View) = ScrollView(a).apply { addView(v); isVerticalScrollBarEnabled = false }

    private fun column(vararg rows: View) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, px(24))
        rows.forEach { addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
    }

    /** An Expressive slider; writes on every move, the value label shows while dragging. */
    private fun slider(from: Float, to: Float, step: Float, value: Float, unit: String = "", onSet: (Float) -> Unit) = Slider(a).apply {
        valueFrom = from
        valueTo = to
        stepSize = step
        this.value = value.coerceIn(from, to)
        setLabelFormatter { "${it.toInt()}$unit" }
        isTickVisible = (to - from) / step <= 12 // stop dots only where they're countable
        addOnChangeListener { _, v, fromUser -> if (fromUser) onSet(v) }
    }

    private companion object {
        val TAB_IDS = arrayOf("face", "font", "colour", "style")
    }
}
