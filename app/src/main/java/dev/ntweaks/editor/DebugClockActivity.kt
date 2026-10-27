package dev.ntweaks.editor

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import dev.ntweaks.App
import dev.ntweaks.Keys

/**
 * Temporary (removed by the editor task): shows two real clocks built in this process, and writes one remote
 * pref from extras, e.g. `--es key clock_scale --ef fvalue 1.5`.
 */
class DebugClockActivity : Activity() {
    private val onService: (io.github.libxposed.service.XposedService?) -> Unit = { s ->
        val key = intent.getStringExtra("key")
        if (s != null && key != null) {
            val e = s.getRemotePreferences(Keys.PREFS_GROUP).edit()
            val x = intent.extras!!
            when {
                x.containsKey("fvalue") -> e.putFloat(key, x.getFloat("fvalue"))
                x.containsKey("ivalue") -> e.putInt(key, x.getInt("ivalue"))
                x.containsKey("bvalue") -> e.putBoolean(key, x.getBoolean("bvalue"))
                else -> e.putString(key, x.getString("svalue"))
            }
            e.apply()
            Log.i(Keys.TAG, "debug pref $key set")
        }
        if (s != null) runOnUiThread { show(s.getRemotePreferences(Keys.PREFS_GROUP)) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.addServiceListener(onService)
    }

    override fun onDestroy() {
        App.removeServiceListener(onService)
        super.onDestroy()
    }

    private fun show(prefs: android.content.SharedPreferences) {
        val root = FrameLayout(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
        if (!ClockHost.load(this, prefs, root)) return
        listOf("NSEGMENTS", "NTWEAKS_DEPTH").forEach { id ->
            ClockHost.create(id)?.let { col.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
        }
        Log.i(Keys.TAG, "debug clocks: ${col.childCount}")
    }
}
