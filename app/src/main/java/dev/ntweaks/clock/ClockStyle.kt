package dev.ntweaks.clock

import dev.ntweaks.Keys

/** Where a clock font comes from: NTweaks' assets, /system/fonts, a file the user imported, or Nothing's wallpaper app. */
sealed interface FontSpec {
    data class Bundled(val name: String) : FontSpec
    data class System(val file: String) : FontSpec
    data class Imported(val name: String) : FontSpec
    data class Stock(val file: String) : FontSpec // assets/fonts of Nothing's wallpaper app, used by its stock faces

    fun encode(): String = when (this) {
        is Bundled -> "bundled:$name"
        is System -> "system:$file"
        is Imported -> "file:$name"
        is Stock -> "stock:$file"
    }

    companion object {
        val DEFAULT = Bundled("SofiaCondensed") // tall and rounded, like HyperOS 3's lock screen clock

        fun parse(s: String?): FontSpec {
            val (kind, value) = s?.split(':', limit = 2)?.takeIf { it.size == 2 && it[1].isNotEmpty() } ?: return DEFAULT
            return when (kind) {
                "bundled" -> Bundled(value)
                "system" -> System(value)
                "file" -> Imported(value)
                "stock" -> Stock(value)
                else -> DEFAULT
            }
        }
    }
}

/** The custom clock's look, read from its settings; anything missing or invalid is the default. */
data class ClockStyle(
    val font: FontSpec, val weight: Int,
    val warp: Boolean, val gapDp: Int,
    val anim: String,
) {
    companion object {
        private val ANIMS = setOf("none", "slide", "fade", "roll", "blur")

        fun read(all: Map<String, *>): ClockStyle {
            fun int(k: String, def: Int, lo: Int, hi: Int) = (all[k] as? Int)?.takeIf { it in lo..hi } ?: def
            return ClockStyle(
                font = FontSpec.parse(all[Keys.CLOCK_FONT] as? String),
                weight = int(Keys.CLOCK_WEIGHT, 600, 100, 900),
                warp = all[Keys.CLOCK_WARP] as? Boolean ?: true,
                gapDp = int(Keys.CLOCK_GAP, 0, 0, 48),
                anim = (all[Keys.CLOCK_ANIM] as? String)?.takeIf { it in ANIMS } ?: "slide",
            )
        }
    }
}
