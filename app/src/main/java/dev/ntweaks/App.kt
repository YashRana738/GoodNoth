package dev.ntweaks

import android.app.Application
import android.app.WallpaperManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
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
        // The palette comes from the wallpaper itself: Nothing's default system theme is a grey (monochrome) preset.
        val seed = runCatching {
            WallpaperManager.getInstance(this).let { it.getWallpaperColors(WallpaperManager.FLAG_LOCK) ?: it.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }
                ?.primaryColor?.toArgb()
        }.getOrNull()
        DynamicColors.applyToActivitiesIfAvailable(this,
            DynamicColorsOptions.Builder().apply { if (seed != null) setContentBasedSource(seed) }.build())
        XposedServiceHelper.registerListener(this)
    }

    override fun onServiceBind(service: XposedService) {
        App.service = service
        listeners.forEach { it(service) }
    }

    override fun onServiceDied(service: XposedService) {
        App.service = null
        listeners.forEach { it(null) }
    }
}
