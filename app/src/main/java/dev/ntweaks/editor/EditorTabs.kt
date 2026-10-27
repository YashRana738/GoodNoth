package dev.ntweaks.editor

import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.ui.ColorDialog

/** FACE · FONT · COLOUR · STYLE, Nothing OS style. Every control writes to [draft]; [onChange] redraws the preview. */
class EditorTabs(
    private val a: LockEditorActivity,
    private val draft: DraftPrefs,
    private val applied: String?,
    private val onChange: () -> Unit,
    private val importFont: () -> Unit,
) {
    private val dp = a.resources.displayMetrics.density
    private val ndot = runCatching { Typeface.createFromFile("/system/fonts/Ndot-57.otf") }.getOrNull()
    private val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val fg = if (night) WHITE else BLACK
    private val bg = if (night) BLACK else WHITE
    private val tabs = LinearLayout(a)
    private val content = FrameLayout(a)
    private var tab = 0
    private var face: String? = null
    private var faceRow: View? = null // built once: every card is a real clock
    private val faceBoxes = HashMap<String, GradientDrawable>()
    private val samples = HashMap<FontSpec, Typeface?>()

    val view = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        addView(tabs)
        addView(dots(), LinearLayout.LayoutParams(MATCH_PARENT, px(6)))
        addView(content, LinearLayout.LayoutParams(MATCH_PARENT, px(240)))
    }

    init {
        TABS.forEachIndexed { i, label ->
            tabs.addView(TextView(a).apply {
                text = label
                typeface = ndot
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(0, px(12), 0, px(8))
                compoundDrawablePadding = px(6)
                setOnClickListener { select(i) }
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
    }

    /** The preview now shows face [id]: FONT and STYLE only apply to NTweaks' own faces. */
    fun onFace(id: String) {
        face = id
        val custom = id in FaceList.CUSTOM
        tabs.getChildAt(1).visibility = if (custom) View.VISIBLE else View.GONE
        tabs.getChildAt(3).visibility = if (custom) View.VISIBLE else View.GONE
        faceBoxes.forEach { (fid, box) -> box.setStroke(px(2), if (fid == id) RED else 0) }
        select(if (!custom && (tab == 1 || tab == 3)) 0 else tab)
    }

    fun refresh() = select(tab)

    private fun select(i: Int) {
        tab = i
        for (t in 0 until tabs.childCount) (tabs.getChildAt(t) as TextView).apply {
            setTextColor(if (t == i) fg else fg and 0x80FFFFFF.toInt())
            val line = if (t == i) GradientDrawable().apply { setColor(RED); setSize(px(20), px(2)) } else null
            setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, line)
        }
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

    // ---- FACE ---------------------------------------------------------------------------------------------------

    private fun faces(): View {
        val row = LinearLayout(a).apply { setPadding(px(12), px(12), px(12), 0) }
        FaceList.NAMES.forEach { (id, name) ->
            val box = GradientDrawable().apply { cornerRadius = px(20).toFloat(); setColor(fg and 0x1AFFFFFF); setStroke(px(2), if (id == face) RED else 0) }
            faceBoxes[id] = box
            val frame = ClockHost.create(id)?.let { clock ->
                clock.id = View.NO_ID // keep the editor's size and position hooks off the mini clocks
                ClockHost.setDark(clock, night)
                MiniClock(clock)
            } ?: TextView(a).apply { text = name; typeface = ndot; gravity = Gravity.CENTER; setTextColor(fg); textSize = 12f }
            frame.background = box
            frame.clipToOutline = true
            val label = TextView(a).apply {
                text = name
                textSize = 11f
                setTextColor(fg)
                gravity = Gravity.CENTER
                maxLines = 1
                if (id == applied) setCompoundDrawablesRelativeWithIntrinsicBounds(dot(), null, null, null)
                compoundDrawablePadding = px(4)
            }
            row.addView(LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(frame, LinearLayout.LayoutParams(px(96), px(120)))
                addView(label, LinearLayout.LayoutParams(px(104), WRAP_CONTENT).apply { topMargin = px(6) })
                setOnClickListener { a.show(id) }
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
            val s = minOf(width * 0.9f / fullW, height * 0.9f / ch)
            clock.pivotX = 0f
            clock.pivotY = 0f
            clock.scaleX = s
            clock.scaleY = s
            clock.translationX = (width - fullW * s) / 2
            clock.translationY = (height - ch * s) / 2
        }
    }

    // ---- FONT ---------------------------------------------------------------------------------------------------

    private fun fonts(): View {
        val st = current()
        val specs = FontImport.BUNDLED + FontImport.imported() + FontImport.phone()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        col.addView(slider(a.getString(R.string.font_weight), 100, 900, 50, st.weight, "") { v -> write { putInt(Keys.CLOCK_WEIGHT, v) } })
        val list = ListView(a).apply { divider = null }
        list.adapter = object : BaseAdapter() {
            override fun getCount() = specs.size + 1
            override fun getItem(p: Int) = specs.getOrNull(p)
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, convert: View?, parent: ViewGroup): View {
                val spec = specs.getOrNull(p)
                val row = (convert as? LinearLayout) ?: LinearLayout(a).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(px(20), px(10), px(20), px(10))
                    addView(TextView(a).apply { textSize = 15f }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                    addView(TextView(a).apply { textSize = 22f })
                }
                val name = row.getChildAt(0) as TextView
                val sample = row.getChildAt(1) as TextView
                val selected = spec == st.font
                name.text = if (spec == null) a.getString(R.string.import_font) else FontImport.label(spec)
                name.setTextColor(if (selected) RED else fg)
                sample.text = if (spec == null) "+" else "12:45"
                sample.setTextColor(fg)
                sample.typeface = spec?.let { samples.getOrPut(it) { FontImport.typeface(a, it) } }
                return row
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

    // ---- COLOUR -------------------------------------------------------------------------------------------------

    private fun colourTab(): View = column(
        choice(R.string.clock_color_mode, R.array.color_mode_names, R.array.color_mode_values, draft.getString(Keys.CLOCK_COLOR_MODE, "default")!!) {
            write { putString(Keys.CLOCK_COLOR_MODE, it) }
        },
        row(R.string.clock_color, "#%06X".format(draft.getInt(Keys.CLOCK_COLOR, -1) and 0xFFFFFF)) {
            ColorDialog.show(a, draft.getInt(Keys.CLOCK_COLOR, -1)) { c ->
                write { putInt(Keys.CLOCK_COLOR, c); putString(Keys.CLOCK_COLOR_MODE, "custom") }
                refresh()
            }
        },
        slider(a.getString(R.string.clock_alpha), 0, 100, 5, draft.getInt(Keys.CLOCK_ALPHA, 100), "%") { v -> write { putInt(Keys.CLOCK_ALPHA, v) } },
        choice(R.string.clock_color_aod, R.array.aod_names, R.array.aod_values, draft.getString(Keys.CLOCK_COLOR_AOD, "white")!!) {
            write { putString(Keys.CLOCK_COLOR_AOD, it) }
        },
    )

    // ---- STYLE --------------------------------------------------------------------------------------------------

    private fun styleTab(): View {
        val st = current()
        return column(
            LinearLayout(a).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(px(20), px(12), px(20), px(4))
                addView(title(R.string.warp), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                addView(Switch(a).apply { isChecked = st.warp; setOnCheckedChangeListener { _, on -> write { putBoolean(Keys.CLOCK_WARP, on) } } })
            },
            slider(a.getString(R.string.gap), 0, 48, 1, st.gapDp, " dp") { v -> write { putInt(Keys.CLOCK_GAP, v) } },
            choice(R.string.digit_anim, R.array.anim_names, R.array.anim_values, st.anim) { write { putString(Keys.CLOCK_ANIM, it) } },
            choice(R.string.hide_widgets, R.array.widgets_names, R.array.widgets_values, st.hideWidgets) { write { putString(Keys.HIDE_WIDGETS, it) } },
        )
    }

    // ---- building blocks ----------------------------------------------------------------------------------------

    private fun px(v: Int) = (v * dp).toInt()

    private fun scroll(v: View) = ScrollView(a).apply { addView(v) }

    private fun column(vararg rows: View) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        rows.forEachIndexed { i, r ->
            if (i > 0) addView(dots(), LinearLayout.LayoutParams(MATCH_PARENT, px(6)).apply { marginStart = px(20); marginEnd = px(20) })
            addView(r)
        }
    }

    private fun title(res: Int) = TextView(a).apply { setText(res); textSize = 15f; setTextColor(fg) }

    /** Segmented choice: monochrome pills, the selected one filled. */
    private fun choice(titleRes: Int, namesRes: Int, valuesRes: Int, current: String, onPick: (String) -> Unit): View {
        val names = a.resources.getStringArray(namesRes)
        val values = a.resources.getStringArray(valuesRes)
        val pills = LinearLayout(a)
        values.forEachIndexed { i, v ->
            val sel = v == current
            pills.addView(TextView(a).apply {
                text = names[i]
                textSize = 13f
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(px(8), px(8), px(8), px(8))
                setTextColor(if (sel) bg else fg)
                background = GradientDrawable().apply { cornerRadius = px(20).toFloat(); setColor(if (sel) fg else 0); setStroke(px(1), fg and 0x55FFFFFF) }
                setOnClickListener { onPick(v); refresh() }
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = if (i < values.size - 1) px(6) else 0 })
        }
        return LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(12), px(20), px(12))
            addView(title(titleRes))
            addView(pills, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = px(8) })
        }
    }

    private fun row(titleRes: Int, value: String, onClick: () -> Unit) = LinearLayout(a).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(px(20), px(14), px(20), px(14))
        addView(title(titleRes), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        addView(TextView(a).apply { text = value; textSize = 15f; setTextColor(fg) })
        setOnClickListener { onClick() }
    }

    private fun slider(title: String, min: Int, max: Int, step: Int, current: Int, unit: String, onSet: (Int) -> Unit): View {
        val label = TextView(a).apply { textSize = 15f; setTextColor(fg); text = "$title  $current$unit" }
        val bar = SeekBar(a).apply {
            this.max = (max - min) / step
            progress = (current - min) / step
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    if (!user) return
                    val v = min + p * step
                    label.text = "$title  $v$unit"
                    onSet(v)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }
        return LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20), px(12), px(20), px(8))
            addView(label)
            addView(bar)
        }
    }

    /** Nothing's dotted divider. */
    private fun dots() = object : View(a) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg and 0x55FFFFFF
            strokeWidth = 2 * dp
            strokeCap = Paint.Cap.ROUND
            pathEffect = DashPathEffect(floatArrayOf(0f, 6 * dp), 0f)
        }
        override fun onDraw(c: Canvas) = c.drawLine(dp, height / 2f, width - dp, height / 2f, paint)
    }

    private fun dot() = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(RED); setSize(px(6), px(6)) }

    private companion object {
        const val RED = 0xFFD71921.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
        val TABS = listOf("FACE", "FONT", "COLOUR", "STYLE")
    }
}
