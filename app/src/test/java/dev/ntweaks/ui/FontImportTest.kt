package dev.ntweaks.ui

import dev.ntweaks.clock.FontSpec
import org.junit.Assert.assertEquals
import org.junit.Test

class FontImportTest {
    @Test fun remoteNameIsSafe() {
        assertEquals("font_My_Font-0000002a.ttf", FontImport.remoteName("My Font.ttf", 42))
        assertEquals("font_.._.._etc_x-0000002a.otf", FontImport.remoteName("../../etc/x.otf", 42)) // no path separators survive
        assertEquals("font_font-0000002a.ttf", FontImport.remoteName(null, 42))
        assertEquals("font_Plain-0000002a", FontImport.remoteName("Plain", 42))
    }

    @Test fun labels() {
        assertEquals("Inter Tight", FontImport.label(FontSpec.Bundled("InterTight")))
        assertEquals("RobotoFlex-Regular", FontImport.label(FontSpec.System("RobotoFlex-Regular.ttf")))
        assertEquals("My_Font", FontImport.label(FontSpec.Imported("font_My_Font.ttf"))) // imported before the hash
        assertEquals("My_Font", FontImport.label(FontSpec.Imported("font_My_Font-0000002a.ttf")))
    }
}
