package dev.ntweaks

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTest {
    /** A process that finishes ([exits]) or never does. */
    private class FakeProcess(private val out: String, private val exits: Boolean) : Process() {
        var destroyed = false
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = ByteArrayInputStream(out.toByteArray())
        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        override fun waitFor(): Int = if (exits) 0 else throw AssertionError("unbounded wait")
        override fun waitFor(timeout: Long, unit: TimeUnit) = exits
        override fun exitValue() = 0
        override fun destroy() { destroyed = true }
        override fun destroyForcibly(): Process { destroyed = true; return this }
    }

    @Test fun finishedProcessGivesItsOutput() =
        assertEquals(Root.Result(0, "ok"), Root.collect(FakeProcess("ok\n", exits = true), timeoutMs = 1000))

    @Test fun hungProcessIsKilledAndFails() {
        val p = FakeProcess("", exits = false)
        val r = Root.collect(p, timeoutMs = 50)
        assertEquals(Root.TIMED_OUT, r.code)
        assertTrue(p.destroyed)
    }
}
