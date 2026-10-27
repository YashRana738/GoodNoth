package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import android.view.View
import android.widget.ImageView
import dev.ntweaks.Keys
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

    /** Identity and display position of the subject layer [v] would warp around; changes mean measure again. */
    fun maskKey(v: View): Triple<Int, Int, Int>? {
        if (inPreview(v)) return preview?.let { Triple(System.identityHashCode(it), previewAt.left, previewAt.top) }
        val view = controller?.get()?.let { viewField.get(it) as ImageView? } ?: return null
        val bmp = (view.drawable as? BitmapDrawable)?.bitmap ?: return null
        val loc = IntArray(2).also(view::getLocationOnScreen)
        return Triple(System.identityHashCode(bmp), loc[0], loc[1])
    }

    private fun inPreview(v: View): Boolean {
        val root = previewRoot?.get() ?: return false
        return generateSequence(v.parent) { it.parent }.any { it === root }
    }

    /**
     * Display y where the subject first appears in [fromY, toY) within display columns [x0, x1) for clock [v];
     * null if none. [toY] is the clock's bottom: a digit can't grow past it, so nothing lower is read.
     */
    fun subjectTop(v: View, x0: Int, x1: Int, fromY: Int, toY: Int): Int? =
        if (inPreview(v)) previewTop(x0, x1, fromY, toY) else screenTop(x0, x1, fromY, toY)

    private fun previewTop(x0: Int, x1: Int, fromY: Int, toY: Int): Int? {
        val bmp = preview ?: return null
        if (previewAt.isEmpty) return null
        val sx = bmp.width / previewAt.width().toFloat()
        val sy = bmp.height / previewAt.height().toFloat()
        return firstOpaque(bmp, sx, -previewAt.left * sx, sy, -previewAt.top * sy, x0, x1, fromY, toY)
    }

    private fun screenTop(x0: Int, x1: Int, fromY: Int, toY: Int): Int? {
        val view = controller?.get()?.let { viewField.get(it) as ImageView? } ?: return null
        val bmp = readable((view.drawable as? BitmapDrawable)?.bitmap ?: return null, view)
        val loc = IntArray(2).also(view::getLocationOnScreen)
        // FIT_XY (what Nothing uses) stretches the bitmap over the view; other scale types go through imageMatrix.
        val m = FloatArray(9)
        if (view.scaleType == ImageView.ScaleType.FIT_XY) {
            m[Matrix.MSCALE_X] = bmp.width / view.width.toFloat(); m[Matrix.MSCALE_Y] = bmp.height / view.height.toFloat()
        } else Matrix().also { view.imageMatrix.invert(it) }.getValues(m)
        val sx = m[Matrix.MSCALE_X]; val sy = m[Matrix.MSCALE_Y]
        return firstOpaque(bmp, sx, m[Matrix.MTRANS_X] - loc[0] * sx, sy, m[Matrix.MTRANS_Y] - loc[1] * sy, x0, x1, fromY, toY)
    }

    /**
     * First display y in [fromY, toY) where [bmp] is opaque in display columns [x0, x1), with display -> bitmap
     * mapping bx = x * sx + tx, by = y * sy + ty. Reads one pixel column per call; every 2nd column is enough.
     */
    private fun firstOpaque(bmp: Bitmap, sx: Float, tx: Float, sy: Float, ty: Float, x0: Int, x1: Int, fromY: Int, toY: Int): Int? {
        val top = (fromY * sy + ty).toInt().coerceIn(0, bmp.height)
        val bottom = (toY * sy + ty).toInt().coerceIn(0, bmp.height)
        if (bottom <= top) return null
        val column = IntArray(bottom - top)
        var best = bottom
        for (x in x0 until x1 step 2) {
            val bx = (x * sx + tx).toInt()
            if (bx !in 0 until bmp.width || best <= top) continue
            bmp.getPixels(column, 0, 1, bx, top, 1, best - top) // only the rows above the best so far
            for (r in 0 until best - top) if ((column[r] ushr 24) > 64) { best = top + r; break }
        }
        return if (best < bottom) ((best - ty) / sy).toInt() else null
    }

    private fun readable(b: Bitmap, view: ImageView): Bitmap {
        if (b !== source) {
            source = b
            // The NTweaks editor places its copy of the cut-out with the same geometry.
            val loc = IntArray(2).also(view::getLocationOnScreen)
            val mv = FloatArray(9).also(view.imageMatrix::getValues)
            Log.i(Keys.TAG, "depth view rect=${loc[0]},${loc[1]},${loc[0] + view.width},${loc[1] + view.height} " +
                "scaleType=${view.scaleType} matrix=${mv.joinToString(",")} bitmap=${b.width}x${b.height}")
            pixels = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        }
        return pixels!!
    }
}
