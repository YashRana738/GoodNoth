package dev.ntweaks.clock

/** The one face NTweaks adds to Nothing's list: the custom clock, shown while Expand clock area is on. */
object FaceList {
    const val DEPTH = "NTWEAKS_DEPTH"

    fun missing(existing: List<String?>): List<String> = listOf(DEPTH).filterNot { it in existing }
}
