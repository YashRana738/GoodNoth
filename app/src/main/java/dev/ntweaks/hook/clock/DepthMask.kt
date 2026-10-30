package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import android.view.View
import android.widget.ImageView
import dev.ntweaks.Keys
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * The wallpaper subject as Nothing cut it out for its depth effect. On the lock screen: an ImageView of the
 * subject (transparent elsewhere) laid over it by NTDepthEffectWallpaperController. In Nothing's editor: the
 * `wallpaper_depth_image` SubsamplingScaleImageView over the preview, which pans and zooms with the wallpaper.
 * Elsewhere (the editor's carousel cards, a wake before the depth view shows) the subject Nothing stored
 * (`depth_effect_wallpaper`) stands in, but only while depth is on: with it off that file can be a cut-out of an
 * earlier wallpaper, and Warp would bend the digits round a subject that isn't there. No subject, no warp.
 */
object DepthMask {
    private var controller: WeakReference<Any>? = null
    private lateinit var viewField: java.lang.reflect.Field
    private var source: Bitmap? = null
    private var pixels: Bitmap? = null // software copy: the decoded bitmap may be HARDWARE, which can't be read

    /** The subject bitmap and its display -> bitmap mapping: bx = x * sx + tx, by = y * sy + ty. */
    class Layer(val bmp: Bitmap, val sx: Float, val tx: Float, val sy: Float, val ty: Float, val key: Triple<Int, Int, Int>)

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass("com.nothing.wallpaper.NTDepthEffectWallpaperController")
        viewField = c.getDeclaredField("depthEffectWallpaperView").apply { isAccessible = true }
        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain -> chain.proceed().also { controller = WeakReference(chain.thisObject) } }
        }
        // Nothing reloads the subject when it's saved again (same wallpaper, new cut-out): so does the stored copy.
        m.hook(c.getDeclaredMethod("updateDepthEffectWallpaper")).intercept { chain -> storedId = Int.MIN_VALUE; chain.proceed() }
    }

    /** [v]'s top-left on screen. */
    fun locate(v: View): IntArray = IntArray(2).also(v::getLocationOnScreen)

    /** Identity and display position of the subject layer [v] would warp around; changes mean measure again. */
    fun maskKey(v: View): Triple<Int, Int, Int>? = layer(v, read = false)?.key

    /**
     * Display y where the subject first appears in [fromY, toY) within display columns [x0, x1) for clock [v];
     * null if none. [toY] is the clock's bottom: a digit can't grow past it, so nothing lower is read.
     */
    fun subjectTop(v: View, x0: Int, x1: Int, fromY: Int, toY: Int): Int? {
        val l = layer(v, read = true) ?: return null
        return firstOpaque(l.bmp, l.sx, l.tx, l.sy, l.ty, x0, x1, fromY, toY)
    }

    private fun layer(v: View, read: Boolean): Layer? =
        lockScreen(read) ?: editor(v, read) ?: if (editing(v)) null else stored(v, read)

    /** [v] is in the editor's preview, whose depth image shows exactly when depth is on for the wallpaper it previews. */
    private fun editing(v: View) =
        v.resources.getIdentifier("wallpaper_depth_image", "id", "com.nothing.wallpaper").let { it != 0 && v.rootView.findViewById<View>(it) != null }

    private var storedBitmap: Bitmap? = null
    private var storedId = Int.MIN_VALUE
    private var storedChecked = 0L

    // ponytail: reads the file on the UI thread when the lock wallpaper changes (checked every 5 s); move off it if that janks
    /** The subject stored for the lock wallpaper, laid out as SystemUI lays its depth view: 1:1, centred on the screen. */
    private fun stored(v: View, read: Boolean): Layer? = runCatching {
        if (android.provider.Settings.Secure.getInt(v.context.contentResolver, DEPTH_STATE, 0) != 1) return null
        val wm = android.app.WallpaperManager.getInstance(v.context)
        val now = android.os.SystemClock.uptimeMillis()
        if (now - storedChecked > 5000) {
            storedChecked = now
            val id = wm.getWallpaperId(android.app.WallpaperManager.FLAG_LOCK)
            if (id != storedId || storedBitmap == null) {
                storedId = id
                storedBitmap = wm.javaClass.getMethod("getDepthEffectWallpaperBitmapAsUser", Int::class.java, Boolean::class.java)
                    .invoke(wm, android.os.Process.myUid() / 100000, false) as Bitmap?
                Log.i(Keys.TAG, "stored depth subject for wallpaper $id: ${storedBitmap?.let { "${it.width}x${it.height}" }}")
            }
        }
        val src = storedBitmap ?: return null
        val metrics = v.resources.displayMetrics
        val screenW = maxOf(metrics.widthPixels, v.rootView.width)
        val screenH = maxOf(metrics.heightPixels, v.rootView.height)
        // NTDepthEffectWallpaperController.getDepthEffectWallpaperPosition: a larger subject is shifted by this much.
        val big = src.width > screenW && src.height > screenH
        val x = if (big) (screenW * 0.1 / 2).toInt() else 0
        val y = if (big) (src.height - screenH) / 2 else 0
        Layer(if (read) readable(src, v) else src, 1f, x.toFloat(), 1f, y.toFloat(), Triple(System.identityHashCode(src), -x, -y))
    }.onFailure { if (!storedFailed) { storedFailed = true; Log.e(Keys.TAG, "stored depth subject", it) } }.getOrNull()
    private var storedFailed = false
    private const val DEPTH_STATE = "depth_effect_state" // Nothing's depth effect: 1 on

    private fun lockScreen(read: Boolean): Layer? {
        val view = controller?.get()?.let { viewField.get(it) as ImageView? }?.takeIf { it.isShown && it.width > 0 && it.height > 0 } ?: return null
        val src = (view.drawable as? BitmapDrawable)?.bitmap ?: return null
        val loc = IntArray(2).also(view::getLocationOnScreen)
        val key = Triple(System.identityHashCode(src), loc[0], loc[1])
        val bmp = if (read) readable(src, view) else src
        // FIT_XY (what Nothing uses) stretches the bitmap over the view; other scale types go through imageMatrix.
        val m = FloatArray(9)
        if (view.scaleType == ImageView.ScaleType.FIT_XY) {
            m[Matrix.MSCALE_X] = bmp.width / view.width.toFloat(); m[Matrix.MSCALE_Y] = bmp.height / view.height.toFloat()
        } else Matrix().also { view.imageMatrix.invert(it) }.getValues(m)
        val sx = m[Matrix.MSCALE_X]; val sy = m[Matrix.MSCALE_Y]
        return Layer(bmp, sx, m[Matrix.MTRANS_X] - loc[0] * sx, sy, m[Matrix.MTRANS_Y] - loc[1] * sy, key)
    }

    // SubsamplingScaleImageView's own fields (the library keeps its names): source = (view - vTranslate) / scale.
    private var ssiv: List<java.lang.reflect.Field>? = null

    /** The editor's subject, while its depth preview shows over clock [v]'s preview; [name] picks another of its images. */
    fun editor(v: View, read: Boolean, name: String = "wallpaper_depth_image"): Layer? {
        val id = v.resources.getIdentifier(name, "id", "com.nothing.wallpaper").takeIf { it != 0 } ?: return null
        val view = v.rootView.findViewById<View>(id)?.takeIf { it.isShown && it.width > 0 && it.height > 0 } ?: return null
        val (bitmapF, scaleF, transF) = ssiv ?: generateSequence<Class<*>>(view.javaClass) { it.superclass }
            .first { it.name == "com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView" }
            .let { c -> listOf("bitmap", "scale", "vTranslate").map { c.getDeclaredField(it).apply { isAccessible = true } } }
            .also { ssiv = it }
        val src = bitmapF.get(view) as Bitmap? ?: return null
        val scale = scaleF.getFloat(view).takeIf { it > 0f } ?: return null
        val t = transF.get(view) as android.graphics.PointF? ?: return null
        val loc = IntArray(2).also(view::getLocationOnScreen)
        val key = Triple(System.identityHashCode(src) xor scale.toBits(), Math.round(loc[0] + t.x), Math.round(loc[1] + t.y))
        val bmp = if (read) readable(src, view) else src
        val s = 1f / scale
        return Layer(bmp, s, -(loc[0] + t.x) * s, s, -(loc[1] + t.y) * s, key)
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

    private fun readable(b: Bitmap, view: View): Bitmap {
        if (b !== source) {
            source = b
            val loc = IntArray(2).also(view::getLocationOnScreen)
            Log.i(Keys.TAG, "depth view ${view.javaClass.simpleName} rect=${loc[0]},${loc[1]},${loc[0] + view.width},${loc[1] + view.height} bitmap=${b.width}x${b.height}")
            pixels = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        }
        return pixels!!
    }
}
