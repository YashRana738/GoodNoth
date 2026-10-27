package dev.ntweaks.editor

import dev.ntweaks.clock.FontSpec
import org.junit.Assert.assertEquals
import org.junit.Test

class FontImportTest {
    @Test fun remoteNameIsSafe() {
        assertEquals("font_My_Font.ttf", FontImport.remoteName("My Font.ttf"))
        assertEquals("font_.._.._etc_x.otf", FontImport.remoteName("../../etc/x.otf")) // no path separators survive
        assertEquals("font_font.ttf", FontImport.remoteName(null))
    }

    @Test fun labels() {
        assertEquals("Inter Tight", FontImport.label(FontSpec.Bundled("InterTight")))
        assertEquals("RobotoFlex-Regular", FontImport.label(FontSpec.System("RobotoFlex-Regular.ttf")))
        assertEquals("My_Font", FontImport.label(FontSpec.Imported("font_My_Font.ttf")))
    }
}
