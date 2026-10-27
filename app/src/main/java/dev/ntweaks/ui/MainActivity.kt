package dev.ntweaks.ui

import android.content.Context
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import dev.ntweaks.App
import dev.ntweaks.R
import dev.ntweaks.Root
import io.github.libxposed.service.XposedService

class MainActivity : AppCompatActivity() {
    private val onService: (XposedService?) -> Unit = { s ->
        runOnUiThread {
            findViewById<View>(R.id.banner).visibility = if (s == null) View.VISIBLE else View.GONE
            supportFragmentManager.beginTransaction().replace(R.id.container, SettingsFragment()).commitAllowingStateLoss()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        App.addServiceListener(onService)
    }

    override fun onDestroy() {
        App.removeServiceListener(onService)
        super.onDestroy()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, R.string.restart_systemui, 0, R.string.restart_systemui)
        menu.add(0, R.string.feature_status, 0, R.string.feature_status)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.string.restart_systemui -> Thread {
                val r = Root.run("killall com.android.systemui")
                if (r.code != 0) runOnUiThread { Toast.makeText(this, "su failed (${r.code}): ${r.out}", Toast.LENGTH_LONG).show() }
            }.start()
            R.string.feature_status -> {
                val failed = getSharedPreferences("status", Context.MODE_PRIVATE).all
                    .filterValues { (it as String).isNotEmpty() }
                    .map { (pkg, ids) -> "$pkg: $ids" }
                AlertDialog.Builder(this)
                    .setTitle(R.string.feature_status)
                    .setMessage(if (failed.isEmpty()) getString(R.string.all_active) else getString(R.string.unsupported) + "\n\n" + failed.joinToString("\n"))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }
}
