package dev.ntweaks.clock

import dev.ntweaks.Keys

/** The custom clock's settings in Settings.Secure, shared by Nothing's editor (writes on Done) and SystemUI (reads). */
object ClockSettings {
    const val EXPAND = "goodnoth_expand_clock"
    const val CLOCK = "goodnoth_clock"
    const val STOCK_FACE = "goodnoth_stock_face"
    const val FACE = "lock_screen_custom_clock_face"
    const val WIDGET_EXPAND = "lock_screen_expand_widget_enable"

    /** What goes in [CLOCK]: the clock and date keys, minus the ones that no longer exist. */
    val KEYS = Keys.CLOCK_KEYS + Keys.DATE_KEYS - setOf(Keys.HIDE_WIDGETS, Keys.PREVIEW_SHIFT, Keys.GLASS_VERSION)

    private val LAYOUT = setOf(Keys.CLOCK_SCALE, Keys.CLOCK_DX, Keys.CLOCK_DY, Keys.CLOCK_WIDTH)

    /** Faces GoodNoth used to add or unlock. Restoring one of them would show a face Nothing can't build. */
    private val GONE = setOf("NDOT", "LONDON_UG", "NTWEAKS_NTYPE_CLASSIC", "QUICKLOOK", "NTWEAKS_DOT_SECONDS",
        FaceList.DEPTH, "NSEGMENTS", "OLD_QUICKLOOK")

    private val DEPTH_FACE = """{"clockId":"${FaceList.DEPTH}"}"""
    private const val DEFAULT_FACE = """{"clockId":"DEFAULT"}"""

    /** The old remote prefs → [CLOCK]. The layout starts fresh: it now means a place in the box, not on screen. */
    fun migrate(remote: Map<String, *>): Map<String, Any> = remote
        .filter { (k, v) -> k in KEYS && k !in LAYOUT && v != null }
        .mapValues { (k, v) -> if (k == Keys.CLOCK_COLOR_MODE && v == "glass") "default" else v!! }

    fun faceId(faceJson: String?): String? =
        faceJson?.let { Regex("\"clockId\"\\s*:\\s*\"([^\"]*)\"").find(it)?.groupValues?.get(1) }

    fun customActive(expand: Boolean, faceJson: String?) = expand && faceId(faceJson) == FaceList.DEPTH

    /** The Secure values before Done, or after it. */
    data class Plan(val face: String?, val stockFace: String?, val expand: Boolean, val widgetExpand: Boolean)

    /** What Done writes. Expand clock and expand widgets exclude each other: the one switched on last wins. */
    fun onDone(before: Plan, expandWanted: Boolean, widgetWanted: Boolean): Plan {
        val expand = expandWanted && !(widgetWanted && before.expand)
        val widget = widgetWanted && !expand
        return when {
            expand && !before.expand -> Plan(DEPTH_FACE, before.face, true, widget)
            !expand && before.expand -> Plan(restore(before.stockFace), before.stockFace, false, widget)
            else -> before.copy(expand = expand, widgetExpand = widget)
        }
    }

    private fun restore(stockFace: String?) =
        stockFace?.takeIf { faceId(it).let { id -> id != null && id !in GONE } } ?: DEFAULT_FACE
}
