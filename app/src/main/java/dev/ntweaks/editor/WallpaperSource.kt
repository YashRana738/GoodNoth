package dev.ntweaks.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import dev.ntweaks.Root
import java.io.File

/** The user's lock wallpaper and Nothing's subject cut-out, copied with root into the app cache. */
object WallpaperSource {
    /** [depth]: Nothing's depth effect is on, so the cut-out is drawn over the clock. */
    class Result(val wallpaper: Bitmap?, val cutout: Bitmap?, val depth: Boolean, val error: String?)

    /** Nothing's live wallpaper: photo [image], scaled by [scale], cropped to [left]..[bottom] (the cut-out's frame). */
    data class Effect(val image: String, val scale: Float, val left: Int, val top: Int, val right: Int, val bottom: Int)

    private const val DIR = "/data/system/users/0"
    private const val NOTHING = "/data/user/0/com.nothing.wallpaper"
    // The cropped files first: they are what the lock screen shows; the _orig ones are uncropped sources.
    private val WALLPAPERS = listOf("wallpaper_lock", "wallpaper", "wallpaper_lock_orig", "wallpaper_orig")

    /** Reads `lock_live_effect_info` from the Wallpaper app's wallpaper-nobackup.xml. */
    fun lockEffect(prefsXml: String): Effect? {
        val json = Regex("name=\"lock_live_effect_info\">([^<]*)<").find(prefsXml)?.groupValues?.get(1)?.replace("&quot;", "\"") ?: return null
        val image = Regex("\"image\":\"(\\d+)\"").find(json)?.groupValues?.get(1) ?: return null
        val scope = Regex("\"scope\":\"([^\"]*)\"").find(json)?.groupValues?.get(1)?.split("*|*") ?: return null
        val scale = scope.getOrNull(0)?.toFloatOrNull() ?: return null
        val rect = scope.getOrNull(1)?.split(' ')?.mapNotNull(String::toIntOrNull)?.takeIf { it.size == 4 } ?: return null
        return Effect(image, scale, rect[0], rect[1], rect[2], rect[3])
    }

    /** Blocking (root shell): call off the main thread. */
    fun copy(context: Context): Result {
        val wall = File(context.cacheDir, "lock_wallpaper")
        val photo = File(context.cacheDir, "lock_photo")
        val cut = File(context.cacheDir, "depth_cutout")
        val uid = context.applicationInfo.uid
        fun own(vararg f: File) = f.joinToString("; ") { "chown $uid:$uid '$it' 2>/dev/null; chmod 600 '$it' 2>/dev/null" }
        val r = Root.run(
            "rm -f '$wall' '$photo' '$cut'; " +
                "for f in ${WALLPAPERS.joinToString(" ")}; do [ -s $DIR/\$f ] && cp $DIR/\$f '$wall' && break; done; " +
                "[ -s $DIR/depth_effect_wallpaper ] && cp $DIR/depth_effect_wallpaper '$cut'; " +
                "${own(wall, cut)}; echo depth=\$(settings get secure depth_effect_state); cat $NOTHING/shared_prefs/wallpaper-nobackup.xml 2>/dev/null; true",
        )
        val depth = "depth=1" in r.out
        val cutout = cut.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        var wallpaper = wall.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        // Nothing's Atmosphere live wallpaper leaves no file in DIR: rebuild its frame from the photo it keeps.
        val effect = if (wallpaper == null) lockEffect(r.out) else null
        if (effect != null) {
            Root.run("cp $NOTHING/effect/origin_${effect.image}.1 '$photo' && ${own(photo)}")
            wallpaper = photo.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.let { frame(it, effect) }
        }
        val error = when {
            r.code != 0 -> "su failed (${r.code}): ${r.out.take(200)}"
            wallpaper == null -> "no lock wallpaper found"
            else -> null
        }
        return Result(wallpaper, cutout, depth, error)
    }

    private fun frame(photo: Bitmap, e: Effect): Bitmap {
        val out = Bitmap.createBitmap(e.right - e.left, e.bottom - e.top, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply { setScale(e.scale, e.scale); postTranslate(-e.left.toFloat(), -e.top.toFloat()) }
        Canvas(out).drawBitmap(photo, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }
}
