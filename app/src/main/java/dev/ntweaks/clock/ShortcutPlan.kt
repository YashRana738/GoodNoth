package dev.ntweaks.clock

/** What to do to one lock screen shortcut slot. */
sealed interface ShortcutOp {
    data object Keep : ShortcutOp
    data class Set(val id: String) : ShortcutOp
    data object Clear : ShortcutOp
}

object ShortcutPlan {
    /** [pref] is GoodNoth's choice (affordance id, "none", or null = leave it), [current] what SystemUI has. */
    fun op(pref: String?, current: String?): ShortcutOp = when {
        pref == null || pref == current -> ShortcutOp.Keep
        pref == "none" -> if (current == null) ShortcutOp.Keep else ShortcutOp.Clear
        else -> ShortcutOp.Set(pref)
    }
}
