package dev.ntweaks

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Stores, per hooked package, the feature IDs that failed to install. */
class StatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra(Keys.EXTRA_PKG) ?: return
        val failed = intent.getStringArrayExtra(Keys.EXTRA_FAILED).orEmpty()
        context.getSharedPreferences("status", Context.MODE_PRIVATE).edit()
            .putString(pkg, failed.joinToString(","))
            .apply()
    }
}
