package dev.ntweaks.editor

import android.content.Context
import android.graphics.drawable.Drawable
import dev.ntweaks.Root

/** One lock screen shortcut SystemUI offers. [icon] is a SystemUI drawable id. */
data class Affordance(val id: String, val name: String, val icon: Int, val enabled: Boolean, val explanation: String?)

/**
 * Reads SystemUI's lock screen shortcuts with root `content query` (the provider needs a signature permission).
 * Changes go through GoodNoth's prefs and the SystemUI hook, which writes them in-process.
 */
object Shortcuts {
    private const val BASE = "content://com.android.systemui.customization/lockscreen_quickaffordance"
    private val FIELD = Regex(", (?=[a-z_]+=)") // values can contain ", " (Nothing's explanations do)

    /** `content query` output → one map per `Row: N k=v, k=v` line. */
    fun parseRows(out: String): List<Map<String, String>> = out.lineSequence()
        .filter { it.startsWith("Row: ") }
        .map { line ->
            line.substringAfter(' ').substringAfter(' ').split(FIELD)
                .mapNotNull { f -> f.indexOf('=').takeIf { it > 0 }?.let { f.substring(0, it) to f.substring(it + 1) } }
                .toMap()
        }.toList()

    /** Blocking (root shell). */
    fun affordances(): List<Affordance> = parseRows(Root.run("content query --uri $BASE/affordances").out).mapNotNull { r ->
        val id = r["id"] ?: return@mapNotNull null
        Affordance(id, r["name"] ?: id, r["icon"]?.toIntOrNull() ?: 0, r["is_enabled"] == "1", r["enablement_explanation"]?.takeIf { it != "NULL" })
    }

    /** Slot id → affordance id. Blocking (root shell). */
    fun selections(): Map<String, String> = parseRows(Root.run("content query --uri $BASE/selections").out)
        .mapNotNull { r -> r["slot_id"]?.let { s -> r["affordance_id"]?.let { s to it } } }.toMap()

    /** [sysui] is SystemUI's package context. */
    fun icon(sysui: Context, id: Int): Drawable? = if (id == 0) null else runCatching { sysui.getDrawable(id) }.getOrNull()
}
