package dev.ntweaks.clock

import dev.ntweaks.Keys
import dev.ntweaks.clock.ClockSettings.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockBoxTest {
    private val box = Frame(0f, 100f, 1000f, 500f)
    private val clear = { _: Frame -> true }

    @Test fun defaultFillsBox() = assertEquals(box, ClockBox.frame(box, ClockBox.Layout()))

    @Test fun narrowStaysCentred() = assertEquals(Frame(250f, 100f, 750f, 300f), ClockBox.frame(box, ClockBox.Layout(scale = 0.5f, width = 0.5f)))

    @Test fun validInsideOnly() {
        assertTrue(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.5f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.6f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.2f), clear))
        assertFalse(ClockBox.valid(box, ClockBox.Layout(width = 0.3f, dx = 0.3f), clear)) // centre at 0.8 of the width
        assertFalse(ClockBox.valid(box, ClockBox.Layout()) { false })
    }

    @Test fun readsLayoutKeys() = assertEquals(ClockBox.Layout(0.1f, 0.2f, 0.5f, 0.6f),
        ClockBox.read(mapOf("clock_dx@static" to 0.1f, "clock_dy@static" to 0.2f, "clock_scale@static" to 0.5f, "clock_width@static" to 0.6f), Mode.STATIC))

    @Test fun layoutIsPerMode() {
        val all = mapOf("clock_scale@static" to 0.5f)
        assertEquals(0.5f, ClockBox.read(all, Mode.STATIC).scale)
        assertEquals(1f, ClockBox.read(all, Mode.DYNAMIC).scale)
    }

    @Test fun readIgnoresOutOfRange() = assertEquals(ClockBox.Layout(),
        ClockBox.read(mapOf("clock_scale@small" to 3f, "clock_width@small" to 0.1f, "clock_dx@small" to "x"), Mode.SMALL))

    // Phone 2 (420dpi): the date row ends at 251; stock, the clock slot ends at 632 and the widgets at 1124.
    @Test fun smallBoxIsStockSlot() = assertEquals(632f, ClockBox.bottom(Mode.SMALL, 251f, 2.625f, 2412), 1f)

    @Test fun staticBoxIsStockArea() = assertEquals(1125f, ClockBox.bottom(Mode.STATIC, 251f, 2.625f, 2412), 1f)

    @Test fun dynamicBoxIsHalfScreenWithoutFingerprint() = assertEquals(1206f, ClockBox.bottom(Mode.DYNAMIC, 251f, 2.625f, 2412), 0.01f)

    @Test fun dynamicBoxReachesFingerprintIcon() =
        assertEquals(2093f - 16 * 2.625f, ClockBox.bottom(Mode.DYNAMIC, 251f, 2.625f, 2412, fodTop = 2093f), 0.01f)

    @Test fun fingerprintLeavesOtherBoxes() = assertEquals(1125f, ClockBox.bottom(Mode.STATIC, 251f, 2.625f, 2412, fodTop = 2093f), 1f)

    private val saved = Frame(0f, 100f, 1000f, 500f)

    @Test fun fittingNotificationsLeaveClock() {
        assertEquals(saved, ClockBox.collapse(saved, limit = 1000f, notifications = 300f, gap = 10f, floor = 150f))
        assertEquals(saved, ClockBox.collapse(saved, limit = 1000f, notifications = 0f, gap = 10f, floor = 150f))
    }

    @Test fun collapseShrinksToFit() = assertEquals(390f, ClockBox.collapse(saved, 1000f, 600f, 10f, 150f).b, 0.01f)

    @Test fun collapseStopsAtFloor() = assertEquals(250f, ClockBox.collapse(saved, 1000f, 900f, 10f, 150f).b, 0.01f)

    @Test fun floorAboveSavedHeightKeepsClock() =
        assertEquals(Frame(0f, 100f, 1000f, 200f), ClockBox.collapse(Frame(0f, 100f, 1000f, 200f), 1000f, 900f, 10f, 150f))

    @Test fun collapseShrinksOnlyHeight() =
        assertEquals(Frame(200f, 100f, 800f, 390f), ClockBox.collapse(Frame(200f, 100f, 800f, 500f), 1000f, 600f, 10f, 150f))

    @Test fun edgeKeepsInsideBox() = assertEquals(0f, ClockBox.limit(ClockBox.Layout(), ClockBox.Layout(dy = 0.4f)) { ClockBox.valid(box, it) }.dy, 0.01f)

    @Test fun edgeSlidesAlongAnEdge() {
        val l = ClockBox.limit(ClockBox.Layout(scale = 0.5f, width = 0.5f), ClockBox.Layout(dx = 0.1f, dy = 0.9f, scale = 0.5f, width = 0.5f)) { ClockBox.valid(box, it) }
        assertEquals(0.1f, l.dx, 0.01f)
        assertEquals(0.5f, l.dy, 0.01f)
    }

    @Test fun bodyDragResizesFromTheTop() {
        val l = ClockBox.dragged(box, ClockBox.Layout(dy = 0.1f, scale = 0.5f, width = 0.5f), cx = 0, cy = 0, dx = 50f, dy = 40f)
        assertEquals(0.6f, l.scale, 0.001f)
        assertEquals(0.6f, l.width, 0.001f) // about the centre: each side out by 50
        assertEquals(ClockBox.Layout(dy = 0.1f, scale = l.scale, width = l.width), l) // top and centre stay
    }

    @Test fun topCornerMovesTheTop() {
        val l = ClockBox.dragged(box, ClockBox.Layout(), cx = 1, cy = -1, dx = -100f, dy = 100f)
        assertEquals(0.8f, l.width, 0.001f) // about the centre: both sides in by 100
        assertEquals(0.75f, l.scale, 0.001f)
        assertEquals(0.25f, l.dy, 0.001f) // the bottom stays
    }

    @Test fun rubberNeverReachesWanted() {
        val r = ClockBox.rubber(box, ClockBox.Layout(), ClockBox.Layout(dy = 1f), offsetPx = 120f, size = 0.3f)
        assertTrue(r.dy > 0f && r.dy * box.h < 120f)
    }

    @Test fun aodDefaultScaleAndClampedFrameStayInBounds() {
        assertEquals(ClockBox.AOD_DEFAULT_SCALE, ClockBox.read(emptyMap<String, Any>(), Mode.AOD).scale, 0.001f)
        val clamped = ClockBox.clampedFrame(box, ClockBox.Layout(dx = 0.9f, dy = 0.9f, scale = 1.2f, width = 1.2f))
        assertTrue(clamped.l >= box.l && clamped.r <= box.r && clamped.t >= box.t && clamped.b <= box.b)
    }

    @Test
    fun anOffsetMovesTheBoxWithoutResizingIt() {
        val o = ClockBox.offset(mapOf(Keys.CLOCK_OFFSET_Y to 10L, Keys.CLOCK_OFFSET_X to -500))
        assertEquals(ClockBox.Offset(x = -ClockBox.OFFSET_X_MAX, y = 10), o)
        val box = Frame(0f, 100f, 1080f, 400f)
        val half = ClockBox.Layout(width = 0.5f) // 270 px of room each side
        val moved = ClockBox.moved(box, o, 2f, half)
        assertEquals(Frame(-200f, 120f, 880f, 420f), moved)
        assertEquals(box.w, moved.w)
        assertEquals(box.h, moved.h)
        // A full-width clock has no room to move sideways; a far move stops at the screen's edge.
        assertEquals(0f, ClockBox.moved(box, o, 2f, ClockBox.Layout()).l)
        assertEquals(-270f, ClockBox.moved(box, ClockBox.Offset(x = -200), 2f, half).l)
        assertEquals(ClockBox.Offset(0, ClockBox.STOCK_TOP_DP), ClockBox.offset(emptyMap<String, Any>()))
        assertEquals(ClockBox.WIDGET_GAP_DP, ClockBox.widgetGap(emptyMap<String, Any>()))
    }
}
