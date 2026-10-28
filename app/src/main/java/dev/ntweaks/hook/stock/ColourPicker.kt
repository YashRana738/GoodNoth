package dev.ntweaks.hook.stock

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.view.View
import dev.ntweaks.clock.ColorResolver
import dev.ntweaks.hook.stock.NtViews.onUserChange
import kotlin.math.roundToInt

/** A colour dialog: hue, saturation and brightness sliders, a swatch, and a `#RRGGBB` field. */
object ColourPicker {
    fun show(ctx: Context, initial: Int, onPick: (Int) -> Unit) {
        val hsv = FloatArray(3).also { Color.colorToHSV(initial, it) }
        fun color() = Color.HSVToColor(hsv)
        val swatch = GradientDrawable().apply { cornerRadius = NtViews.dp(ctx, 16).toFloat(); setColor(color()) }
        val hex = EditText(ctx).apply { setSingleLine(); setText(hex(color())) }
        val bars = listOf(360, 100, 100).mapIndexed { i, max ->
            SeekBar(ctx).apply { this.max = max; progress = (if (i == 0) hsv[0] else hsv[i] * 100).roundToInt() }
        }
        bars.forEachIndexed { i, bar ->
            bar.onUserChange { p ->
                hsv[i] = if (i == 0) p.toFloat() else p / 100f
                swatch.setColor(color())
                hex.setText(hex(color()))
            }
        }
        hex.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) {
                if (!hex.hasFocus()) return // set by the sliders
                val c = ColorResolver.parseHex(s.toString()) ?: return run { hex.error = "#RRGGBB" }
                Color.colorToHSV(c, hsv)
                bars.forEachIndexed { i, bar -> bar.progress = (if (i == 0) hsv[0] else hsv[i] * 100).roundToInt() }
                swatch.setColor(color())
            }
        })

        val pad = NtViews.dp(ctx, 24)
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
            addView(View(ctx).apply { background = swatch }, LinearLayout.LayoutParams(-1, NtViews.dp(ctx, 56)))
            listOf("Hue", "Saturation", "Brightness").zip(bars).forEach { (label, bar) ->
                addView(NtViews.caption(ctx, label).apply { setPadding(0, NtViews.dp(ctx, 12), 0, 0) })
                addView(bar)
            }
            addView(hex)
        }
        AlertDialog.Builder(ctx)
            .setTitle("Colour")
            .setView(body)
            .setPositiveButton(android.R.string.ok) { _, _ -> onPick(color()) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun hex(c: Int) = "#%06X".format(c and 0xFFFFFF)
}
