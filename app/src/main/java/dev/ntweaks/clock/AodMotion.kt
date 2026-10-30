package dev.ntweaks.clock

/**
 * Where one clock is between awake (0) and AOD (1), on its own clock rather than Nothing's doze: a transition
 * runs [ClockStyle.aodMs] from wherever the clock was, along [ClockStyle.aodMotion], so a spring has the time to
 * swing. Size and weight each have their own position; past 0 or 1 is a bounce or a wind-up. Times in ms.
 */
class AodMotion {
    private var from = 0f
    private var fromW = 0f
    private var start = Long.MIN_VALUE // none running
    var to = 0f
        private set

    /** Settles at [at] with no transition. */
    fun jump(at: Float) { from = at; fromW = at; to = at; start = Long.MIN_VALUE }

    /** Heads for [target] from where the clock is at [now]; a transition already going there carries on. */
    fun go(target: Float, now: Long, style: ClockStyle) {
        if (target == to) return
        from = size(now, style)
        fromW = weight(now, style)
        to = target
        start = now
    }

    private fun t(now: Long, style: ClockStyle) =
        if (start == Long.MIN_VALUE) 1f else ((now - start).toFloat() / style.aodMs).coerceIn(0f, 1f)

    fun moving(now: Long, style: ClockStyle) = t(now, style) < 1f

    fun size(now: Long, style: ClockStyle) = from + (to - from) * style.aodMotion(t(now, style), weight = false, waking = to == 0f)

    fun weight(now: Long, style: ClockStyle) = fromW + (to - fromW) * style.aodMotion(t(now, style), weight = true, waking = to == 0f)
}
