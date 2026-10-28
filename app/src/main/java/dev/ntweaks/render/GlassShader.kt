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
 * Liquid glass for any shape, after iOS's glass clock: clear inside, and a band [GlassParams.bevelPx] wide along the
 * outline where the wallpaper bends inward (KernelSU's lens profile) and splits into colours. A thin rim of light
 * runs along the outline, brightest on the edge facing the light and fainter on the opposite one; the far side of
 * the band darkens a touch. The depth comes from [GlyphDepth]: true distances, so the bevel keeps the font's corners.
 */
object GlassShader {
    val UNIFORMS = listOf("maxDepth", "bevel", "amount", "dispersion", "light", "rim", "saturation", "shadow")

    const val SOURCE = """
uniform shader mask;
uniform shader content;
uniform float maxDepth;
uniform float bevel;
uniform float amount;
uniform float dispersion;
uniform float2 light;
uniform float rim;
uniform float saturation;
uniform float shadow;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

float depthAt(float2 p) { return mask.eval(p).a * maxDepth; }

half4 main(float2 p) {
    float depth = depthAt(p);
    float2 g = float2(depthAt(p + float2(1.5, 0.0)) - depthAt(p - float2(1.5, 0.0)),
                      depthAt(p + float2(0.0, 1.5)) - depthAt(p - float2(0.0, 1.5)));
    float slope = length(g);
    float2 n = slope > 0.05 ? -g / slope : float2(0.0);
    float t = clamp(depth / bevel, 0.0, 1.0);
    float d = circleMap(1.0 - t) * amount;
    float2 s = p - n * d;
    float split = d * dispersion * 0.25;
    half3 c = half3(content.eval(s - n * split).r, content.eval(s).g, content.eval(s + n * split).b);
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    c = mix(c, half3(1.0), 0.06);
    float edge = 1.0 - t;
    c *= 1.0 - half(max(dot(n, -light), 0.0) * edge * edge * shadow);
    float facing = dot(n, light);
    float lit = pow(facing > 0.0 ? facing : -facing * 0.45, 1.5);
    c += half(lit * (1.0 - smoothstep(0.0, rim, depth)) * 0.75);
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private var shader: RuntimeShader? = null

    /** The render effect for a node holding the digits' depth ([GlyphDepth]: [maxDepth] px at full alpha). */
    fun effect(p: GlassParams, content: Shader, lightDeg: Float, maxDepth: Float, density: Float): RenderEffect {
        val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
        val a = Math.toRadians(lightDeg.toDouble())
        s.setInputShader("content", content)
        s.setFloatUniform("maxDepth", maxDepth)
        s.setFloatUniform("bevel", p.bevelPx)
        s.setFloatUniform("amount", p.amountPx)
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("light", cos(a).toFloat(), sin(a).toFloat())
        s.setFloatUniform("rim", 2.5f * density)
        s.setFloatUniform("saturation", 1.1f)
        s.setFloatUniform("shadow", 0.12f)
        return RenderEffect.createRuntimeShaderEffect(s, "mask")
    }
}
