package dev.ntweaks.ui

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.SeekBar
import androidx.appcompat.app.AlertDialog
import dev.ntweaks.R
import dev.ntweaks.clock.ColorResolver

/** Hue/saturation/brightness sliders plus a hex field. Alpha is a separate setting, so colours stay opaque. */
object ColorDialog {
    fun show(context: Context, initial: Int, onPick: (Int) -> Unit) {
        val root = LayoutInflater.from(context).inflate(R.layout.dialog_color, null)
        val swatch = root.findViewById<View>(R.id.swatch)
        val bars = listOf(R.id.hue, R.id.sat, R.id.`val`).map { root.findViewById<SeekBar>(it) }
        val hex = root.findViewById<EditText>(R.id.hex)
        var color = initial or 0xFF000000.toInt()
        var syncing = false

        fun show(c: Int, fromHex: Boolean) {
            color = c
            swatch.setBackgroundColor(c)
            syncing = true
            if (!fromHex) hex.setText("#%06X".format(c and 0xFFFFFF))
            val hsv = FloatArray(3).also { Color.colorToHSV(c, it) }
            bars[0].progress = hsv[0].toInt(); bars[1].progress = (hsv[1] * 100).toInt(); bars[2].progress = (hsv[2] * 100).toInt()
            syncing = false
        }

        bars.forEach {
            it.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                    if (user) show(Color.HSVToColor(floatArrayOf(bars[0].progress.toFloat(), bars[1].progress / 100f, bars[2].progress / 100f)), false)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }
        hex.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) {
                if (syncing) return
                val c = ColorResolver.parseHex(e.toString())
                if (c == null) hex.error = context.getString(R.string.invalid_hex) else show(c or 0xFF000000.toInt(), true)
            }
            override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) {}
        })
        show(color, false)

        AlertDialog.Builder(context)
            .setTitle(R.string.clock_color)
            .setView(root)
            .setPositiveButton(android.R.string.ok) { _, _ -> onPick(color) }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
