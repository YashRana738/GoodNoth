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

    const val DOT = "NTWEAKS_DOT_SECONDS"
    const val DEPTH = "NTWEAKS_DEPTH"

    /** NTweaks' own faces, drawn by our renderers. */
    val CUSTOM = setOf(DOT, DEPTH)

    fun missing(existing: List<String?>): List<String> = EXTRA.filterNot { it in existing }
}
