package dev.ntweaks.ui

import android.os.Bundle
import android.widget.Toast
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreferenceCompat
import dev.ntweaks.App
import dev.ntweaks.Fabricated
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.Root
import dev.ntweaks.clock.ClockPattern

/** A preference screen stored in remote prefs; disabled while the Vector service is missing. */
abstract class RemotePrefsFragment : PreferenceFragmentCompat() {
    abstract val xml: Int

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val service = App.service
        if (service != null) preferenceManager.preferenceDataStore = RemotePrefsStore(service.getRemotePreferences(Keys.PREFS_GROUP))
        setPreferencesFromResource(xml, rootKey)
        preferenceScreen.isEnabled = service != null
    }
}

class SettingsFragment : RemotePrefsFragment() {
    override val xml = R.xml.prefs_root

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        findPreference<EditTextPreference>(Keys.SB_CLOCK_PATTERN)!!.setOnPreferenceChangeListener { _, v ->
            val p = v as String
            (p.isEmpty() || ClockPattern.isValid(p)).also {
                if (!it) Toast.makeText(requireContext(), R.string.invalid_pattern, Toast.LENGTH_SHORT).show()
            }
        }

        // Overlay state lives in OverlayManager, not prefs: read it, and apply changes through root.
        val testOverlay = findPreference<SwitchPreferenceCompat>("overlay_test")!!
        root("cmd overlay list --user 0 $TEST_OVERLAY") { testOverlay.isChecked = it.out.startsWith("[x]") }
        testOverlay.setOnPreferenceChangeListener { _, on ->
            root("cmd overlay ${if (on as Boolean) "enable" else "disable"} --user 0 $TEST_OVERLAY") {}
            true
        }
        findPreference<Preference>("fabricate_qs_columns")!!.setOnPreferenceClickListener {
            // The shell only fabricates int-like types (0x10..0x1f) and strings; dimens need an overlay APK.
            val cmd = "cmd overlay fabricate --target com.android.systemui --name $QS_COLUMNS " +
                "com.android.systemui:integer/quick_settings_split_shade_num_columns 0x10 6 && " +
                "cmd overlay enable --user 0 com.android.shell:$QS_COLUMNS"
            val app = requireContext().applicationContext
            root(cmd, { Fabricated.apply(app, QS_COLUMNS, cmd) }) {
                Toast.makeText(requireContext(), "Applied", Toast.LENGTH_SHORT).show()
            }
            true
        }
    }

    /** Runs [cmd] as root off the main thread; [ok] runs on the main thread, failures show a toast. */
    private fun root(cmd: String, run: () -> Root.Result = { Root.run(cmd) }, ok: (Root.Result) -> Unit) = Thread {
        val r = run()
        activity?.runOnUiThread {
            if (r.code == 0) ok(r)
            else Toast.makeText(activity, "su failed (${r.code}): ${r.out}", Toast.LENGTH_LONG).show()
        }
    }.start()

    private companion object {
        const val TEST_OVERLAY = "dev.ntweaks.overlay.test"
        const val QS_COLUMNS = "ntweaks_qs_split_columns"
    }
}

class ClockFragment : RemotePrefsFragment() {
    override val xml = R.xml.prefs_clock

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        val store = preferenceManager.preferenceDataStore ?: return
        val color = findPreference<Preference>(Keys.CLOCK_COLOR)!!
        fun showColor() { color.summary = "#%06X".format(store.getInt(Keys.CLOCK_COLOR, -1) and 0xFFFFFF) }
        showColor()
        color.isEnabled = store.getString(Keys.CLOCK_COLOR_MODE, "default") == "custom"
        findPreference<ListPreference>(Keys.CLOCK_COLOR_MODE)!!.setOnPreferenceChangeListener { _, v ->
            color.isEnabled = v == "custom"
            true
        }
        color.setOnPreferenceClickListener {
            ColorDialog.show(requireContext(), store.getInt(Keys.CLOCK_COLOR, -1)) { store.putInt(Keys.CLOCK_COLOR, it); showColor() }
            true
        }
    }
}
