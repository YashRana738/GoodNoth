package dev.ntweaks

import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Runs shell commands as root through the KernelSU `su`. */
object Root {
    data class Result(val code: Int, val out: String)

    /** The exit code of a command that didn't finish in time and was killed. */
    const val TIMED_OUT = -2
    private const val TIMEOUT_MS = 20_000L

    fun run(cmd: String): Result = runCatching {
        // -M: the global mount namespace, where other apps' data is visible.
        collect(ProcessBuilder("su", "-M", "-c", cmd).redirectErrorStream(true).start(), TIMEOUT_MS)
    }.getOrElse { Result(-1, it.toString()) }

    /**
     * [p]'s exit code and output, or [TIMED_OUT] with [p] killed after [timeoutMs]: a stuck su (a hung daemon, a
     * prompt nobody answers) must fail its row instead of leaving it disabled forever. The output is read on its
     * own thread because the read blocks until the process ends.
     */
    fun collect(p: Process, timeoutMs: Long): Result {
        var out = ""
        val reader = thread { out = p.inputStream.bufferedReader().readText() }
        if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
            p.destroyForcibly()
            return Result(TIMED_OUT, "timed out after ${timeoutMs / 1000} s")
        }
        reader.join()
        return Result(p.exitValue(), out.trim())
    }
}
