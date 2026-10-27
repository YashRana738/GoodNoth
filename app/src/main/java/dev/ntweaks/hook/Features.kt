package dev.ntweaks.hook

/** One independently installed hook group. A failing install disables only this feature. */
class Feature(val id: String, val install: () -> Unit)

/** Installs every feature, returning the IDs that failed. */
fun runAll(features: List<Feature>, log: (String, Throwable) -> Unit): List<String> =
    features.mapNotNull { f ->
        runCatching { f.install() }.exceptionOrNull()?.let { log(f.id, it); f.id }
    }
