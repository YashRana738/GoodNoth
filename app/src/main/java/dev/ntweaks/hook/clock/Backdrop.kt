package dev.ntweaks.hook.clock

import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.View

/**
 * What see-through digits show: the wallpaper behind the clock, blurred like frosted glass. In Nothing's
 * editor it's the preview's own image (it pans and can be a wallpaper not yet applied); elsewhere the lock wallpaper,
 * centre-cropped to the screen as it's shown.
 */
object Backdrop {
    private var key: Any? = null
    private var small: Bitmap? = null
    private var lock: Bitmap? = null
    private var lockId = Int.MIN_VALUE
    private var lockChecked = 0L

    /** Screen px per backdrop px for [blur] 0..100: the downscale is the blur. */
    fun down(blur: Int) = 2 + blur * 46 / 100

    /** A shader for clock [v]'s own coordinates with the wallpaper blurred by [blur] 0..100, or null when none can be read. */
    fun shader(v: View, blur: Int): Shader? {
        val down = down(blur)
        val screen = v.resources.displayMetrics.let { maxOf(it.widthPixels, v.rootView.width) to maxOf(it.heightPixels, v.rootView.height) }
        val (bmp, map, k) = DepthMask.editor(v, read = false, name = "wallpaper_image")?.let { Triple(it.bmp, floatArrayOf(it.sx, it.tx, it.sy, it.ty), it.key) }
            ?: lockWallpaper(v, screen)?.let { b -> Triple(b, centreCrop(b, screen), System.identityHashCode(b)) }
            ?: return null
        val loc = DepthMask.locate(v)
        // Unblurred: the wallpaper itself at full resolution, mapped onto the clock; no copy.
        if (blur <= 0) return BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Matrix().apply { setTranslate(-map[1], -map[3]); postScale(1 / map[0], 1 / map[2]); postTranslate(-loc[0].toFloat(), -loc[1].toFloat()) })
        }
        if (k to down != key || small == null) {
            small = blur(bmp, map, screen, down)
            key = k to down
        }
        return BitmapShader(small!!, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR // a RuntimeShader input ignores the paint's filtering and samples nearest
            setLocalMatrix(Matrix().apply { setScale(screen.first / small!!.width.toFloat(), screen.second / small!!.height.toFloat()); postTranslate(-loc[0].toFloat(), -loc[1].toFloat()) })
        }
    }

    // ponytail: decodes on the UI thread when the wallpaper changes (checked every 5 s); move off it if that janks
    private fun lockWallpaper(v: View, screen: Pair<Int, Int>): Bitmap? = runCatching {
        val wm = WallpaperManager.getInstance(v.context)
        val now = SystemClock.uptimeMillis()
        if (lock == null || now - lockChecked > 5000) {
            lockChecked = now
            val id = wm.getWallpaperId(WallpaperManager.FLAG_LOCK).takeIf { it > 0 } ?: wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            if (id != lockId || lock == null) {
                val d = wm.getDrawable(WallpaperManager.FLAG_LOCK) ?: wm.getDrawable(WallpaperManager.FLAG_SYSTEM)
                lock = (d as? BitmapDrawable)?.bitmap
                lockId = id
            }
        }
        lock
    }.getOrNull()

    /** Display -> bitmap (sx, tx, sy, ty) for [b] centre-cropped over [screen]. */
    private fun centreCrop(b: Bitmap, screen: Pair<Int, Int>): FloatArray {
        val c = maxOf(screen.first / b.width.toFloat(), screen.second / b.height.toFloat())
        return floatArrayOf(1 / c, -(screen.first - b.width * c) / 2 / c, 1 / c, -(screen.second - b.height * c) / 2 / c)
    }

    /** The screen as [b] covers it ([map] display -> bitmap), at 1/[down] size, halved step by step so it blurs smoothly. */
    private fun blur(b: Bitmap, map: FloatArray, screen: Pair<Int, Int>, down: Int): Bitmap {
        val src = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        var w = screen.first / 2
        var h = screen.second / 2
        var out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // bitmap -> half-size screen: undo display -> bitmap, then halve
        val m = Matrix().apply { setTranslate(-map[1], -map[3]); postScale(1 / (map[0] * 2), 1 / (map[2] * 2)) }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        while (w / 2 >= screen.first / down) {
            w /= 2; h /= 2
            out = Bitmap.createScaledBitmap(out, w, h, true)
        }
        return Bitmap.createScaledBitmap(out, screen.first / down, screen.second / down, true)
    }
}
