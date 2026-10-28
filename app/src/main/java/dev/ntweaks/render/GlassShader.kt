// The rounded-edge profile (circleMap) and the inward sign of the refraction follow Kyant0/AndroidLiquidGlass
// (https://github.com/Kyant0/AndroidLiquidGlass, Apache 2.0), as in ui/component/liquid/Lens.kt.
package dev.ntweaks.render

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import dev.ntweaks.clock.GlassParams
import kotlin.math.cos
import kotlin.math.sin

/**
 * What the liquid glass digits need for one draw: the look, the wallpaper behind (clock coordinates, already blurred
 * when frosted), the light, how much glass shows over the plain digits, and the frost 0..1.
 */
class GlassInput(val params: GlassParams, val content: Shader, val lightDeg: Float, val fade: Float, val frost: Float = 0f)

object GlassPath {
    /** RenderNodes only draw on a hardware canvas; anything else keeps the plain or frosted digits. */
    fun usable(hardware: Boolean, glass: Any?) = hardware && glass != null
}

/**
 * Liquid glass for any shape, after KernelSU's moving pill: each digit is a glass slab with a flat face and rounded
 * edges [GlassParams.bevelPx] wide that bend the wallpaper inward (circular profile, hardest at the outline) and split
 * it into colours. The edge direction comes from a wide ring of depth taps, so it turns smoothly round curves instead
 * of stepping texel by texel, and fades out on a thin stroke's ridge where its two edges meet. A 1dp stroke with a
 * 2dp inner bloom rings the outline, brightest facing the light and, weaker, at right angles to it (the pill's two
 * lights). The depth comes from [GlyphDepth]: true distances, so the edge keeps the font's corners.
 */
object GlassShader {
    val UNIFORMS = listOf("maxDepth", "bevel", "amount", "dispersion", "light", "rim", "glow", "reach", "haze", "saturation")

    const val SOURCE = """
uniform shader mask;
uniform shader content;
uniform float maxDepth;
uniform float bevel;
uniform float amount;
uniform float dispersion;
uniform float2 light;
uniform float rim;
uniform float glow;
uniform float reach;
uniform float haze;
uniform float saturation;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

float depthAt(float2 p) { return mask.eval(p).a * maxDepth; }

half4 main(float2 p) {
    float depth = depthAt(p);
    if (depth <= 0.0) return half4(0.0);
    // For a true distance field the ring gives the unit slope; it cancels to nothing on a ridge.
    float2 g = float2(0.0);
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7853982;
        float2 dir = float2(cos(a), sin(a));
        g += dir * depthAt(p + dir * reach);
    }
    g /= 4.0 * reach;
    float slope = length(g);
    float2 n = slope > 0.001 ? -g / slope : float2(0.0);
    float t = clamp(depth / bevel, 0.0, 1.0);
    float d = circleMap(1.0 - t) * amount * clamp(slope * 2.0, 0.0, 1.0);
    float2 s = p - n * d;
    float split = d * dispersion * 0.25;
    half3 c = half3(content.eval(s - n * split).r, content.eval(s).g, content.eval(s + n * split).b);
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    c = mix(c, half3(1.0), half(haze));
    float2 side = float2(-light.y, light.x);
    float spec = pow(abs(dot(n, light)), 1.5) + 0.4 * pow(abs(dot(n, side)), 1.5);
    float stroke = 1.0 - smoothstep(rim * 0.5, rim * 1.5, depth);
    float bloom = exp(-depth / glow) * (1.0 - stroke);
    c += half(stroke * (0.12 + 0.75 * spec) + bloom * 0.3 * spec);
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private var shader: RuntimeShader? = null

    /** The render effect for a node holding the digits' depth ([GlyphDepth]: [maxDepth] px at full alpha). */
    fun effect(p: GlassParams, content: Shader, lightDeg: Float, frost: Float, maxDepth: Float, density: Float): RenderEffect {
        val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
        val a = Math.toRadians(lightDeg.toDouble())
        s.setInputShader("content", content)
        s.setFloatUniform("maxDepth", maxDepth)
        s.setFloatUniform("bevel", p.bevelPx)
        s.setFloatUniform("amount", p.amountPx)
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("light", cos(a).toFloat(), sin(a).toFloat())
        s.setFloatUniform("rim", 1f * density)
        s.setFloatUniform("glow", 2f * density)
        s.setFloatUniform("reach", p.bevelPx * 0.35f)
        s.setFloatUniform("haze", 0.06f + 0.24f * frost.coerceIn(0f, 1f))
        s.setFloatUniform("saturation", 1.1f)
        return RenderEffect.createRuntimeShaderEffect(s, "mask")
    }
}
