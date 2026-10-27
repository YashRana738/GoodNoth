package dev.ntweaks

import android.app.Application
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.CopyOnWriteArraySet

class App : Application(), XposedServiceHelper.OnServiceListener {

    companion object {
        @Volatile
        var service: XposedService? = null
            private set
        private val listeners = CopyOnWriteArraySet<(XposedService?) -> Unit>()

        fun addServiceListener(listener: (XposedService?) -> Unit) {
            listeners.add(listener)
            listener(service)
        }

        fun removeServiceListener(listener: (XposedService?) -> Unit) {
            listeners.remove(listener)
        }
    }

    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(this)
    }

    override fun onServiceBind(service: XposedService) {
        App.service = service
        if (BuildConfig.DEBUG) { // TEMP (Task 2): seed a pattern until the settings UI exists
            service.getRemotePreferences(Keys.PREFS_GROUP).edit().putString(Keys.SB_CLOCK_PATTERN, "HH:mm:ss").apply()
        }
        listeners.forEach { it(service) }
    }

    override fun onServiceDied(service: XposedService) {
        App.service = null
        listeners.forEach { it(null) }
    }
}
