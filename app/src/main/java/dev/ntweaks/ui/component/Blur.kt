// Adapted from KernelSU (manager/app/src/main/java/me/weishu/kernelsu/ui/util/BlurExt.kt), GPL-3.0.
package dev.ntweaks.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.shader.isRenderEffectSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** The layer a bar blurs, or null with blur off or unsupported (bars then draw solid). */
@Composable
fun rememberBlurBackdrop(enabled: Boolean): LayerBackdrop? {
    if (!enabled || !isRenderEffectSupported()) return null
    val surface = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop { drawRect(surface); drawContent() }
}

/** [content] over a frosted copy of [backdrop]; plain [content] when there is none. */
@Composable
fun BlurredBar(backdrop: LayerBackdrop?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = if (backdrop == null) modifier else modifier.textureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadius = 25f,
            colors = BlurColors(blendColors = listOf(BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.87f)))),
        ),
    ) { content() }
}
