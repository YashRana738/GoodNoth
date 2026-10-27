package dev.ntweaks.editor

import android.graphics.Bitmap
import android.system.Os
import dev.ntweaks.hook.clock.GlassSource
import dev.ntweaks.render.GlassMath
import io.github.libxposed.service.XposedService
import java.io.FileOutputStream

/** Saves the lock wallpaper frame glass digits are filled with, for SystemUI to read (GlassSource). */
object GlassFrame {
    /** Blocking. [frame] is the wallpaper at display size; stored at 1/8, which glass blurs anyway. */
    fun write(service: XposedService, frame: Bitmap) {
        val (w, h) = GlassMath.reduce(frame.width, frame.height, 8)
        val small = Bitmap.createScaledBitmap(frame, w, h, true)
        service.openRemoteFile(GlassSource.FILE).use { pfd ->
            Os.ftruncate(pfd.fileDescriptor, 0)
            FileOutputStream(pfd.fileDescriptor).use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
