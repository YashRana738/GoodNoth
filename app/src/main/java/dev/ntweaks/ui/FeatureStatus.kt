package dev.ntweaks.ui

import dev.ntweaks.Root

/** What [dev.ntweaks.StatusReceiver] stored: per hooked package, the hook ids that failed to install. */
object FeatureStatus {
    fun failed(status: Map<String, *>): List<Pair<String, List<String>>> = status
        .mapNotNull { (pkg, ids) -> (ids as? String)?.takeIf { it.isNotEmpty() }?.let { pkg to it.split(",") } }
        .sortedBy { it.first }
}

fun suError(r: Root.Result) = "su failed (${r.code}): ${r.out}. Grant root to GoodNoth in KernelSU."
