package dev.ntweaks.clock

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockStyleTest {
    private val defaults = ClockStyle(FontSpec.DEFAULT, 600, true, 0, "slide")

    @Test fun emptyPrefsGiveDefaults() = assertEquals(defaults, ClockStyle.read(emptyMap<String, Any>()))

    @Test fun eachKeyRead() {
        val all = mapOf("clock_font" to "bundled:Outfit", "clock_weight" to 300, "clock_warp" to false, "clock_gap" to 12, "clock_anim" to "roll")
        assertEquals(ClockStyle(FontSpec.Bundled("Outfit"), 300, false, 12, "roll"), ClockStyle.read(all))
    }

    @Test fun garbageFallsBack() {
        val all = mapOf("clock_weight" to 50, "clock_anim" to "spin", "clock_gap" to 60, "clock_warp" to "yes", "clock_scale" to 2f)
        assertEquals(defaults, ClockStyle.read(all))
    }

    @Test fun oldDepthWeightIgnored() = assertEquals(600, ClockStyle.read(mapOf("depth_weight" to 300)).weight)

    @Test fun fontSpecParses() {
        assertEquals(FontSpec.Bundled("Outfit"), FontSpec.parse("bundled:Outfit"))
        assertEquals(FontSpec.System("RobotoFlex-Regular.ttf"), FontSpec.parse("system:RobotoFlex-Regular.ttf"))
        assertEquals(FontSpec.Imported("font_my.ttf"), FontSpec.parse("file:font_my.ttf"))
        assertEquals(FontSpec.Stock("space_age.ttf"), FontSpec.parse("stock:space_age.ttf"))
        assertEquals(FontSpec.DEFAULT, FontSpec.parse(null))
    }

    @Test fun unknownPrefixIsDefault() {
        assertEquals(FontSpec.DEFAULT, FontSpec.parse("http:x"))
        assertEquals(FontSpec.DEFAULT, FontSpec.parse("bundled:"))
    }

    @Test fun fontSpecRoundTrips() = listOf(FontSpec.Bundled("Manrope"), FontSpec.System("a.otf"), FontSpec.Imported("font_b.ttf"), FontSpec.Stock("nsegments_1_vf.otf"))
        .forEach { assertEquals(it, FontSpec.parse(it.encode())) }

    @Test fun blurAnimationAccepted() = assertEquals("blur", ClockStyle.read(mapOf("clock_anim" to "blur")).anim)

    @Test fun clockKeys() {
        assertEquals(true, dev.ntweaks.Keys.isClock("clock_dx@small"))
        assertEquals(false, dev.ntweaks.Keys.isClock("date_show"))
    }

    private fun style(anim: String) = ClockStyle.read(mapOf("clock_weight" to 800, "clock_aod_weight" to 500, "clock_aod_anim" to anim))
    private fun curve(anim: String, weight: Boolean = false) = (0..100).map { style(anim).aodMotion(it / 100f, weight) }

    @Test fun everyAodMotionStartsAtRestAndLandsExactly() = ClockStyle.AOD_ANIMS.forEach { anim ->
        val c = curve(anim)
        assertEquals(anim, 0f, c.first(), 0f)
        assertEquals(anim, 1f, c.last(), 0f)
        org.junit.Assert.assertTrue("$anim starts from rest: ${c[1]}", kotlin.math.abs(c[1]) < 0.02f)
        org.junit.Assert.assertTrue("$anim lands softly: ${c[99]}", kotlin.math.abs(c[99] - 1f) < 0.02f)
    }

    @Test fun aodMotionsDiffer() {
        assertEquals(curve("smooth").maxOrNull()!!, 1f, 0f) // never past the end
        org.junit.Assert.assertTrue(curve("size_bounce").maxOrNull()!! > 1.1f) // one clear overshoot
        assertEquals(1f, curve("size_bounce", weight = true).maxOrNull()!!, 0f) // a size bounce leaves the weight smooth
        org.junit.Assert.assertTrue(curve("weight_bounce", weight = true).maxOrNull()!! > 1.1f)
        org.junit.Assert.assertTrue(curve("both_bounce").minOrNull()!! < -0.05f) // winds back first
        val wake = (0..100).map { style("both_bounce").aodMotion(it / 100f, weight = false, waking = true) }
        org.junit.Assert.assertTrue(wake.minOrNull()!! >= 0f && wake.maxOrNull()!! > 1.1f) // waking grows at once, then overshoots
        // Elastic swings past and back more than once.
        val e = curve("elastic")
        val turns = (1 until e.size - 1).count { (e[it] - e[it - 1]) * (e[it + 1] - e[it]) < 0f }
        org.junit.Assert.assertTrue("elastic turns $turns", turns >= 3)
    }

    @Test fun aodWeightSwingsFurtherPastTheEnds() {
        val s = style("weight_bounce")
        assertEquals(800f, s.aodWeightAt(0f), 0.1f)
        assertEquals(500f, s.aodWeightAt(1f), 0.1f)
        assertEquals(650f, s.aodWeightAt(0.5f), 0.1f)
        assertEquals(500f - 300f * 0.1f * 2.5f, s.aodWeightAt(1.1f), 0.1f)
        assertEquals(900f, s.aodWeightAt(-0.5f), 0.1f) // within the font's range
    }

    @Test fun aodMotionRetargetsFromWhereItIs() {
        val s = style("smooth")
        val m = AodMotion().apply { jump(0f) }
        m.go(1f, 0L, s)
        val mid = m.size(s.aodMs / 2, s)
        m.go(0f, s.aodMs / 2, s) // woken halfway to AOD
        assertEquals(mid, m.size(s.aodMs / 2, s), 0.001f)
        org.junit.Assert.assertTrue(m.moving(s.aodMs, s))
        assertEquals(0f, m.size(s.aodMs * 2, s), 0f)
        org.junit.Assert.assertFalse(m.moving(s.aodMs * 2, s))
    }

    @Test fun aodFrameLeavesTheAwakeClockWhole() {
        // A Dynamic/warped clock taller than the AOD box mustn't be cut short as it leaves or comes back from AOD.
        val style = ClockStyle.read(emptyMap<String, Any>())
        val awake = Frame(0f, 291f, 1080f, 1394f)
        val box = Frame(0f, 292f, 1080f, 1291f)
        val near = style.aodFrame(awake, Frame(0f, 292f, 1080f, 791f), 0.01f, box)
        assertEquals(awake.t, near.t, 1f)
        assertEquals(awake.b + (791f - awake.b) * 0.01f, near.b, 0.5f) // just its share of the way, not cut to the box
    }

    @Test fun aodSizeBounceOvershootsAndClampsInsideBounds() {
        val style = ClockStyle.read(mapOf("clock_aod_anim" to "size_bounce"))
        val awake = Frame(0f, 200f, 1000f, 1000f)
        val targetAod = Frame(-100f, 200f, 1100f, 600f)
        val bounds = Frame(0f, 200f, 1000f, 800f)
        val end = style.aodFrame(awake, targetAod, 1f, bounds)
        assertEquals(0f, end.l, 0.1f)
        assertEquals(1000f, end.r, 0.1f)
        assertEquals(400f, end.h, 0.5f)
        // Past the end it shrinks under its AOD size, about its top; before the start it grows past its awake size.
        val past = style.aodFrame(awake, targetAod, 1.2f, bounds)
        org.junit.Assert.assertTrue("past AOD, under ${end.h}: ${past.h}", past.h < end.h)
        assertEquals(200f, past.t, 0.1f)
        val before = style.aodFrame(awake, targetAod, -0.2f, bounds)
        org.junit.Assert.assertTrue("before awake, over ${awake.h}: ${before.h}", before.h > awake.h)
        org.junit.Assert.assertTrue("a little off the sides at most: ${before.l}", before.l >= -60f)
    }
}
