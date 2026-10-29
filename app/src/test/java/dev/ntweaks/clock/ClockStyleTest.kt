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

    @Test fun aodWeightBounceDipsThinnerBeforeReturning() {
        val style = ClockStyle.read(mapOf("clock_weight" to 800, "clock_aod_weight" to 500, "clock_aod_anim" to "weight_bounce"))
        assertEquals(800f, style.aodWeightAt(0f), 0.1f)
        assertEquals(500f, style.aodWeightAt(1f), 0.1f)
        val mid = style.aodWeightAt(0.5f)
        org.junit.Assert.assertTrue("expected mid weight $mid < 500", mid < 500f)
    }

    @Test fun aodFrameLeavesTheAwakeClockWhole() {
        // A Dynamic/warped clock taller than the AOD box mustn't be cut short as it leaves or comes back from AOD.
        val style = ClockStyle.read(emptyMap<String, Any>())
        val awake = Frame(0f, 291f, 1080f, 1394f)
        val box = Frame(0f, 292f, 1080f, 1291f)
        val near = style.aodFrame(awake, Frame(0f, 292f, 1080f, 791f), 0.01f, box)
        assertEquals(awake.t, near.t, 1f)
        assertEquals(awake.b, near.b, 2f)
    }

    @Test fun aodSizeBounceCompressesAndClampsInsideBounds() {
        val style = ClockStyle.read(mapOf("clock_aod_anim" to "size_bounce"))
        val awake = Frame(0f, 200f, 1000f, 1000f)
        val targetAod = Frame(-100f, 200f, 1100f, 600f)
        val bounds = Frame(0f, 200f, 1000f, 800f)
        val end = style.aodFrame(awake, targetAod, 1f, bounds)
        assertEquals(0f, end.l, 0.1f)
        assertEquals(1000f, end.r, 0.1f)
        assertEquals(400f, end.h, 0.5f)
        val mid = style.aodFrame(awake, targetAod, 0.5f, bounds)
        val linearMidH = (awake.h + end.h) * 0.5f
        org.junit.Assert.assertTrue("expected mid height ${mid.h} < $linearMidH", mid.h < linearMidH)
        assertEquals(200f, mid.t, 0.1f)
    }
}
