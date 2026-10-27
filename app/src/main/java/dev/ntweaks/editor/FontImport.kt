package dev.ntweaks.editor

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
    private const val PREFIX = "font_"
    val BUNDLED = listOf("InterTight", "Outfit", "Manrope").map(FontSpec::Bundled)

    fun remoteName(displayName: String?) = PREFIX + (displayName ?: "font.ttf").replace(Regex("[^A-Za-z0-9._-]"), "_")

    fun label(spec: FontSpec) = when (spec) {
        is FontSpec.Bundled -> spec.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
        is FontSpec.System -> spec.file.substringBeforeLast('.')
        is FontSpec.Imported -> spec.name.removePrefix(PREFIX).substringBeforeLast('.')
    }

    fun imported(): List<FontSpec> = App.service?.listRemoteFiles()?.filter { it.startsWith(PREFIX) }?.sorted()?.map(FontSpec::Imported).orEmpty()

    fun phone(): List<FontSpec> = File("/system/fonts").list().orEmpty()
        .filter { (it.endsWith(".ttf") || it.endsWith(".otf")) && !it.startsWith("Noto") && !it.contains("Emoji", true) }
        .sorted().map(FontSpec::System)

    /** For the app's own font samples; imported fonts come from the app's copy. */
    fun typeface(context: Context, spec: FontSpec, weight: Int = 600): Typeface? = runCatching {
        when (spec) {
            is FontSpec.Bundled -> Typeface.Builder(context.assets, "fonts/${spec.name}.ttf")
            is FontSpec.System -> Typeface.Builder("/system/fonts/${spec.file}")
            is FontSpec.Imported -> Typeface.Builder(File(dir(context), spec.name))
        }.setFontVariationSettings("'wght' $weight").build()
    }.getOrNull()?.takeIf { it != Typeface.DEFAULT }

    /** Blocking. Copies the font at [uri] for SystemUI and for the app; null if it isn't a font or there's no service. */
    fun import(context: Context, uri: Uri): FontSpec.Imported? {
        val service = App.service ?: return null
        val display = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        val spec = FontSpec.Imported(remoteName(display))
        val local = File(dir(context).apply { mkdirs() }, spec.name)
        context.contentResolver.openInputStream(uri)?.use { i -> local.outputStream().use { i.copyTo(it) } } ?: return null
        if (typeface(context, spec) == null) { local.delete(); return null }
        service.openRemoteFile(spec.name).use { pfd ->
            Os.ftruncate(pfd.fileDescriptor, 0) // replacing a longer font of the same name
            FileOutputStream(pfd.fileDescriptor).use { o -> local.inputStream().use { it.copyTo(o) } }
        }
        return spec
    }

    private fun dir(context: Context) = File(context.filesDir, "fonts")
}
