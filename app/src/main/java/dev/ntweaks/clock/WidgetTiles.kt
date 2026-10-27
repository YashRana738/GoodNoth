package dev.ntweaks.clock

/** A stock lock widget's cell area in display px. */
data class Tile(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Where Nothing's lock widgets sit, from Settings.Secure `systemui_widget_infos` (a flat JSON array of cell rects). */
object WidgetTiles {
    private val OBJECT = Regex("""\{[^\{\}]*\}""") // braces escaped: Android's ICU regex rejects a bare }

    /** One [Tile] per widget on a [cell]-px grid from ([left], [top]); rows past the second only when [expand]. */
    fun parse(json: String?, cell: Int, left: Int, top: Int, expand: Boolean): List<Tile> =
        OBJECT.findAll(json.orEmpty()).mapNotNull { m ->
            fun int(k: String) = Regex("\"$k\":(-?\\d+)").find(m.value)?.groupValues?.get(1)?.toIntOrNull()
            val x = int("cellX") ?: return@mapNotNull null
            val y = int("cellY") ?: return@mapNotNull null
            if (y >= 2 && !expand) return@mapNotNull null
            val l = left + x * cell
            val t = top + y * cell
            Tile(l, t, l + (int("spanX") ?: 1) * cell, t + (int("spanY") ?: 1) * cell)
        }.toList()
}
