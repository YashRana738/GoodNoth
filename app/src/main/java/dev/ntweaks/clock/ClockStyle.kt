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
    val aodScale: Int = 100,
    val aodWeight: Int = weight,
    val aodAnim: String = "smooth",
) {
    /**
     * Font weight at [doze] 0..1 (0 awake, 1 on AOD). With `weight_bounce` or `both_bounce`, the weight dips thinner
     * in the middle of the transition before coming back to the target weight; `elastic` overshoots after the dip.
     */
    fun aodWeightAt(doze: Float): Int {
        if (doze <= 0f) return weight
        if (doze >= 1f) return aodWeight
        val t = doze.coerceIn(0f, 1f)
        val linear = weight + (aodWeight - weight) * t
        val raw = when (aodAnim) {
            "weight_bounce", "both_bounce" -> {
                val dip = maxOf(300f, (linear - 100f) * 0.75f) * kotlin.math.sin(t * Math.PI).toFloat()
                linear - dip
            }
            "elastic" -> {
                val wave = -220f * kotlin.math.sin(t * 2.0 * Math.PI).toFloat() * (1f - t * 0.3f)
                linear + wave
            }
            else -> linear
        }
        // Quantize intermediate weights to steps of 10 so FontLoader caches a bounded set of Typefaces.
        return (((raw.coerceIn(100f, 900f) + 5f).toInt()) / 10 * 10).coerceIn(100, 900)
    }

    /**
     * Clock frame at [doze] 0..1 between [awake] and [baseAod] (scaled by [aodScale]%). With `size_bounce`,
     * `both_bounce`, or `elastic`, the frame compresses/bounces during the transition before settling.
     */
    fun aodFrame(awake: Frame, baseAod: Frame, doze: Float): Frame {
        if (doze <= 0f) return awake
        val s = aodScale / 100f
        val cx = (baseAod.l + baseAod.r) / 2f
        val aodW = baseAod.w * s
        val aodH = baseAod.h * s
        val targetAod = Frame(cx - aodW / 2f, baseAod.t, cx + aodW / 2f, baseAod.t + aodH)
        if (doze >= 1f) return targetAod
        val t = doze.coerceIn(0f, 1f)
        val f = ClockBox.lerp(awake, targetAod, t)
        val bounce = when (aodAnim) {
            "size_bounce", "both_bounce" -> 1f - 0.16f * kotlin.math.sin(t * Math.PI).toFloat()
            "elastic" -> 1f - 0.14f * kotlin.math.sin(t * 2.0 * Math.PI).toFloat() * (1f - t * 0.3f)
            else -> 1f
        }
        if (bounce == 1f) return f
        val fcx = (f.l + f.r) / 2f
        val bw = f.w * bounce
        val bh = f.h * bounce
        return Frame(fcx - bw / 2f, f.t + (f.h - bh) * 0.5f, fcx + bw / 2f, f.t + (f.h + bh) * 0.5f)
    }

    companion object {
        private val ANIMS = setOf("none", "slide", "fade", "roll", "blur")
        val AOD_ANIMS = setOf("smooth", "weight_bounce", "size_bounce", "both_bounce", "elastic")

        fun read(all: Map<String, *>): ClockStyle {
            fun int(k: String, def: Int, lo: Int, hi: Int) = (all[k] as? Number)?.toInt()?.takeIf { it in lo..hi } ?: def
            val w = int(Keys.CLOCK_WEIGHT, 600, 100, 900)
            return ClockStyle(
                font = FontSpec.parse(all[Keys.CLOCK_FONT] as? String),
                weight = w,
                warp = all[Keys.CLOCK_WARP] as? Boolean ?: true,
                gapDp = int(Keys.CLOCK_GAP, 0, 0, 48),
                anim = (all[Keys.CLOCK_ANIM] as? String)?.takeIf { it in ANIMS } ?: "slide",
                aodScale = int(Keys.CLOCK_AOD_SCALE, 100, 50, 130),
                aodWeight = int(Keys.CLOCK_AOD_WEIGHT, w, 100, 900),
                aodAnim = (all[Keys.CLOCK_AOD_ANIM] as? String)?.takeIf { it in AOD_ANIMS } ?: "smooth",
            )
        }
    }
}
