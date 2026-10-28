package dev.ntweaks.hook.clock

import android.content.Context
import android.graphics.Typeface
import android.util.Log
import dev.ntweaks.Keys
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.ui.FontImport
import io.github.libxposed.api.XposedInterface

/**
 * Typefaces for NTweaks' faces. Bundled fonts come from NTweaks' own assets, imported ones from the module's
 * remote files ([m]; null where there are none), phone fonts from /system/fonts. A font that won't load falls
 * back to the default bundled one.
 */
class FontLoader(private val m: XposedInterface?, private val context: Context) {
    private val cache = HashMap<Pair<FontSpec, Int>, Typeface>()
    private val failed = HashSet<FontSpec>()
    private val assets by lazy { context.createPackageContext(Keys.APP_PKG, 0).assets }
    private val stock by lazy { context.createPackageContext(FontImport.STOCK_PKG, 0).assets }

    fun typeface(spec: FontSpec, weight: Int): Typeface = cache.getOrPut(spec to weight) {
        runCatching { load(spec, weight) }.getOrNull()?.takeIf { it != Typeface.DEFAULT } ?: run {
            if (failed.add(spec)) Log.w(Keys.TAG, "font ${spec.encode()} failed")
            if (spec == FontSpec.DEFAULT) Typeface.DEFAULT else typeface(FontSpec.DEFAULT, weight)
        }
    }

    private fun load(spec: FontSpec, weight: Int): Typeface? {
        val axes = "'wght' $weight"
        return when (spec) {
            is FontSpec.Bundled -> Typeface.Builder(assets, "fonts/${spec.name}.ttf").setFontVariationSettings(axes).build()
            is FontSpec.System -> Typeface.Builder("/system/fonts/${spec.file}").setFontVariationSettings(axes).build()
            is FontSpec.Stock -> Typeface.Builder(stock, "fonts/${spec.file}").setFontVariationSettings(axes).build()
            is FontSpec.Imported -> (m ?: return null).openRemoteFile(spec.name).use { pfd ->
                Typeface.Builder(pfd.fileDescriptor).setFontVariationSettings(axes).build()
            }
        }
    }
}
