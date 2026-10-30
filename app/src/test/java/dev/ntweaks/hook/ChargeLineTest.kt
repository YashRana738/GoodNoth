package dev.ntweaks.hook

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ChargeLineTest {
    private fun line(current: Int, mv: Int = 9100, t: Int = 345, ms: Long = 45 * 60_000L) =
        ChargeLine.format("68%", current, mv, t, ms, Locale.US)

    @Test fun trickleIsMilliamps() = assertEquals("68% • 0.2 W • 45m left\n18 mA • 9.1 V • 34.5 °C", line(18_878))

    @Test fun fullLine() = assertEquals("68% • 25.9 W • 45m left\n2850 mA • 9.1 V • 34.5 °C", line(-2_850_000))

    @Test fun hoursAndUnknowns() =
        assertEquals("68% • 1:05H left", ChargeLine.format("68%", 0, 0, Int.MIN_VALUE, 65 * 60_000L - 1, Locale.US))

    @Test fun nothingKnownIsJustThePercent() = assertEquals("68%", ChargeLine.format("68%", 0, 0, Int.MIN_VALUE, -1, Locale.US))
}
