package dev.ntweaks.clock

import dev.ntweaks.Keys

/** Where a clock font comes from: NTweaks' assets, /system/fonts, or a file the user imported. */
sealed interface FontSpec {
    data class Bundled(val name: String) : FontSpec
    data class System(val file: String) : FontSpec
    data class Imported(val name: String) : FontSpec

    fun encode(): String = when (this) {
        is Bundled -> "bundled:$name"
        is System -> "system:$file"
        is Imported -> "file:$name"
    }

    companion object {
        val DEFAULT = Bundled("InterTight")

        fun parse(s: String?): FontSpec {
            val (kind, value) = s?.split(':', limit = 2)?.takeIf { it.size == 2 && it[1].isNotEmpty() } ?: return DEFAULT
            return when (kind) {
                "bundled" -> Bundled(value)
                "system" -> System(value)
                "file" -> Imported(value)
                else -> DEFAULT
            }
        }
    }
}

/** The lock screen clock's layout and look, read from the remote prefs; anything missing or invalid is the default. */
data class ClockStyle(
    val scale: Float, val dx: Float, val dy: Float,
    val font: FontSpec, val weight: Int,
    val warp: Boolean, val gapDp: Int,
    val anim: String, val hideWidgets: String,
    val width: Float = 1f,
) {
    companion object {
        private val ANIMS = setOf("none", "slide", "fade", "roll", "blur")
        private val WIDGETS = setOf("auto", "on", "off")

        fun read(all: Map<String, *>, face: String?): ClockStyle {
            fun float(k: String, def: Float, lo: Float, hi: Float) = (all[k] as? Float)?.takeIf { it in lo..hi } ?: def
            fun int(k: String, def: Int, lo: Int, hi: Int) = (all[k] as? Int)?.takeIf { it in lo..hi } ?: def
            // This face's own size/position; the bare keys predate per-face layout and were set on Depth.
            fun layout(k: String, def: Float, lo: Float, hi: Float) = (all[Keys.perFace(k, face)] as? Float)?.takeIf { it in lo..hi }
                ?: if (face == FaceList.DEPTH || face == null) float(k, def, lo, hi) else def
            fun choice(k: String, def: String, of: Set<String>) = (all[k] as? String)?.takeIf { it in of } ?: def
            return ClockStyle(
                // Wider than the editor's limits (0.5..3x, 0.3..1 wide): its rubber band briefly goes past them.
                scale = layout(Keys.CLOCK_SCALE, if (face == FaceList.DEPTH) 2.2f else 1.0f, 0.25f, 4f),
                dx = layout(Keys.CLOCK_DX, 0f, -0.5f, 0.5f),
                dy = layout(Keys.CLOCK_DY, 0f, -0.5f, 0.5f),
                font = FontSpec.parse(all[Keys.CLOCK_FONT] as? String),
                weight = int(Keys.CLOCK_WEIGHT, 600, 100, 900),
                warp = all[Keys.CLOCK_WARP] as? Boolean ?: true,
                gapDp = int(Keys.CLOCK_GAP, 0, 0, 48),
                anim = choice(Keys.CLOCK_ANIM, "slide", ANIMS),
                hideWidgets = choice(Keys.HIDE_WIDGETS, "auto", WIDGETS),
                width = layout(Keys.CLOCK_WIDTH, 1f, 0.15f, 1.25f),
            )
        }
    }
}

/** Whether Nothing's widgets area should be hidden: always for Depth, or when the clock reaches it. */
fun hidesWidgets(hideWidgets: String, face: String?, clockBottom: Int, widgetsTop: Int): Boolean = when (hideWidgets) {
    "on" -> true
    "off" -> false
    else -> face == FaceList.DEPTH || clockBottom > widgetsTop
}
