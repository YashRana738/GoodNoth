package dev.ntweaks

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fabricated overlays made through `su` belong to com.android.shell, and Android deletes those at boot.
 * Remember each one's command and re-run them all from BOOT_COMPLETED.
 */
object Fabricated {
    private fun prefs(c: Context) = c.getSharedPreferences("fabricated", Context.MODE_PRIVATE)

    fun apply(c: Context, name: String, cmd: String): Root.Result =
        Root.run(cmd).also { if (it.code == 0) prefs(c).edit().putString(name, cmd).apply() }

    fun reapplyAll(c: Context) = prefs(c).all.values.forEach { Root.run(it as String) }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val done = goAsync()
        Thread { try { Fabricated.reapplyAll(context) } finally { done.finish() } }.start()
    }
}
