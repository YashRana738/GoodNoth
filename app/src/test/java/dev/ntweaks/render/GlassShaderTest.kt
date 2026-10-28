package dev.ntweaks.render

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
}
