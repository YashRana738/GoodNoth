package dev.ntweaks

/** Runs shell commands as root through the KernelSU `su`. */
object Root {
    data class Result(val code: Int, val out: String)

    fun run(cmd: String): Result = runCatching {
        // -M: the global mount namespace, where other apps' data is visible.
        val p = ProcessBuilder("su", "-M", "-c", cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        Result(p.waitFor(), out.trim())
    }.getOrElse { Result(-1, it.toString()) }
}
