// The refraction profile (circleMap) and its sign follow Kyant0/AndroidLiquidGlass
// (https://github.com/Kyant0/AndroidLiquidGlass, Apache 2.0), as in ui/component/liquid/Lens.kt.
package dev.ntweaks.render

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import dev.ntweaks.clock.GlassParams
import kotlin.math.cos
import kotlin.math.sin

/** What the liquid glass digits need for one draw: the look, the wallpaper behind (clock coordinates), the light, and how much glass shows over the plain digits. */
class GlassInput(val params: GlassParams, val content: Shader, val lightDeg: Float, val fade: Float)

object GlassPath {
    /** RenderNodes only draw on a hardware canvas; anything else keeps the plain or frosted digits. */
    fun usable(hardware: Boolean, glass: Any?) = hardware && glass != null
}

/**
 * KernelSU's pressed-bubble glass for any shape: the digits blurred by the bevel are the glass's height, its slope
 * the edge normal. The wallpaper bends inward near the edge and splits into colours; the rim facing the light
 * shines, the far side darkens, saturation rises, and the clock's colour tints it lightly.
 */
object GlassShader {
    val UNIFORMS = listOf("bevel", "amount", "dispersion", "light", "tint", "saturation", "shadow")

    const val SOURCE = """
uniform shader mask;
uniform shader content;
uniform float bevel;
uniform float amount;
uniform float dispersion;
uniform float2 light;
uniform half4 tint;
uniform float saturation;
uniform float shadow;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

half4 main(float2 p) {
    // The blurred mask is 8-bit: over 1 px its slope is mostly rounding noise, so measure it across a step that
    // grows with the bevel, and let the bend fade out where the slope is too shallow to trust.
    float e = max(1.0, bevel * 0.08);
    float h = mask.eval(p).a;
    float2 g = float2(mask.eval(p + float2(e, 0.0)).a - mask.eval(p - float2(e, 0.0)).a,
                      mask.eval(p + float2(0.0, e)).a - mask.eval(p - float2(0.0, e)).a);
    float slope = length(g);
    float2 n = slope > 0.0001 ? -g / slope * smoothstep(0.01, 0.04, slope) : float2(0.0);
    float t = smoothstep(0.5, 0.95, h);
    float d = circleMap(1.0 - t) * amount;
    float2 s = p - n * d;
    half3 c = half3(content.eval(s - n * d * dispersion * 0.5).r,
                    content.eval(s).g,
                    content.eval(s + n * d * dispersion * 0.5).b);
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    float edge = 1.0 - t;
    c *= 1.0 - half(max(dot(n, -light), 0.0) * edge * shadow);
    c += half(pow(max(dot(n, light), 0.0), 3.0) * edge * 0.6);
    c = mix(c, tint.rgb, tint.a);
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private var shader: RuntimeShader? = null

    /** The render effect for a node holding the digits in white: blur them into the height field, then the glass. */
    fun effect(p: GlassParams, content: Shader, lightDeg: Float, tint: Int): RenderEffect {
        val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
        val a = Math.toRadians(lightDeg.toDouble())
        s.setInputShader("content", content)
        s.setFloatUniform("bevel", p.bevelPx)
        s.setFloatUniform("amount", p.amountPx)
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("light", cos(a).toFloat(), sin(a).toFloat())
        s.setFloatUniform("tint", android.graphics.Color.red(tint) / 255f, android.graphics.Color.green(tint) / 255f, android.graphics.Color.blue(tint) / 255f, p.tintAlpha)
        s.setFloatUniform("saturation", 1.5f)
        s.setFloatUniform("shadow", 0.15f)
        return RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(s, "mask"),
            RenderEffect.createBlurEffect(p.bevelPx, p.bevelPx, Shader.TileMode.DECAL),
        )
    }
}
