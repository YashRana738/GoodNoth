package dev.ntweaks.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperSourceTest {
    // As found in com.nothing.wallpaper's shared_prefs/wallpaper-nobackup.xml (NOS 4.1, Atmosphere live wallpaper).
    private val prefs = """
        <map>
            <string name="home_live_effect_info">{&quot;image&quot;:&quot;111&quot;,&quot;scope&quot;:&quot;1.0*|*0 0 10 10*|*1x1*|*10x10&quot;}</string>
            <string name="lock_live_effect_info">{&quot;image&quot;:&quot;1793110464296&quot;,&quot;scope&quot;:&quot;2.24088840*|*246 218 1434 2872*|*375.14813000x689.64720000*|*1188x2654&quot;}</string>
        </map>
    """.trimIndent()

    @Test fun readsLockEffect() {
        assertEquals(WallpaperSource.Effect("1793110464296", 2.2408884f, 246, 218, 1434, 2872), WallpaperSource.lockEffect(prefs))
    }

    @Test fun missingOrGarbageIsNull() {
        assertNull(WallpaperSource.lockEffect("<map/>"))
        assertNull(WallpaperSource.lockEffect("""<string name="lock_live_effect_info">{&quot;image&quot;:&quot;1&quot;,&quot;scope&quot;:&quot;x&quot;}</string>"""))
    }
}
