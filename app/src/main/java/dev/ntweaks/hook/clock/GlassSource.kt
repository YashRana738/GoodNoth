package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.ntweaks.render.GlassMath
import io.github.libxposed.api.XposedInterface

/**
 * The lock wallpaper frame glass digits are filled with. GoodNoth writes it (1/8 of the screen) to the remote file
 * [FILE] on Done and bumps glass_version; the editor sets [override] to its own full-size frame instead.
 */
object GlassSource {
    const val FILE = "glass_frame.png"

    @Volatile var override: Bitmap? = null
    private var overrideFrom: Bitmap? = null
    private var overrideSmall: Bitmap? = null
    private var version = Long.MIN_VALUE
    private var cached: Bitmap? = null

    /** The frame shrunk to 1/24 of the screen, or null when there is none. */
    @Synchronized
    fun frame(m: XposedInterface?, version: Long): Bitmap? {
        override?.let { full ->
            if (full !== overrideFrom) { overrideFrom = full; overrideSmall = shrink(full, 24) }
            return overrideSmall
        }
        if (version != this.version) {
            this.version = version
            cached = runCatching { m?.openRemoteFile(FILE)?.use { BitmapFactory.decodeFileDescriptor(it.fileDescriptor) } }
                .getOrNull()?.let { shrink(it, 3) }
        }
        return cached
    }

    private fun shrink(b: Bitmap, factor: Int): Bitmap {
        val (w, h) = GlassMath.reduce(b.width, b.height, factor)
        return Bitmap.createScaledBitmap(b, w, h, true)
    }
}
