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
     * Continuous font weight at [doze] 0..1 (0 awake, 1 on AOD) along a smooth S-curve.
     * With `weight_bounce` or `both_bounce`, the weight dips thinner in the middle of the transition
     * along a raised-cosine S-bell (zero velocity at both endpoints) before coming back to [aodWeight];
     * `elastic` dips thinner then slightly overshoots along a zero-endpoint wave.
     */
    fun aodWeightAt(doze: Float): Float {
        if (doze <= 0f) return weight.toFloat()
        if (doze >= 1f) return aodWeight.toFloat()
        val s = sCurve(doze)
        val base = weight + (aodWeight - weight) * s
        val raw = when (aodAnim) {
            "weight_bounce", "both_bounce" -> {
                val thinTarget = maxOf(100f, minOf(weight, aodWeight) * 0.35f)
                val dip = (base - thinTarget).coerceAtLeast(180f) * sBell(doze)
                base - dip
            }
            "elastic" -> {
                base - 220f * sWave(doze)
            }
            else -> base
        }
        return raw.coerceIn(100f, 900f)
    }

    /**
     * Clock frame at [doze] 0..1 between [awake] and [targetAod] along a quintic S-curve (`6t^5 - 15t^4 + 10t^3`),
     * optionally clamped inside [bounds] so the clock never goes out of screen boundaries.
     * With `size_bounce`, `both_bounce`, or `elastic`, the frame compresses from its anchored top with zero velocity
     * at both endpoints before settling cleanly into [targetAod].
     */
    fun aodFrame(awake: Frame, targetAod: Frame, doze: Float, bounds: Frame? = null): Frame {
        val clampedEnd = bounds?.let { clampInside(targetAod, it) } ?: targetAod
        if (doze <= 0f) return awake
        if (doze >= 1f) return clampedEnd
        val s = sCurve(doze)
        val f = ClockBox.lerp(awake, clampedEnd, s)
        val bounce = when (aodAnim) {
            "size_bounce", "both_bounce" -> 1f - 0.14f * sBell(doze)
            "elastic" -> 1f - 0.11f * sWave(doze)
            else -> 1f
        }
        val bounced = if (bounce == 1f) f else {
            val fcx = (f.l + f.r) / 2f
            val bw = f.w * bounce
            val bh = f.h * bounce
            Frame(fcx - bw / 2f, f.t, fcx + bw / 2f, f.t + bh)
        }
        // Inside the AOD box or the awake frame: a clock taller than the box (Dynamic, warped) isn't cut short on its way.
        return bounds?.let { clampInside(bounced, Frame(minOf(it.l, awake.l), minOf(it.t, awake.t), maxOf(it.r, awake.r), maxOf(it.b, awake.b))) } ?: bounced
    }

    companion object {
        private val ANIMS = setOf("none", "slide", "fade", "roll", "blur")
        val AOD_ANIMS = setOf("smooth", "weight_bounce", "size_bounce", "both_bounce", "elastic")

        /** Quintic smootherstep S-curve (`6x^5 - 15x^4 + 10x^3`): 0->1 with zero 1st and 2nd derivatives at 0 and 1. */
        fun sCurve(t: Float): Float {
            val x = t.coerceIn(0f, 1f)
            return x * x * x * (x * (x * 6f - 15f) + 10f)
        }

        /** Raised-cosine bell over [sCurve]: 0 -> 1 -> 0 with zero velocity at both endpoints and peak 1 at t=0.5. */
        fun sBell(t: Float): Float {
            val s = sCurve(t)
            val v = kotlin.math.sin(s * Math.PI).toFloat()
            return v * v
        }

        /** Smooth single wave over [sCurve] with a `sin(pi*s)` envelope so velocity is zero at both endpoints. */
        fun sWave(t: Float): Float {
            val s = sCurve(t)
            return (kotlin.math.sin(s * 2.0 * Math.PI) * kotlin.math.sin(s * Math.PI)).toFloat()
        }

        private fun clampInside(f: Frame, bounds: Frame): Frame {
            val w = f.w.coerceIn(0f, bounds.w)
            val h = f.h.coerceIn(0f, bounds.h)
            val l = f.l.coerceIn(bounds.l, maxOf(bounds.l, bounds.r - w))
            val t = f.t.coerceIn(bounds.t, maxOf(bounds.t, bounds.b - h))
            return Frame(l, t, l + w, t + h)
        }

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
