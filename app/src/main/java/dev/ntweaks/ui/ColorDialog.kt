package dev.ntweaks.ui

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dev.ntweaks.R
import dev.ntweaks.clock.ColorResolver

/** Hue/saturation/brightness sliders plus a hex field. Alpha is a separate setting, so colours stay opaque. */
object ColorDialog {
    fun show(context: Context, initial: Int, onPick: (Int) -> Unit) {
        val root = LayoutInflater.from(context).inflate(R.layout.dialog_color, null)
        val swatch = root.findViewById<MaterialCardView>(R.id.swatch)
        val bars = listOf(R.id.hue, R.id.sat, R.id.`val`).map { root.findViewById<Slider>(it) }
        val hex = root.findViewById<TextInputEditText>(R.id.hex)
        val hexBox = root.findViewById<TextInputLayout>(R.id.hex_box)
        var color = initial or 0xFF000000.toInt()
        var syncing = false

        fun show(c: Int, fromHex: Boolean) {
            color = c
            swatch.setCardBackgroundColor(c)
            syncing = true
            if (!fromHex) hex.setText("#%06X".format(c and 0xFFFFFF))
            val hsv = FloatArray(3).also { Color.colorToHSV(c, it) }
            bars[0].value = hsv[0].toInt().toFloat().coerceIn(0f, 360f)
            bars[1].value = (hsv[1] * 100).toInt().toFloat()
            bars[2].value = (hsv[2] * 100).toInt().toFloat()
            syncing = false
        }

        bars.forEach {
            it.addOnChangeListener { _, _, user ->
                if (user) show(Color.HSVToColor(floatArrayOf(bars[0].value, bars[1].value / 100f, bars[2].value / 100f)), false)
            }
        }
        hex.doAfterTextChanged { e ->
            if (syncing) return@doAfterTextChanged
            val c = ColorResolver.parseHex(e.toString())
            hexBox.error = if (c == null) context.getString(R.string.invalid_hex) else null
            if (c != null) show(c or 0xFF000000.toInt(), true)
        }
        show(color, false)

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.clock_color)
            .setView(root)
            .setPositiveButton(android.R.string.ok) { _, _ -> onPick(color) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
