package dev.ntweaks.clock

/** What decides whether the glass clock may use the tilt sensor and capture the wallpaper. */
data class GateState(val strength: Int, val interactive: Boolean, val doze: Float, val clockShown: Boolean, val liveWallpaper: Boolean)

/** Battery: nothing runs unless the glass clock is on screen, awake and turned on; only a live wallpaper is captured. */
object FeedGate {
    fun tilt(s: GateState) = s.strength > 0 && s.interactive && s.doze < 1f && s.clockShown
    fun capture(s: GateState) = tilt(s) && s.liveWallpaper
}

/** True the first time and whenever the value flips, so a gate is acted on once per change, not once per frame. */
class Edge {
    private var last: Boolean? = null
    fun changed(open: Boolean): Boolean = (last != open).also { last = open }
}

/** Lets a frame through at most [capFps] times a second; 10% slack so vsync jitter doesn't skip a whole frame. */
class FramePacer(capFps: Int) {
    private val interval = 1_000_000_000L / capFps * 9 / 10
    private var last: Long? = null

    fun due(nowNanos: Long): Boolean {
        val l = last
        if (l != null && nowNanos - l < interval) return false
        last = nowNanos
        return true
    }
}
