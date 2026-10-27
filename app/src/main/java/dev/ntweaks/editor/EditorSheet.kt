package dev.ntweaks.editor

import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.slider.Slider
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import androidx.core.widget.doAfterTextChanged
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.clock.ClockPattern
import dev.ntweaks.clock.ClockStyle
import dev.ntweaks.clock.ColorPresets
import dev.ntweaks.clock.FaceList
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.ui.ColorDialog
import dev.ntweaks.ui.M3
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.android.material.R as MR

/**
 * The editor's one bottom sheet, Material 3 Expressive. It shows only what was tapped: the clock gets Face · Colour ·
 * Font · Effects tabs, everything else one titled page. Every control writes to [draft] and calls [refresh]; the
 * preview above stays visible.
 */
class EditorSheet(
    private val a: LockEditorActivity,
    private val draft: DraftPrefs,
    private val applied: () -> String?,
    private val face: () -> String?,
    private val dark: () -> Boolean,
    private val refresh: () -> Unit,
    private val pickFont: () -> Unit,
) {
    private val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private var dialog: BottomSheetDialog? = null
    private val tabs = TabLayout(a)
    private val title = TextView(a).apply {
        setTextAppearance(MR.style.TextAppearance_Material3_TitleLarge)
        setPadding(M3.dp(a, 24), 0, M3.dp(a, 24), 0)
    }
    private val content = FrameLayout(a)
    private var shown = emptyList<String>()
    private var tab = "colour" // the clock tab last used
    private var page = "colour"
    private var faceRow: View? = null // built once: every card is a real clock
    private val faceCards = HashMap<String, MaterialCardView>()
    private val samples = HashMap<FontSpec, Typeface?>()
    private val endPreview = Runnable { write { putInt(Keys.PREVIEW_SHIFT, 0) } }

    init {
        tabs.tabMode = TabLayout.MODE_SCROLLABLE
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: TabLayout.Tab) { show(shown[t.position]) }
            override fun onTabUnselected(t: TabLayout.Tab) = Unit
            override fun onTabReselected(t: TabLayout.Tab) = show(shown[t.position])
        })
    }

    private var slot = "bottom_start"

    /** Opens what was tapped: "clock" (on its last tab), one of [PAGES], or shortcuts for [slot]. */
    fun open(what: String, slot: String? = null) {
        page = if (what == "clock") tab else what
        slot?.let { this.slot = it }
        val d = dialog ?: build().also { dialog = it }
        syncTabs()
        if (!d.isShowing) d.show()
    }

    /** The face on screen changed: the Font and Effects tabs only exist where they do something. */
    fun onFace(id: String) {
        faceCards.forEach { (fid, card) -> card.isChecked = fid == id }
        if (dialog?.isShowing == true) syncTabs()
    }

    private fun build() = BottomSheetDialog(a).apply {
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            addView(BottomSheetDragHandleView(a))
            addView(title)
            addView(tabs, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(content, LinearLayout.LayoutParams(MATCH_PARENT, px(400)).apply { topMargin = px(8) })
        }
        setContentView(root)
        window?.setDimAmount(0f) // the preview above is what's being edited
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        setOnDismissListener { a.window.decorView.removeCallbacks(endPreview); write { putInt(Keys.PREVIEW_SHIFT, 0) } }
    }

    private fun syncTabs() {
        val id = face()
        val names = a.resources.getStringArray(R.array.editor_tabs)
        val clock = page in CLOCK_TABS || page == "advanced"
        tabs.visibility = if (clock) View.VISIBLE else View.GONE
        title.visibility = if (clock) View.GONE else View.VISIBLE
        if (!clock) {
            title.text = names[PAGES.indexOf(page)]
            return show(page)
        }
        val now = CLOCK_TABS.filter { t -> t != "font" || id == FaceList.DEPTH }.filter { t -> t != "effects" || id in FaceList.CUSTOM }
        if (now != shown) {
            shown = now
            tabs.removeAllTabs()
            now.forEach { t -> tabs.addTab(tabs.newTab().setText(names[PAGES.indexOf(t)]), false) }
        }
        val target = page.takeIf { it == "advanced" || it in shown } ?: "colour"
        tabs.getTabAt(shown.indexOf(if (target == "advanced") "colour" else target))?.select() // may show() the tab…
        show(target) // …so the page wins
    }

    private fun show(t: String) {
        page = t
        if (t in CLOCK_TABS) tab = t
        content.removeAllViews()
        content.addView(when (t) {
            "face" -> faceRow ?: faces().also { faceRow = it }
            "font" -> fonts()
            "effects" -> scroll(effects())
            "date" -> scroll(date())
            "advanced" -> scroll(advanced())
            "widgets" -> scroll(widgets())
            "shortcuts" -> scroll(shortcuts())
            "wallpaper" -> scroll(wallpaper())
            else -> scroll(colour())
        }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        draft.edit().apply(block).apply()
        refresh()
    }

    // ---- Face ---------------------------------------------------------------------------------------------------

    private fun faces(): View {
        val row = LinearLayout(a).apply { setPadding(px(16), px(16), px(16), 0) }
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
                isChecked = id == face()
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
                if (id == applied()) addView(TextView(a).apply {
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
        val st = ClockStyle.read(draft.all, face())
        val specs = (listOf(FontSpec.DEFAULT) + FontImport.BUNDLED + FontImport.imported() + FontImport.phone()).distinct()
        val col = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), 0, px(16), 0) }
        col.addView(M3.labelled(a, a.getString(R.string.font_weight), slider(100f, 900f, 100f, st.weight.toFloat()) { write { putInt(Keys.CLOCK_WEIGHT, it.toInt()) } }))
        val list = ListView(a).apply {
            divider = ColorDrawable(0)
            dividerHeight = px(2)
            selector = ColorDrawable(0)
            isNestedScrollingEnabled = true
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
            val spec = specs.getOrNull(p) ?: return@setOnItemClickListener pickFont()
            write { putString(Keys.CLOCK_FONT, spec.encode()) }
            show("font")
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

    /** The wallpaper's accent1 (1) or accent3 (3) tone for the clock region's darkness. */
    private fun monet(accent: Int) = a.getColor(when {
        accent == 1 && dark() -> android.R.color.system_accent1_200
        accent == 1 -> android.R.color.system_accent1_600
        dark() -> android.R.color.system_accent3_200
        else -> android.R.color.system_accent3_600
    })

    /** Presets first, then Custom (the advanced page); opacity and AOD under More. */
    private fun colour(): View {
        val presets = ColorPresets.all(monet(1), monet(3))
        val selected = ColorPresets.selected(draft.all, presets)
        val grid = GridLayout(a).apply { columnCount = 5 }
        presets.forEach { p ->
            grid.addView(swatchCell(p.swatch, p.id == selected, p.label) {
                write { p.values.forEach { (k, v) -> if (v is Int) putInt(k, v) else putString(k, v as String) } }
                show("colour")
            }, GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)))
        }
        return column(
            grid,
            M3.group(a, listOf(M3.Row(R.drawable.ic_palette, a.getString(R.string.custom_colour),
                if (selected == null) a.getString(R.string.custom_in_use) else null) { show("advanced") })),
            M3.header(a, a.getString(R.string.more)),
            M3.labelled(a, a.getString(R.string.clock_alpha), slider(0f, 100f, 5f, draft.getInt(Keys.CLOCK_ALPHA, 100).toFloat()) { write { putInt(Keys.CLOCK_ALPHA, it.toInt()) } }),
            M3.labelled(a, a.getString(R.string.clock_color_aod), choices(R.array.aod_names, R.array.aod_values, draft.getString(Keys.CLOCK_COLOR_AOD, "white")!!) {
                write { putString(Keys.CLOCK_COLOR_AOD, it) }
            }),
        )
    }

    /** Solid · Monet · Gradient · Glass with each mode's own controls; back returns to the presets. */
    private fun advanced(): View {
        val modes = a.resources.getStringArray(R.array.color_mode_values)
        val mode = draft.getString(Keys.CLOCK_COLOR_MODE, "default")!!.takeIf { it in modes } ?: "custom"
        val c1 = draft.getInt(Keys.CLOCK_COLOR, -1)
        val c2 = draft.getInt(Keys.CLOCK_COLOR2, 0xFF7C4DFF.toInt())
        fun colourRow(title: Int, key: String, current: Int, alsoMode: String) = M3.Row(R.drawable.ic_palette, a.getString(title),
            "#%06X".format(current and 0xFFFFFF), swatch(listOf(current))) {
            ColorDialog.show(a, current) { c -> write { putInt(key, c); putString(Keys.CLOCK_COLOR_MODE, alsoMode) }; show("advanced") }
        }
        val controls: List<View> = when (mode) {
            "monet" -> {
                val source = draft.getString(Keys.CLOCK_MONET_SOURCE, "wallpaper")!!
                listOfNotNull(
                    M3.labelled(a, a.getString(R.string.monet_source), choices(R.array.monet_source_names, R.array.monet_source_values, source) {
                        write { putString(Keys.CLOCK_MONET_SOURCE, it) }; show("advanced")
                    }),
                    if (source == "accent") M3.group(a, listOf(colourRow(R.string.monet_seed, Keys.CLOCK_MONET_SEED, draft.getInt(Keys.CLOCK_MONET_SEED, 0xFF4285F4.toInt()), "monet"))) else null,
                )
            }
            "gradient" -> listOf(
                M3.group(a, listOf(
                    colourRow(R.string.gradient_from, Keys.CLOCK_COLOR, c1, "gradient"),
                    colourRow(R.string.gradient_to, Keys.CLOCK_COLOR2, c2, "gradient"),
                    M3.Row(R.drawable.ic_refresh, a.getString(R.string.gradient_swap)) { write { putInt(Keys.CLOCK_COLOR, c2); putInt(Keys.CLOCK_COLOR2, c1) }; show("advanced") },
                    M3.Row(R.drawable.ic_layers, a.getString(R.string.gradient_monet)) { write { putInt(Keys.CLOCK_COLOR, monet(1)); putInt(Keys.CLOCK_COLOR2, monet(3)) }; show("advanced") },
                )),
                M3.labelled(a, a.getString(R.string.gradient_direction), choices(R.array.direction_names, R.array.direction_values, draft.getString(Keys.CLOCK_GRADIENT_DIR, "vertical")!!) {
                    write { putString(Keys.CLOCK_GRADIENT_DIR, it) }
                }),
            )
            "glass" -> listOf(note(a.getString(R.string.glass_note)))
            else -> listOf(M3.group(a, listOf(colourRow(R.string.clock_color, Keys.CLOCK_COLOR, c1, "custom"))))
        }
        val back = MaterialButton(a, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
            text = a.getString(R.string.presets)
            setIconResource(R.drawable.ic_arrow_back)
            layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
            setOnClickListener { show("colour") }
        }
        return column(
            back,
            chips(R.array.color_mode_names, R.array.color_mode_values, mode) { write { putString(Keys.CLOCK_COLOR_MODE, it) }; show("advanced") },
            *controls.toTypedArray(),
        )
    }

    // ---- Effects ------------------------------------------------------------------------------------------------

    /** Digit animation, then the Depth face's own warp and gap. */
    private fun effects(): View {
        val id = face()
        val st = ClockStyle.read(draft.all, id)
        val rows = mutableListOf<View>(M3.labelled(a, a.getString(R.string.digit_anim), chips(R.array.anim_names, R.array.anim_values, st.anim) {
            write { putString(Keys.CLOCK_ANIM, it); putInt(Keys.PREVIEW_SHIFT, 1) } // plays the minute up…
            a.window.decorView.removeCallbacks(endPreview)
            a.window.decorView.postDelayed(endPreview, 1200) // …and back
        }))
        if (id == FaceList.DEPTH) {
            val warp = MaterialSwitch(a).apply { isChecked = st.warp; setOnCheckedChangeListener { _, on -> write { putBoolean(Keys.CLOCK_WARP, on) } } }
            rows += M3.header(a, a.getString(R.string.depth_face))
            rows += M3.group(a, listOf(M3.Row(R.drawable.ic_tune, a.getString(R.string.warp), a.getString(R.string.warp_summary), warp) { warp.toggle() }))
            rows += M3.labelled(a, a.getString(R.string.gap), slider(0f, 48f, 1f, st.gapDp.toFloat(), " dp") { write { putInt(Keys.CLOCK_GAP, it.toInt()) } })
        }
        return column(*rows.toTypedArray())
    }

    // ---- Date ---------------------------------------------------------------------------------------------------

    /** Show · Format · Style · Colour, in the order you'd decide them. */
    private fun date(): View {
        val all = draft.all
        val pattern = (all[Keys.DATE_PATTERN] as? String).orEmpty()
        val locale = Locale.getDefault()
        val now = Date()
        val show = MaterialSwitch(a).apply { isChecked = all[Keys.DATE_SHOW] as? Boolean ?: true; setOnCheckedChangeListener { _, on -> write { putBoolean(Keys.DATE_SHOW, on) } } }
        val caps = MaterialSwitch(a).apply { isChecked = all[Keys.DATE_CAPS] as? Boolean ?: false; setOnCheckedChangeListener { _, on -> write { putBoolean(Keys.DATE_CAPS, on) } } }
        val formats = DATE_FORMATS.map { p ->
            val sample = SimpleDateFormat(p.ifEmpty { "EEE, d MMM" }, locale).format(now)
            M3.Row(if (p == pattern) R.drawable.ic_check else null, sample, if (p.isEmpty()) a.getString(R.string.date_stock) else null) {
                write { putString(Keys.DATE_PATTERN, p) }; show("date")
            }
        } + M3.Row(R.drawable.ic_text_fields, a.getString(R.string.custom_format), pattern.takeIf { it !in DATE_FORMATS }) { customDate(pattern) }
        val colorMode = all[Keys.DATE_COLOR_MODE] as? String ?: "stock"
        val dateColor = all[Keys.DATE_COLOR] as? Int ?: -1
        return column(
            M3.group(a, listOf(M3.Row(R.drawable.ic_schedule, a.getString(R.string.date_show), trailing = show) { show.toggle() })),
            M3.header(a, a.getString(R.string.date_format)),
            M3.group(a, formats),
            M3.header(a, a.getString(R.string.style)),
            M3.group(a, listOf(M3.Row(R.drawable.ic_text_fields, a.getString(R.string.date_caps), trailing = caps) { caps.toggle() })),
            M3.labelled(a, a.getString(R.string.font), choices(R.array.date_font_names, R.array.date_font_values, all[Keys.DATE_FONT] as? String ?: "stock") {
                write { putString(Keys.DATE_FONT, it) }
            }),
            M3.labelled(a, a.getString(R.string.date_size), slider(80f, 160f, 5f, (all[Keys.DATE_SIZE] as? Int ?: 100).toFloat(), "%") { write { putInt(Keys.DATE_SIZE, it.toInt()) } }),
            M3.header(a, a.getString(R.string.colour)),
            choices(R.array.date_color_names, R.array.date_color_values, colorMode) {
                write { putString(Keys.DATE_COLOR_MODE, it) }; show("date")
            },
            *(if (colorMode == "custom") arrayOf(M3.group(a, listOf(M3.Row(R.drawable.ic_palette, a.getString(R.string.clock_color),
                "#%06X".format(dateColor and 0xFFFFFF), swatch(listOf(dateColor))) {
                ColorDialog.show(a, dateColor) { c -> write { putInt(Keys.DATE_COLOR, c) }; show("date") }
            }))) else emptyArray()),
        )
    }

    /** A pattern field validated like the status bar clock's; Save is enabled only for a valid pattern. */
    private fun customDate(current: String) {
        val box = TextInputLayout(a).apply { setPadding(px(24), px(8), px(24), 0) }
        val field = TextInputEditText(box.context).apply { setText(current); hint = "EEE d MMM" }
        box.addView(field)
        val dialog = MaterialAlertDialogBuilder(a)
            .setTitle(R.string.custom_format)
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ -> write { putString(Keys.DATE_PATTERN, field.text.toString()) }; show("date") }
            .setNegativeButton(R.string.cancel, null)
            .show()
        fun check() {
            val p = field.text.toString()
            val ok = ClockPattern.isValid(p)
            box.error = if (ok) null else a.getString(R.string.invalid_pattern)
            box.helperText = if (ok) SimpleDateFormat(p, Locale.getDefault()).format(Date()) else null
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).isEnabled = ok
        }
        field.doAfterTextChanged { check() }
        check()
    }

    // ---- Widgets, Shortcuts, Wallpaper ------------------------------------------------------------------------------

    private fun widgets(): View = column(
        M3.labelled(a, a.getString(R.string.hide_widgets), choices(R.array.widgets_names, R.array.widgets_values,
            ClockStyle.read(draft.all, face()).hideWidgets) { write { putString(Keys.HIDE_WIDGETS, it) } }),
        M3.group(a, listOf(M3.Row(R.drawable.ic_grid, a.getString(R.string.edit_nothing_widgets), a.getString(R.string.edit_nothing_widgets_summary)) {
            dialog?.dismiss()
            a.editWidgets()
        })),
    )

    /** Left/right, then SystemUI's shortcuts for that side; disabled ones show Nothing's reason and can't be picked. */
    private fun shortcuts(): View {
        val current = a.shortcut(slot)
        val rows = listOf(M3.Row(if (current == null) R.drawable.ic_check else null, a.getString(R.string.shortcut_none)) {
            a.setShortcut(slot, null); show("shortcuts")
        }) + a.affordances.map { af ->
            M3.Row(if (af.id == current) R.drawable.ic_check else null, af.name, if (af.enabled) null else af.explanation ?: a.getString(R.string.shortcut_unavailable),
                a.sysui?.let { Shortcuts.icon(it, af.icon) }?.let { d ->
                    ImageView(a).apply { setImageDrawable(d); imageTintList = ColorStateList.valueOf(M3.color(this, MR.attr.colorOnSurface)); layoutParams = LinearLayout.LayoutParams(px(24), px(24)) }
                }, if (af.enabled) ({ a.setShortcut(slot, af.id); show("shortcuts") }) else null)
        }
        return column(
            choices(R.array.shortcut_slot_names, R.array.shortcut_slot_values, slot) { slot = it; show("shortcuts") },
            M3.group(a, rows),
        )
    }

    private fun wallpaper(): View {
        val depth = MaterialSwitch(a).apply {
            isChecked = a.depthOn
            isEnabled = a.hasCutout
            setOnCheckedChangeListener { _, on -> a.setDepth(on) }
        }
        return column(M3.group(a, listOf(
            M3.Row(R.drawable.ic_palette, a.getString(R.string.change_wallpaper), a.getString(R.string.change_wallpaper_summary)) {
                dialog?.dismiss()
                a.pickWallpaper()
            },
            M3.Row(R.drawable.ic_layers, a.getString(R.string.depth_effect),
                if (a.hasCutout) a.getString(R.string.depth_effect_summary) else a.getString(R.string.depth_unavailable), depth,
                if (a.hasCutout) ({ depth.toggle() }) else null),
        )))
    }

    // ---- building blocks ----------------------------------------------------------------------------------------

    private fun px(v: Int) = M3.dp(a, v)
    private fun px(v: Float) = v * a.resources.displayMetrics.density

    private fun scroll(v: View) = NestedScrollView(a).apply { addView(v); isVerticalScrollBarEnabled = false }

    private fun column(vararg rows: View) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(16), 0, px(16), px(24))
        rows.forEachIndexed { i, v ->
            val lp = v.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            addView(v, lp.apply { if (i > 0) topMargin = px(8) })
        }
    }

    private fun choices(names: Int, values: Int, current: String, onPick: (String) -> Unit) =
        M3.choices(a, a.resources.getStringArray(names), a.resources.getStringArray(values), current, onPick = onPick)

    /** Filter chips, one always selected; wraps where a connected group would truncate (5+ options). */
    private fun chips(names: Int, values: Int, current: String, onPick: (String) -> Unit) = ChipGroup(a).apply {
        isSingleSelection = true
        isSelectionRequired = true
        val labels = a.resources.getStringArray(names)
        val ids = a.resources.getStringArray(values)
        ids.forEachIndexed { i, v ->
            val chip = android.view.LayoutInflater.from(a).inflate(R.layout.m3_filter_chip, this, false) as Chip
            chip.id = View.generateViewId()
            chip.text = labels[i]
            addView(chip)
            if (v == current) check(chip.id)
        }
        setOnCheckedStateChangeListener { g, checked -> checked.firstOrNull()?.let { onPick(ids[g.indexOfChild(g.findViewById(it))]) } }
    }

    private fun note(text: String) = TextView(a).apply {
        this.text = text
        setTextAppearance(MR.style.TextAppearance_Material3_BodyMedium)
        setTextColor(M3.color(this, MR.attr.colorOnSurfaceVariant))
        setPadding(px(4), px(8), px(4), px(8))
    }

    /** A colour chip: one colour flat, two as a diagonal gradient. */
    private fun swatch(colors: List<Int>) = View(a).apply {
        background = if (colors.size >= 2) GradientDrawable(GradientDrawable.Orientation.TL_BR, colors.map { it or 0xFF000000.toInt() }.toIntArray()).apply { cornerRadius = px(12f) }
        else MaterialShapeDrawable(ShapeAppearanceModel.builder().setAllCornerSizes(px(12f)).build()).apply { fillColor = ColorStateList.valueOf(colors.first() or 0xFF000000.toInt()) }
        layoutParams = LinearLayout.LayoutParams(px(36), px(36))
    }

    /** A preset: round swatch with its name; the selected one gets a primary-coloured ring. */
    private fun swatchCell(colors: List<Int>, selected: Boolean, label: String, onClick: () -> Unit) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(0, px(8), 0, px(4))
        val ring = M3.color(this, androidx.appcompat.R.attr.colorPrimary)
        val edge = M3.color(this, MR.attr.colorOutlineVariant)
        val circle = View(a).apply {
            background = (if (colors.size >= 2) GradientDrawable(GradientDrawable.Orientation.TL_BR, colors.toIntArray()) else GradientDrawable().apply { setColor(colors.first()) }).apply {
                shape = GradientDrawable.OVAL
                setStroke(px(if (selected) 3 else 1), if (selected) ring else edge)
            }
        }
        addView(circle, LinearLayout.LayoutParams(px(44), px(44)))
        addView(TextView(a).apply {
            text = label
            gravity = Gravity.CENTER
            maxLines = 1
            setTextAppearance(MR.style.TextAppearance_Material3_LabelMedium)
            setTextColor(M3.color(this, if (selected) androidx.appcompat.R.attr.colorPrimary else MR.attr.colorOnSurfaceVariant))
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = px(4) })
        foreground = android.util.TypedValue().let { tv ->
            a.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true); a.getDrawable(tv.resourceId)
        }
        setOnClickListener { onClick() }
    }

    /** An Expressive slider; writes on every move, the value label shows while dragging. */
    private fun slider(from: Float, to: Float, step: Float, value: Float, unit: String = "", onSet: (Float) -> Unit) = Slider(a).apply {
        valueFrom = from
        valueTo = to
        stepSize = step
        this.value = (Math.round(value / step) * step).coerceIn(from, to)
        setLabelFormatter { "${it.toInt()}$unit" }
        isTickVisible = (to - from) / step <= 12 // stop dots only where they're countable
        addOnChangeListener { _, v, fromUser -> if (fromUser) onSet(v) }
    }

    private companion object {
        /** Every page, in R.array.editor_tabs order; the first four are the clock's tabs. */
        val PAGES = listOf("face", "colour", "font", "effects", "date", "widgets", "shortcuts", "wallpaper")
        val CLOCK_TABS = PAGES.take(4)

        /** Spec's presets; "" is Nothing's own text ("Tue, 27 Oct"). */
        val DATE_FORMATS = listOf("", "EEEE d MMMM", "d MMM", "EEE d", "dd/MM", "EEEE")
    }
}
