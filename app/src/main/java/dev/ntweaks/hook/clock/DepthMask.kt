package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.widget.ImageView
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * The wallpaper subject as Nothing cut it out for its depth effect: an ImageView of the subject (transparent
 * elsewhere) laid over the lock screen by NTDepthEffectWallpaperController. SystemUI only.
 */
object DepthMask {
    private var controller: WeakReference<Any>? = null
    private lateinit var viewField: java.lang.reflect.Field
    private var source: Bitmap? = null
    private var pixels: Bitmap? = null // software copy: the decoded bitmap may be HARDWARE, which can't be read

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass("com.nothing.wallpaper.NTDepthEffectWallpaperController")
        viewField = c.getDeclaredField("depthEffectWallpaperView").apply { isAccessible = true }
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { controller = WeakReference(chain.thisObject) } }
        }
    }

    /** Screen y where the subject first appears below [fromY] within screen columns [x0, x1); null if none. */
    fun subjectTop(x0: Int, x1: Int, fromY: Int): Int? {
        val view = controller?.get()?.let { viewField.get(it) as ImageView? } ?: return null
        val bmp = readable((view.drawable as? BitmapDrawable)?.bitmap ?: return null)
        val loc = IntArray(2).also(view::getLocationOnScreen)
        val toBitmap = Matrix().also { view.imageMatrix.invert(it) }
        val pt = FloatArray(2)
        var best: Int? = null
        val bottom = loc[1] + view.height
        // ponytail: 4 px sampling grid, plenty for a once-a-minute layout.
        for (x in x0 until x1 step 4) {
            var y = fromY
            while (y < (best ?: bottom)) {
                pt[0] = (x - loc[0]).toFloat(); pt[1] = (y - loc[1]).toFloat()
                toBitmap.mapPoints(pt)
                val bx = pt[0].toInt(); val by = pt[1].toInt()
                if (bx in 0 until bmp.width && by in 0 until bmp.height && (bmp.getPixel(bx, by) ushr 24) > 128) { best = y; break }
                y += 4
            }
        }
        return best
    }

    private fun readable(b: Bitmap): Bitmap {
        if (b !== source) {
            source = b
            pixels = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        }
        return pixels!!
    }
}
