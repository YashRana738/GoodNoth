package dev.ntweaks.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dev.ntweaks.App
import dev.ntweaks.Fabricated
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.Root
import dev.ntweaks.clock.ClockPattern
import dev.ntweaks.clock.ClockSettings
import io.github.libxposed.service.XposedService
import com.google.android.material.R as MR

class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private val onService: (XposedService?) -> Unit = { runOnUiThread { build() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        content = findViewById(R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom + M3.dp(this, 32))
            insets
        }
        App.addServiceListener(onService)
    }

    override fun onDestroy() {
        App.removeServiceListener(onService)
        super.onDestroy()
    }

    private fun build() {
        content.removeAllViews()
        val prefs = App.service?.getRemotePreferences(Keys.PREFS_GROUP)
        if (prefs == null) content.addView(banner()) else resetClock(prefs)
        content.addView(hero(prefs != null))

        content.addView(M3.header(this, getString(R.string.status_bar)))
        val pattern = prefs?.getString(Keys.SB_CLOCK_PATTERN, "").orEmpty()
        content.addView(M3.group(this, listOf(
            M3.Row(R.drawable.ic_schedule, getString(R.string.sb_clock_pattern), pattern.ifEmpty { getString(R.string.stock) }, chevron()) {
                if (prefs != null) editPattern(prefs)
            },
        )))

        content.addView(M3.header(this, getString(R.string.overlays)))
        val testOverlay = MaterialSwitch(this).apply { isEnabled = false }
        root("cmd overlay list --user 0 $TEST_OVERLAY") { r ->
            testOverlay.isChecked = r.out.startsWith("[x]")
            testOverlay.isEnabled = true
            testOverlay.setOnCheckedChangeListener { _, on -> root("cmd overlay ${if (on) "enable" else "disable"} --user 0 $TEST_OVERLAY") {} }
        }
        content.addView(M3.group(this, listOf(
            M3.Row(R.drawable.ic_layers, getString(R.string.overlay_test), getString(R.string.overlay_test_summary), testOverlay) { testOverlay.toggle() },
            M3.Row(R.drawable.ic_grid, getString(R.string.fabricate_qs_columns), getString(R.string.fabricate_qs_columns_summary)) { fabricateColumns() },
        )))

        content.addView(M3.header(this, getString(R.string.system)))
        content.addView(M3.group(this, listOf(
            M3.Row(R.drawable.ic_refresh, getString(R.string.restart_systemui), getString(R.string.restart_systemui_summary)) {
                root("killall com.android.systemui") {}
            },
            M3.Row(R.drawable.ic_info, getString(R.string.feature_status), null, chevron()) { featureStatus() },
        )))
    }

    /** The module isn't active: nothing below can reach SystemUI. */
    private fun banner() = MaterialCardView(this, null, MR.attr.materialCardViewFilledStyle).apply {
        setCardBackgroundColor(M3.color(this, MR.attr.colorErrorContainer))
        radius = M3.dp(context, 24).toFloat()
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(M3.dp(context, 20), M3.dp(context, 16), M3.dp(context, 20), M3.dp(context, 16))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_warning)
                imageTintList = android.content.res.ColorStateList.valueOf(M3.color(this, MR.attr.colorOnErrorContainer))
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = M3.dp(context, 16) })
            addView(TextView(context).apply {
                setText(R.string.not_active)
                setTextAppearance(MR.style.TextAppearance_Material3_BodyMedium)
                setTextColor(M3.color(this, MR.attr.colorOnErrorContainer))
            })
        })
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = M3.dp(context, 8) }
    }

    /** Nothing's lock screen editor, where the custom clock lives, front and centre. */
    private fun hero(active: Boolean) = MaterialCardView(this, null, MR.attr.materialCardViewFilledStyle).apply {
        setCardBackgroundColor(M3.color(this, MR.attr.colorPrimaryContainer))
        radius = M3.dp(context, 32).toFloat()
        val onColor = M3.color(this, MR.attr.colorOnPrimaryContainer)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(M3.dp(context, 24), M3.dp(context, 24), M3.dp(context, 24), M3.dp(context, 20))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_lock)
                imageTintList = android.content.res.ColorStateList.valueOf(onColor)
            }, LinearLayout.LayoutParams(M3.dp(context, 32), M3.dp(context, 32)))
            addView(TextView(context).apply {
                setText(R.string.lock_screen)
                setTextAppearance(MR.style.TextAppearance_Material3_HeadlineMedium)
                setTextColor(onColor)
                setPadding(0, M3.dp(context, 16), 0, M3.dp(context, 4))
            })
            addView(TextView(context).apply {
                setText(R.string.lock_screen_summary)
                setTextAppearance(MR.style.TextAppearance_Material3_BodyLarge)
                setTextColor(onColor)
            })
            addView(MaterialButton(context).apply {
                setText(R.string.customise)
                isEnabled = active
                setOnClickListener { runCatching { startActivity(Intent().setClassName(NOTHING_WALLPAPER, LOCK_EDITOR)) } }
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = M3.dp(context, 20); gravity = Gravity.END })
        })
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = M3.dp(context, 8) }
    }

    private fun chevron() = ImageView(this).apply {
        setImageResource(R.drawable.ic_chevron_right)
        imageTintList = android.content.res.ColorStateList.valueOf(M3.color(this, MR.attr.colorOnSurfaceVariant))
    }

    private fun editPattern(prefs: android.content.SharedPreferences) {
        val field = TextInputEditText(this).apply { setText(prefs.getString(Keys.SB_CLOCK_PATTERN, "")) }
        val box = TextInputLayout(this, null, MR.attr.textInputOutlinedStyle).apply {
            hint = getString(R.string.sb_clock_pattern)
            helperText = getString(R.string.sb_clock_pattern_hint)
            addView(field)
        }
        val frame = LinearLayout(this).apply { setPadding(M3.dp(context, 24), M3.dp(context, 8), M3.dp(context, 24), 0); addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sb_clock_pattern)
            .setView(frame)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            val p = field.text.toString()
            if (p.isNotEmpty() && !ClockPattern.isValid(p)) { box.error = getString(R.string.invalid_pattern); return@setOnClickListener }
            prefs.edit().putString(Keys.SB_CLOCK_PATTERN, p).apply()
            dialog.dismiss()
            build()
        }
    }

    private fun fabricateColumns() {
        // The shell only fabricates int-like types (0x10..0x1f) and strings; dimens need an overlay APK.
        val cmd = "cmd overlay fabricate --target com.android.systemui --name $QS_COLUMNS " +
            "com.android.systemui:integer/quick_settings_split_shade_num_columns 0x10 6 && " +
            "cmd overlay enable --user 0 com.android.shell:$QS_COLUMNS"
        val app = applicationContext
        root(cmd, { Fabricated.apply(app, QS_COLUMNS, cmd) }) { Toast.makeText(this, R.string.applied, Toast.LENGTH_SHORT).show() }
    }

    private fun featureStatus() {
        val failed = getSharedPreferences("status", Context.MODE_PRIVATE).all
            .filterValues { (it as String).isNotEmpty() }
            .map { (pkg, ids) -> "$pkg: $ids" }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.feature_status)
            .setMessage(if (failed.isEmpty()) getString(R.string.all_active) else getString(R.string.unsupported) + "\n\n" + failed.joinToString("\n"))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /**
     * Once: the lock screen clock starts over at its defaults in Secure, where Nothing's editor keeps it, and its
     * old keys leave the remote prefs.
     */
    private fun resetClock(prefs: android.content.SharedPreferences) {
        if (Settings.Secure.getString(contentResolver, ClockSettings.CLOCK) != null) return
        root("settings put secure ${ClockSettings.CLOCK} '{}'") {
            prefs.edit().apply { ClockSettings.staleKeys(prefs.all.keys).forEach(::remove) }.apply()
        }
    }

    /** Runs [cmd] as root off the main thread; [ok] runs on the main thread, failures show a toast. */
    private fun root(cmd: String, run: () -> Root.Result = { Root.run(cmd) }, ok: (Root.Result) -> Unit) = Thread {
        val r = run()
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            if (r.code == 0) ok(r) else Toast.makeText(this, "su failed (${r.code}): ${r.out}", Toast.LENGTH_LONG).show()
        }
    }.start()

    private companion object {
        const val NOTHING_WALLPAPER = "com.nothing.wallpaper"
        const val LOCK_EDITOR = "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"
        const val TEST_OVERLAY = "dev.ntweaks.overlay.test"
        const val QS_COLUMNS = "ntweaks_qs_split_columns"
    }
}
