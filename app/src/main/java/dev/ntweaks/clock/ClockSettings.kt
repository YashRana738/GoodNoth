package dev.ntweaks.clock

/** The custom clock's settings in Settings.Secure, shared by Nothing's editor (writes on Done) and SystemUI (reads). */
object ClockSettings {
    const val EXPAND = "goodnoth_expand_clock" // 0 off, 1 static, 2 dynamic
    const val CLOCK = "goodnoth_clock"
    const val FACE = "lock_screen_custom_clock_face"
    const val WIDGET_EXPAND = "lock_screen_expand_widget_enable"

    /** Where the custom clock sits: Nothing's clock slot, an expanded box with the widgets hidden, or Always-On Display. */
    enum class Mode(val key: String) {
        SMALL("small"), STATIC("static"), DYNAMIC("dynamic"), AOD("aod");

        val expanded get() = this == STATIC || this == DYNAMIC
    }

    /** The remote prefs keys the lock screen clock used before it moved to [CLOCK]; cleared once on the reset. */
    fun staleKeys(remote: Set<String>): Set<String> = remote.filterTo(mutableSetOf()) {
        listOf("clock_", "date_", "depth_", "hide_widgets", "glass_version", "preview_shift").any(it::startsWith)
    }

    private val CLOCK_ID = Regex("\"clockId\"\\s*:\\s*\"([^\"]*)\"")
    @Volatile private var lastFace: Pair<String, String?>? = null // asked on every layout of the lock screen

    fun faceId(faceJson: String?): String? {
        faceJson ?: return null
        lastFace?.takeIf { it.first == faceJson }?.let { return it.second }
        return CLOCK_ID.find(faceJson)?.groupValues?.get(1).also { lastFace = faceJson to it }
    }

    /** The custom clock's mode, or null when another face is in use. */
    fun mode(expand: Int, faceJson: String?): Mode? = modeFor(expand, faceId(faceJson))

    /** [mode] for the face [face] (its clockId). */
    fun modeFor(expand: Int, face: String?): Mode? = when {
        face != FaceList.DEPTH -> null
        expand == 1 -> Mode.STATIC
        expand == 2 -> Mode.DYNAMIC
        else -> Mode.SMALL
    }
}
