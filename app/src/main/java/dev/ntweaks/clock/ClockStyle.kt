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
     * Font weight at [q] along the way from awake (0) to AOD (1), as [aodMotion] carries it. Past either end (a
     * bounce, a wind-up) it swings [WEIGHT_SWING] times further, so the swing shows as plainly as the size's.
     */
    fun aodWeightAt(q: Float): Float {
        val past = q - q.coerceIn(0f, 1f)
        return (weight + (aodWeight - weight) * (q + past * (WEIGHT_SWING - 1f))).coerceIn(100f, 900f)
    }

    /**
     * Clock frame at [q] along the way from [awake] (0) to [targetAod] (1), as [aodMotion] carries it; [targetAod] is
     * kept inside [bounds]. Past either end the path carries on, so a bounce grows or shrinks the clock past its
     * size about its top, and may run a little off the screen's sides rather than flatten against them.
     */
    fun aodFrame(awake: Frame, targetAod: Frame, q: Float, bounds: Frame? = null): Frame {
        val end = bounds?.let { clampInside(targetAod, it) } ?: targetAod
        if (q == 0f) return awake
        if (q == 1f) return end
        val f = ClockBox.lerp(awake, end, q)
        // Inside the AOD box or the awake frame (a clock taller than the box isn't cut short on its way), give or take
        // a bounce's overshoot. The notifications follow Nothing's doze, not this.
        return bounds?.let {
            val spill = it.w * 0.06f
            clampInside(f, Frame(minOf(it.l, awake.l) - spill, minOf(it.t, awake.t), maxOf(it.r, awake.r) + spill, Float.MAX_VALUE))
        } ?: f
    }

    /** How long one transition to or from AOD takes in this style: the springs need longer to settle. */
    val aodMs: Long get() = when (aodAnim) {
        "elastic" -> 1100L
        "both_bounce" -> 800L
        "size_bounce", "weight_bounce" -> 700L
        else -> 500L
    }

    /**
     * How far along a transition the size, or the [weight], is at [t] 0..1 of [aodMs]: 0 where it started, 1 where it
     * ends, and outside that for an overshoot (past the end) or a wind-up (back before the start). Each starts from
     * rest and lands on 1 exactly. Smooth is an S-curve; a bounce a spring with one clear overshoot; wind-up dips back
     * first, then overshoots; elastic a looser spring that swings past and back a few times. Waking skips the wind-up:
     * held at AOD size while the colour wakes, the clock then popped into place.
     */
    fun aodMotion(t: Float, weight: Boolean, waking: Boolean = false): Float = when {
        t <= 0f -> 0f
        t >= 1f -> 1f
        aodAnim == "elastic" -> spring(t, 0.3f)
        aodAnim == "both_bounce" -> if (waking) spring(t, 0.45f) else windUp(t)
        aodAnim == (if (weight) "weight_bounce" else "size_bounce") -> spring(t, 0.45f)
        else -> sCurve(t)
    }

    companion object {
        private val ANIMS = setOf("none", "slide", "fade", "roll", "blur")
        val AOD_ANIMS = setOf("smooth", "weight_bounce", "size_bounce", "both_bounce", "elastic")

        /** Quintic smootherstep S-curve (`6x^5 - 15x^4 + 10x^3`): 0->1 with zero 1st and 2nd derivatives at 0 and 1. */
        fun sCurve(t: Float): Float {
            val x = t.coerceIn(0f, 1f)
            return x * x * x * (x * (x * 6f - 15f) + 10f)
        }

        private const val WEIGHT_SWING = 2.5f

        /**
         * A spring released from rest at 0 toward 1 with damping [zeta], fast enough that its swings have died down
         * (to 1%) by [t] = 1, nudged so it lands on 1 exactly.
         */
        fun spring(t: Float, zeta: Float): Float {
            val w = 4.6f / zeta // zeta * w: e^-4.6 = 1% left at t = 1
            val wd = w * kotlin.math.sqrt(1f - zeta * zeta)
            fun x(t: Float) = 1f - kotlin.math.exp(-zeta * w * t) * (kotlin.math.cos(wd * t) + zeta * w / wd * kotlin.math.sin(wd * t))
            return x(t) + (1f - x(1f)) * sCurve(t)
        }

        /** Anticipate-overshoot: back about 12% first, then about 12% past, from rest to rest (Android's, tension 3). */
        fun windUp(t: Float): Float {
            val tension = 3f
            fun a(t: Float) = t * t * ((tension + 1) * t - tension)
            fun o(t: Float) = t * t * ((tension + 1) * t + tension)
            return if (t < 0.5f) 0.5f * a(t * 2f) else 0.5f * (o(t * 2f - 2f) + 2f)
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
