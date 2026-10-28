package dev.ntweaks.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassShaderTest {
    @Test fun everyUniformIsDeclared() = GlassShader.UNIFORMS.forEach {
        assertTrue(it, Regex("""uniform\s+\w+\s+$it;""").containsMatchIn(GlassShader.SOURCE))
    }

    @Test fun maskAndContentAreShaders() {
        assertTrue("uniform shader mask;" in GlassShader.SOURCE)
        assertTrue("uniform shader content;" in GlassShader.SOURCE)
    }

    @Test fun softwareCanvasTakesOldPath() {
        assertFalse(GlassPath.usable(false, Any()))
        assertFalse(GlassPath.usable(true, null))
        assertTrue(GlassPath.usable(true, Any()))
    }

    // Owner: "a weird whitish tint, make it completely clear". Frost 0 is no wash at all; Frost alone adds it.
    @Test fun clearAtNoFrost() {
        assertEquals(0f, GlassShader.haze(0f), 0f)
        assertEquals(0.35f, GlassShader.haze(1f), 0.001f)
    }
}
