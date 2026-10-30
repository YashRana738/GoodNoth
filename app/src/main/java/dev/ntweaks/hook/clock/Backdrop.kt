package dev.ntweaks.hook.clock

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.Log
import android.view.View
import dev.ntweaks.Keys

/**
 * What see-through digits show: the wallpaper behind the clock, blurred like frosted glass. In Nothing's
 * editor it's the preview's own image (it pans and can be a wallpaper not yet applied); on the lock screen a snapshot
 * of the wallpaper layer alone, taken once each time the screen wakes. Nothing's lock wallpaper is a live one with no
 * image to read, and the snapshot holds no notifications or clock: they're SystemUI's own windows, above it.
 */
object Backdrop {
    private var key: Any? = null
    private var small: Bitmap? = null
    @Volatile private var lock: Bitmap? = null
    @Volatile private var lastWpId: Pair<Int, Int>? = null
    @Volatile private var stale = true
    @Volatile private var taking = false
    @Volatile private var lastTry = 0L
    private var wpCheckedAt = 0L
    private var wpState: Pair<Pair<Int, Int>?, Boolean> = null to false
    private var lockFailed = false
    private val shots by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    /** The screen went off or to AOD: mark live wallpapers stale so the next settled wake refreshes them, and retry a failed snapshot. */
    fun asleep() { stale = true; lockFailed = false }

    /** Screen px per backdrop px for [blur] 0..100: the downscale is the blur. */
    fun down(blur: Int) = 2 + blur * 46 / 100

    /** A shader for clock [v]'s own coordinates with the wallpaper blurred by [blur] 0..100, or null when none can be read. */
    fun shader(v: View, blur: Int): Shader? {
        val down = down(blur)
        val screen = v.resources.displayMetrics.let { maxOf(it.widthPixels, v.rootView.width) to maxOf(it.heightPixels, v.rootView.height) }
        val (bmp, map, k) = DepthMask.editor(v, read = false, name = "wallpaper_image")?.let { Triple(it.bmp, floatArrayOf(it.sx, it.tx, it.sy, it.ty), it.key) }
            ?: lockWallpaper(v)?.let { b -> Triple(b, centreCrop(b, screen), System.identityHashCode(b)) }
            ?: return null
        // Screen to the clock's own coordinates, scale included: on AOD Nothing shrinks the small clock's layer.
        val toClock = Matrix().apply {
            val onScreen = DepthMask.locate(v)
            val inWindow = IntArray(2).also(v::getLocationInWindow)
            setTranslate((inWindow[0] - onScreen[0]).toFloat(), (inWindow[1] - onScreen[1]).toFloat())
            v.transformMatrixToLocal(this)
        }
        // Unblurred: the wallpaper itself at full resolution, mapped onto the clock; no copy.
        if (blur <= 0) return BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Matrix().apply { setTranslate(-map[1], -map[3]); postScale(1 / map[0], 1 / map[2]); postConcat(toClock) })
        }
        // Blurred off the main thread (a full-screen copy and scale, landing as a wake settles); the last one shows meanwhile.
        val want = k to down
        if (want != key && want != pending) {
            pending = want
            shots.execute {
                if (pending != want) return@execute // a newer one is queued
                val b = runCatching { blur(bmp, map, screen, down) }.onFailure { Log.e(Keys.TAG, "backdrop blur", it) }.getOrNull()
                v.post {
                    if (b != null && pending == want) { small = b; key = want }
                    if (pending == want) pending = null
                    v.invalidate()
                }
            }
        }
        val s = small ?: return null
        return BitmapShader(s, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR // a RuntimeShader input ignores the paint's filtering and samples nearest
            setLocalMatrix(Matrix().apply { setScale(screen.first / s.width.toFloat(), screen.second / s.height.toFloat()); postConcat(toClock) })
        }
    }

    @Volatile private var pending: Any? = null

    /**
     * The last wallpaper snapshot; when stale and the lock screen is fully awake ([FaceDrawHook.doze] == 0), a new
     * one is taken off the main thread and the clock redrawn with it. While transitioning to or from AOD the live
     * wallpaper surface is dimmed or zoomed, so the last settled snapshot is kept until the transition finishes.
     * For static wallpapers, snapshots are reused across wakes unless the wallpaper ID changed.
     */
    private fun lockWallpaper(v: View): Bitmap? {
        val settling = FaceDrawHook.doze(v) > 0.01f || kotlin.math.abs(v.translationY) >= 1f
        val now = android.os.SystemClock.uptimeMillis()
        // Binder calls: asked at most once a second, not on every frame of a wake or tilt.
        if (stale || now - wpCheckedAt > 1000) {
            wpCheckedAt = now
            wpState = runCatching {
                val wm = android.app.WallpaperManager.getInstance(v.context)
                (wm.getWallpaperId(android.app.WallpaperManager.FLAG_LOCK) to wm.getWallpaperId(android.app.WallpaperManager.FLAG_SYSTEM)) to (wm.wallpaperInfo != null)
            }.getOrDefault(null to false)
        }
        val (wpId, isLive) = wpState
        val changed = wpId != null && wpId != lastWpId
        val needShot = lock == null || changed || (stale && isLive)
        if (settling && needShot) v.postInvalidateDelayed(80)
        if (!settling && needShot && !taking && !lockFailed && now - lastTry > 500) {
            taking = true
            stale = false
            lastTry = now
            shots.execute {
                runCatching {
                    val wms = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null)!!
                    wms.javaClass.getMethod("screenshotWallpaper").invoke(wms) as Bitmap?
                }.onSuccess { b ->
                    // Null while the wallpaper isn't showing yet (just woken): try again on a later frame.
                    if (b != null) { lock = b; lastWpId = wpId; v.postInvalidate() } else { stale = true; v.postInvalidateDelayed(600) }
                    Log.i(Keys.TAG, "wallpaper snapshot ${b?.let { "${it.width}x${it.height} ${it.config}" }}")
                }.onFailure { if (!lockFailed) { lockFailed = true; Log.e(Keys.TAG, "wallpaper snapshot failed", it) } }
                taking = false
            }
        }
        return lock
    }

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
