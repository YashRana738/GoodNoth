package dev.ntweaks.clock

/** The custom clock's settings in Settings.Secure, shared by Nothing's editor (writes on Done) and SystemUI (reads). */
object ClockSettings {
    const val EXPAND = "goodnoth_expand_clock"
    const val CLOCK = "goodnoth_clock"
    const val STOCK_FACE = "goodnoth_stock_face"
    const val FACE = "lock_screen_custom_clock_face"
    const val WIDGET_EXPAND = "lock_screen_expand_widget_enable"

    /** Faces GoodNoth used to add or unlock. Restoring one of them would show a face Nothing can't build. */
    private val GONE = setOf("NDOT", "LONDON_UG", "NTWEAKS_NTYPE_CLASSIC", "QUICKLOOK", "NTWEAKS_DOT_SECONDS",
        FaceList.DEPTH, "NSEGMENTS", "OLD_QUICKLOOK")

    private val DEPTH_FACE = """{"clockId":"${FaceList.DEPTH}"}"""
    private const val DEFAULT_FACE = """{"clockId":"DEFAULT"}"""

    /** The remote prefs keys the lock screen clock used before it moved to [CLOCK]; cleared once on the reset. */
    fun staleKeys(remote: Set<String>): Set<String> = remote.filterTo(mutableSetOf()) {
        listOf("clock_", "date_", "depth_", "hide_widgets", "glass_version", "preview_shift").any(it::startsWith)
    }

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
