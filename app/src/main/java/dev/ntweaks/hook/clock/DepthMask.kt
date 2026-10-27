package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.widget.ImageView
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * The wallpaper subject as Nothing cut it out for its depth effect. On the lock screen: an ImageView of the
 * subject (transparent elsewhere) laid over it by NTDepthEffectWallpaperController. In the NTweaks editor: the
 * copied cut-out at its display rect, under [previewRoot].
 */
object DepthMask {
    private var controller: WeakReference<Any>? = null
    private lateinit var viewField: java.lang.reflect.Field
    private var source: Bitmap? = null
    private var pixels: Bitmap? = null // software copy: the decoded bitmap may be HARDWARE, which can't be read

    var previewRoot: WeakReference<View>? = null
    private var preview: Bitmap? = null
    private val previewAt = Rect()

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass("com.nothing.wallpaper.NTDepthEffectWallpaperController")
        viewField = c.getDeclaredField("depthEffectWallpaperView").apply { isAccessible = true }
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { controller = WeakReference(chain.thisObject) } }
        }
    }

    fun setPreview(cutout: Bitmap?, at: Rect) {
        preview = cutout?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
        previewAt.set(at)
    }

    /** [v]'s top-left in display coordinates: on screen, or unscaled inside the editor preview. */
    fun locate(v: View): IntArray {
        val root = previewRoot?.get()
        var x = 0f
        var y = 0f
        var cur: View? = v
        while (root != null && cur != null && cur !== root) {
            x += cur.left + cur.translationX
            y += cur.top + cur.translationY
            cur = cur.parent as? View
        }
        return if (root != null && cur === root) intArrayOf(x.toInt(), y.toInt()) else IntArray(2).also(v::getLocationOnScreen)
    }

    private fun inPreview(v: View): Boolean {
        val root = previewRoot?.get() ?: return false
        return generateSequence(v.parent) { it.parent }.any { it === root }
    }

    /** Display y where the subject first appears below [fromY] within display columns [x0, x1) for clock [v]; null if none. */
    fun subjectTop(v: View, x0: Int, x1: Int, fromY: Int): Int? =
        if (inPreview(v)) previewTop(x0, x1, fromY) else screenTop(x0, x1, fromY)

    private fun previewTop(x0: Int, x1: Int, fromY: Int): Int? {
        val bmp = preview ?: return null
        if (previewAt.isEmpty) return null
        val sx = bmp.width / previewAt.width().toFloat()
        val sy = bmp.height / previewAt.height().toFloat()
        return scan(x0, x1, fromY, previewAt.bottom) { x, y ->
            val bx = ((x - previewAt.left) * sx).toInt(); val by = ((y - previewAt.top) * sy).toInt()
            bx in 0 until bmp.width && by in 0 until bmp.height && (bmp.getPixel(bx, by) ushr 24) > 128
        }
    }

    private fun screenTop(x0: Int, x1: Int, fromY: Int): Int? {
        val view = controller?.get()?.let { viewField.get(it) as ImageView? } ?: return null
        val bmp = readable((view.drawable as? BitmapDrawable)?.bitmap ?: return null)
        val loc = IntArray(2).also(view::getLocationOnScreen)
        val toBitmap = Matrix().also { view.imageMatrix.invert(it) }
        val pt = FloatArray(2)
        return scan(x0, x1, fromY, loc[1] + view.height) { x, y ->
            pt[0] = (x - loc[0]).toFloat(); pt[1] = (y - loc[1]).toFloat()
            toBitmap.mapPoints(pt)
            val bx = pt[0].toInt(); val by = pt[1].toInt()
            bx in 0 until bmp.width && by in 0 until bmp.height && (bmp.getPixel(bx, by) ushr 24) > 128
        }
    }

    // ponytail: 4 px sampling grid, plenty for a once-a-minute layout.
    private inline fun scan(x0: Int, x1: Int, fromY: Int, bottom: Int, opaque: (Int, Int) -> Boolean): Int? {
        var best: Int? = null
        for (x in x0 until x1 step 4) {
            var y = fromY
            while (y < (best ?: bottom)) {
                if (opaque(x, y)) { best = y; break }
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
