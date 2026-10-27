package dev.ntweaks.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.ntweaks.Root
import java.io.File

/** The user's lock wallpaper and Nothing's subject cut-out, copied with root into the app cache. */
object WallpaperSource {
    class Result(val wallpaper: Bitmap?, val cutout: Bitmap?, val error: String?)

    private const val DIR = "/data/system/users/0"
    // The cropped files first: they are what the lock screen shows; the _orig ones are uncropped sources.
    private val WALLPAPERS = listOf("wallpaper_lock", "wallpaper", "wallpaper_lock_orig", "wallpaper_orig")

    /** Blocking (root shell): call off the main thread. */
    fun copy(context: Context): Result {
        val wall = File(context.cacheDir, "lock_wallpaper")
        val cut = File(context.cacheDir, "depth_cutout")
        val uid = context.applicationInfo.uid
        val pick = WALLPAPERS.joinToString(" ")
        val r = Root.run(
            "rm -f '$wall' '$cut'; " +
                "for f in $pick; do [ -s $DIR/\$f ] && cp $DIR/\$f '$wall' && break; done; " +
                "[ -s $DIR/depth_effect_wallpaper ] && cp $DIR/depth_effect_wallpaper '$cut'; " +
                "chown $uid:$uid '$wall' '$cut' 2>/dev/null; chmod 600 '$wall' '$cut' 2>/dev/null; true",
        )
        val wallpaper = wall.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val cutout = cut.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val error = when {
            r.code != 0 -> "su failed (${r.code}): ${r.out}"
            wallpaper == null -> "no lock wallpaper found in $DIR"
            else -> null
        }
        return Result(wallpaper, cutout, error)
    }
}
