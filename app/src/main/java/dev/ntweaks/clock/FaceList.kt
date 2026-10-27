package dev.ntweaks.clock

/** Clock face IDs NTweaks adds to Nothing's list, and how each one is rendered. */
object FaceList {
    val EXTRA = listOf("NDOT", "LONDON_UG", "NTWEAKS_NTYPE_CLASSIC", "QUICKLOOK", "NTWEAKS_DOT_SECONDS", "NTWEAKS_DEPTH", "NSEGMENTS", "OLD_QUICKLOOK")

    /** Unlocked Nothing faces: built by swapping NType 16B's layout for this one. */
    val LAYOUT_FOR = mapOf(
        "NDOT" to "clock_ndot",
        "LONDON_UG" to "clock_london_ug",
        "NTWEAKS_NTYPE_CLASSIC" to "clock_ntype",
        "QUICKLOOK" to "clock_quick_look",
        "NSEGMENTS" to "clock_nsegments",
        "OLD_QUICKLOOK" to "clock_old_quick_look",
    )

    /** Every face the editor offers, Nothing's and NTweaks', with its display name. */
    val NAMES = linkedMapOf(
        "DEFAULT" to "NType 16B",
        "NDOT_16b" to "NDot 16B",
        "GRAPHIC" to "Graphic",
        "GENERAL" to "General",
        "LONDON_UG_16b" to "London UG 16B",
        "SPACE_AGE" to "Space Age",
        "POLYLINE" to "Polyline",
        "OLD_QUICKLOOK" to "Old Quick Look",
        "NSEGMENTS" to "NSegments",
        "NDOT" to "NDot (classic)",
        "LONDON_UG" to "London UG (classic)",
        "NTWEAKS_NTYPE_CLASSIC" to "NType (classic)",
        "QUICKLOOK" to "Quick Look",
        "NTWEAKS_DOT_SECONDS" to "Dot Seconds",
        "NTWEAKS_DEPTH" to "Depth",
    )

    const val DOT = "NTWEAKS_DOT_SECONDS"
    const val DEPTH = "NTWEAKS_DEPTH"

    /** NTweaks' own faces, drawn by our renderers. */
    val CUSTOM = setOf(DOT, DEPTH)

    /** The face [dir] (±1) steps from [current] in [NAMES], wrapping; an unknown [current] gives the first. */
    fun next(current: String?, dir: Int): String {
        val ids = NAMES.keys.toList()
        val i = ids.indexOf(current).takeIf { it >= 0 } ?: return ids.first()
        return ids[Math.floorMod(i + dir, ids.size)]
    }

    fun missing(existing: List<String?>): List<String> = EXTRA.filterNot { it in existing }
}
