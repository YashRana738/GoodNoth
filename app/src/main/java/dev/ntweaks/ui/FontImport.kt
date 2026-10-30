package dev.ntweaks.ui

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.system.Os
import dev.ntweaks.App
import dev.ntweaks.clock.FontSpec
import java.io.File
import java.io.FileOutputStream

/** The fonts the editor offers, and importing one: SystemUI reads it from the module's remote files. */
object FontImport {
    const val PREFIX = "font_"
    val BUNDLED = listOf("SofiaCondensed", "BigShoulders", "InterTight", "Outfit", "Manrope").map(FontSpec::Bundled)
    const val STOCK_PKG = "com.nothing.wallpaper"

    private val STOCK_NAMES = mapOf("nsegments_1_vf.otf" to "Segments", "space_age.ttf" to "Space Age")
    private val NOTHING_SYSTEM = listOf(
        "NType82-Headline.otf", "NType82-Regular.otf", "Ndot-55.otf", "Ndot-57.otf", "NDot55Caps.otf", "Ndot77JPExtended.ttf",
        "LetteraMonoLL-Regular.otf",
    )

    /** The fonts Nothing's own clock faces use: two from its wallpaper app, the rest from /system/fonts. */
    fun nothing(): List<FontSpec> = STOCK_NAMES.keys.map(FontSpec::Stock) +
        NOTHING_SYSTEM.filter { File("/system/fonts/$it").exists() }.map(FontSpec::System)

    /**
     * The imported file's name: [displayName] with [hash] (its content's CRC32) before the extension. A changed font of
     * the same name gets a new one, so choosing it changes the setting and SystemUI loads it instead of its cached copy.
     */
    fun remoteName(displayName: String?, hash: Long): String {
        val clean = (displayName ?: "font.ttf").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dot = clean.lastIndexOf('.').takeIf { it > 0 } ?: clean.length
        return PREFIX + clean.substring(0, dot) + "-%08x".format(hash) + clean.substring(dot)
    }

    fun label(spec: FontSpec) = when (spec) {
        is FontSpec.Bundled -> spec.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
        is FontSpec.System -> spec.file.substringBeforeLast('.')
        is FontSpec.Imported -> spec.name.removePrefix(PREFIX).substringBeforeLast('.').replace(HASH, "")
        is FontSpec.Stock -> STOCK_NAMES[spec.file] ?: spec.file.substringBeforeLast('.')
    }

    fun imported(): List<FontSpec> = App.service?.listRemoteFiles()?.filter { it.startsWith(PREFIX) }?.sorted()?.map(FontSpec::Imported).orEmpty()

    fun phone(): List<FontSpec> = File("/system/fonts").list().orEmpty()
        .filter { (it.endsWith(".ttf") || it.endsWith(".otf")) && !it.startsWith("Noto") && !it.contains("Emoji", true) && it !in NOTHING_SYSTEM }
        .sorted().map(FontSpec::System)

    /** For the app's own font samples; imported fonts come from the app's copy. */
    fun typeface(context: Context, spec: FontSpec, weight: Int = 600): Typeface? = runCatching {
        when (spec) {
            is FontSpec.Bundled -> Typeface.Builder(context.assets, "fonts/${spec.name}.ttf")
            is FontSpec.System -> Typeface.Builder("/system/fonts/${spec.file}")
            is FontSpec.Imported -> Typeface.Builder(File(dir(context), spec.name))
            is FontSpec.Stock -> Typeface.Builder(context.createPackageContext(STOCK_PKG, 0).assets, "fonts/${spec.file}")
        }.setFontVariationSettings("'wght' $weight").build()
    }.getOrNull()?.takeIf { it != Typeface.DEFAULT }

    /** Blocking. Copies the font at [uri] for SystemUI and for the app; null if it isn't a font or there's no service. */
    fun import(context: Context, uri: Uri): FontSpec.Imported? {
        val service = App.service ?: return null
        val display = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val tmp = File(dir(context).apply { mkdirs() }, "import.tmp")
        val crc = java.util.zip.CRC32()
        context.contentResolver.openInputStream(uri)?.use { i ->
            java.util.zip.CheckedInputStream(i, crc).use { c -> tmp.outputStream().use { c.copyTo(it) } }
        } ?: return null
        val spec = FontSpec.Imported(remoteName(display, crc.value))
        val local = File(dir(context), spec.name)
        if (!tmp.renameTo(local)) { tmp.delete(); return null }
        if (typeface(context, spec) == null) { local.delete(); return null }
        service.openRemoteFile(spec.name).use { pfd ->
            Os.ftruncate(pfd.fileDescriptor, 0) // replacing a longer font of the same name
            FileOutputStream(pfd.fileDescriptor).use { o -> local.inputStream().use { it.copyTo(o) } }
        }
        return spec
    }

    private fun dir(context: Context) = File(context.filesDir, "fonts")
    private val HASH = Regex("-[0-9a-f]{8}$")
}
