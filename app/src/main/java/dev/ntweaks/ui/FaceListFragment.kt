package dev.ntweaks.ui

import android.os.Bundle
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import dev.ntweaks.R
import dev.ntweaks.Root
import dev.ntweaks.clock.FaceList

/** Every face ID, Nothing's and NTweaks', with a tap to apply it. Works even if Nothing's picker misbehaves. */
class FaceListFragment : PreferenceFragmentCompat() {
    private val names = linkedMapOf(
        "DEFAULT" to "NType 16B",
        "NDOT_16b" to "NDot 16B",
        "GRAPHIC" to "Graphic",
        "GENERAL" to "General",
        "LONDON_UG_16b" to "London UG 16B",
        "SPACE_AGE" to "Space Age",
        "POLYLINE" to "Polyline",
        "OLD_QUICKLOOK" to "Old Quick Look",
        "NSEGMENTS" to "NSegments",
        "NDOT" to "NDot (classic)",
        "LONDON_UG" to "London UG (classic)",
        "NTWEAKS_NTYPE_CLASSIC" to "NType (classic)",
        "QUICKLOOK" to "Quick Look",
        "NTWEAKS_DOT_SECONDS" to "Dot Seconds",
        "NTWEAKS_DEPTH" to "Depth",
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext())
        (names.keys + FaceList.EXTRA).distinct().forEach { id ->
            preferenceScreen.addPreference(Preference(requireContext()).apply {
                key = id
                title = names[id] ?: id
                isPersistent = false
                setOnPreferenceClickListener { apply(id); true }
            })
        }
        refreshCurrent()
    }

    private fun apply(id: String) = Thread {
        val json = """{"clockId":"$id","metadata":{"appliedTimestamp":${System.currentTimeMillis()}},"axes":[]}"""
        val r = Root.run("settings put secure lock_screen_custom_clock_face '$json'")
        activity?.runOnUiThread {
            if (r.code != 0) Toast.makeText(activity, "su failed (${r.code}): ${r.out}", Toast.LENGTH_LONG).show()
            else refreshCurrent()
        }
    }.start()

    private fun refreshCurrent() = Thread {
        val current = Root.run("settings get secure lock_screen_custom_clock_face").out
            .let { Regex("\"clockId\":\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
        activity?.runOnUiThread {
            names.keys.forEach { findPreference<Preference>(it)?.summary = if (it == current) getString(R.string.current) else null }
        }
    }.start()
}
