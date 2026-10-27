package dev.ntweaks.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialog

/** iOS-style pieces for the lock screen editor, built in code like [M3]: frosted sheets, grouped rows, controls. */
object Ios {
    const val TEXT = Color.WHITE
    const val SECONDARY = 0x99EBEBF5.toInt()
    const val SEPARATOR = 0x38545458
    private const val FROST = 0xB31C1C1E.toInt()
    private const val CELL = 0xFF2C2C2E.toInt()
    private const val GREEN = 0xFF34C759.toInt()

    private fun dp(c: Context, v: Float) = v * c.resources.displayMetrics.density
    private fun dp(c: Context, v: Int) = M3.dp(c, v)

    private fun rounded(color: Int, radius: Float, stroke: Int = 0, strokeColor: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
        if (stroke > 0) setStroke(stroke, strokeColor)
    }

    /** The frosted capsule fill shared by pills and the clock's capsule. */
    fun frost(c: Context) = rounded(FROST, dp(c, 100f), 1, 0x1AFFFFFF)

    fun text(c: Context, s: CharSequence, sp: Float = 17f, color: Int = TEXT, bold: Boolean = false) = TextView(c).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        if (bold) typeface = Typeface.create(Typeface.DEFAULT, 600, false)
    }

    /** A frosted half-sheet over a blurred screen. [onBack] adds a back chevron (for a sub-page). */
    fun sheet(activity: Activity, title: String?, content: View, onBack: (() -> Unit)? = null): BottomSheetDialog {
        val c = activity
        val r = dp(c, 28f)
        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(FROST)
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(1, 0x1AFFFFFF)
            }
            setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 24))
            addView(View(c).apply { background = rounded(0xFF5A5A5E.toInt(), dp(c, 2.5f)) },
                LinearLayout.LayoutParams(dp(c, 36), dp(c, 5)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(c, 12) })
        }
        val dialog = BottomSheetDialog(activity)
        if (title != null || onBack != null) root.addView(FrameLayout(c).apply {
            onBack?.let { back ->
                addView(text(c, "‹", 28f).apply { setPadding(dp(c, 4), 0, dp(c, 16), 0); setOnClickListener { back() } },
                    FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL))
            }
            title?.let { addView(text(c, it, 17f, bold = true), FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)) }
        }, LinearLayout.LayoutParams(MATCH_PARENT, dp(c, 44)).apply { bottomMargin = dp(c, 8) })
        root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        dialog.setContentView(root)
        dialog.window?.apply {
            addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            attributes = attributes.apply { blurBehindRadius = dp(c, 40); dimAmount = 0.1f }
        }
        dialog.setOnShowListener {
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.background = ColorDrawable(Color.TRANSPARENT)
        }
        return dialog
    }

    /** Grouped rows on one rounded cell with inset hairlines between them. */
    fun group(c: Context, rows: List<View>): View = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CELL, dp(c, 12f))
        clipToOutline = true
        rows.forEachIndexed { i, row ->
            if (i > 0) addView(View(c).apply { setBackgroundColor(SEPARATOR) },
                LinearLayout.LayoutParams(MATCH_PARENT, dp(c, 0.5f).toInt().coerceAtLeast(1)).apply { marginStart = dp(c, 16) })
            addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }

    fun row(c: Context, title: String, detail: CharSequence? = null, trailing: View? = null, onClick: (() -> Unit)? = null): View =
        LinearLayout(c).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(c, 44)
            setPadding(dp(c, 16), dp(c, 6), dp(c, 16), dp(c, 6))
            addView(text(c, title), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            detail?.let { addView(text(c, it, color = SECONDARY).apply { setPadding(dp(c, 8), 0, 0, 0) }) }
            when {
                trailing != null -> addView(trailing, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(c, 8) })
                onClick != null -> addView(text(c, "›", 22f, SECONDARY).apply { setPadding(dp(c, 8), 0, 0, 0) })
            }
            onClick?.let { click ->
                foreground = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, ColorDrawable(Color.WHITE))
                setOnClickListener { click() }
            }
        }

    /** Segmented control: a thumb slides under the picked label. */
    fun segmented(c: Context, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View = object : FrameLayout(c) {
        var current = selected
        val thumb = View(c).apply { background = rounded(0xFF636366.toInt(), dp(c, 7f)) }
        val strip = LinearLayout(c)

        init {
            background = rounded(0x3D767680, dp(c, 9f))
            val p = dp(c, 2); setPadding(p, p, p, p)
            addView(thumb, LayoutParams(0, MATCH_PARENT))
            labels.forEachIndexed { i, label ->
                strip.addView(text(c, label, 13f, bold = true).apply {
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        if (i == current) return@setOnClickListener
                        current = i
                        thumb.animate().translationX(i * thumb.width.toFloat()).setDuration(220).start()
                        onPick(i)
                    }
                }, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            }
            addView(strip, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val w = (r - l - paddingLeft - paddingRight) / labels.size
            if (thumb.layoutParams.width != w) thumb.layoutParams.width = w
            super.onLayout(changed, l, t, r, b)
            thumb.translationX = current * w.toFloat()
        }
    }.apply { layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(c, 32)) }

    /** iOS switch: green track, white knob sliding over 200 ms. */
    fun toggle(c: Context, checked: Boolean, onChange: (Boolean) -> Unit): View = object : View(c) {
        var on = checked
        var t = if (checked) 1f else 0f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            minimumWidth = dp(c, 51); minimumHeight = dp(c, 31)
            setOnClickListener {
                on = !on
                ValueAnimator.ofFloat(t, if (on) 1f else 0f).setDuration(200).apply {
                    addUpdateListener { t = it.animatedValue as Float; invalidate() }
                }.start()
                onChange(on)
            }
        }

        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(c, 51), dp(c, 31))

        override fun onDraw(canvas: Canvas) {
            val h = height.toFloat(); val w = width.toFloat()
            paint.color = blend(0xFF39393D.toInt(), GREEN, t)
            canvas.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, paint)
            paint.color = Color.WHITE
            val r = h / 2 - dp(c, 2f)
            canvas.drawCircle(h / 2 + t * (w - h), h / 2, r, paint)
        }
    }

    private fun blend(a: Int, b: Int, t: Float) = Color.argb(
        1f, Color.red(a) / 255f + (Color.red(b) - Color.red(a)) / 255f * t,
        Color.green(a) / 255f + (Color.green(b) - Color.green(a)) / 255f * t,
        Color.blue(a) / 255f + (Color.blue(b) - Color.blue(a)) / 255f * t,
    )

    fun slider(c: Context, from: Int, to: Int, value: Int, onChange: (Int) -> Unit): View = SeekBar(c).apply {
        min = from; max = to; progress = value
        progressTintList = ColorStateList.valueOf(Color.WHITE)
        progressBackgroundTintList = ColorStateList.valueOf(0x5AFFFFFF)
        thumbTintList = ColorStateList.valueOf(Color.WHITE)
        maxHeight = dp(c, 4)
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) { if (fromUser) onChange(p) }
            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = Unit
        })
    }

    /** Capsule button: frosted, or white with black text when [primary]. */
    fun pill(c: Context, text: String, primary: Boolean, onClick: () -> Unit): View =
        text(c, text, 15f, if (primary) Color.BLACK else TEXT, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(c, 18), dp(c, 8), dp(c, 18), dp(c, 8))
            background = RippleDrawable(
                ColorStateList.valueOf(0x33808080),
                if (primary) rounded(Color.WHITE, dp(c, 100f)) else frost(c),
                null,
            )
            setOnClickListener { onClick() }
        }

    /** A colour circle: one colour flat, two as a diagonal gradient; a white ring when [selected]. */
    fun swatch(c: Context, colors: List<Int>, selected: Boolean, label: String?, onClick: () -> Unit): View {
        val fill = if (colors.size >= 2) GradientDrawable(GradientDrawable.Orientation.TL_BR, colors.toIntArray())
        else GradientDrawable().apply { setColor(colors.firstOrNull() ?: Color.TRANSPARENT) }
        fill.shape = GradientDrawable.OVAL
        val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(dp(c, 2), if (selected) Color.WHITE else Color.TRANSPARENT) }
        val inset = dp(c, 4)
        val circle = View(c).apply {
            background = LayerDrawable(arrayOf(ring, fill)).apply { setLayerInset(1, inset, inset, inset, inset) }
        }
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4))
            addView(circle, LinearLayout.LayoutParams(dp(c, 48), dp(c, 48)))
            label?.let { addView(text(c, it, 11f, SECONDARY).apply { gravity = Gravity.CENTER; setPadding(0, dp(c, 4), 0, 0) }) }
            setOnClickListener { onClick() }
        }
    }
}
