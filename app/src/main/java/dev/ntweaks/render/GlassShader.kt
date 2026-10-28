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
 * Liquid glass for any shape, after the iOS glass clock and Kyant's glass clock. Each character is a glass slab
 * whose edge is sharp at the outline and curves smoothly into a flat face. The edge is [GlassParams.bevelPx] wide,
 * or narrower on thin strokes ([GlassParams.share] of the character's own stroke half-width). It bends the
 * wallpaper inward by 2.5x its width: an even slope that softly rounds into the face. The edge direction
 * comes from a wide ring of depth taps: it turns smoothly round curves and fades out where a stroke's two edges
 * meet. The colours split toward diagonal edges.
 *
 * The face is a pane, not a hole. The shader
 * applies a material after Kyant's: softer contrast, saturation 1.25, a 15% white wash that Frost thickens. The
 * curve brightens facing the light and darkens a little facing away; a thin glint runs on the outline. The depth comes from [GlyphDepth]: true distances, so the edge keeps the font's corners.
 */
object GlassShader {
    /** Characters with their own stroke width: HH:mm. */
    const val SLOTS = 5

    val UNIFORMS = listOf("maxDepth", "bevel", "bend", "share", "dispersion", "light", "rim", "haze", "saturation", "ridgeA", "ridgeB", "splits")

    const val SOURCE = """
uniform shader mask;
uniform shader content;
uniform float maxDepth;
uniform float bevel;
uniform float bend;
uniform float share;
uniform float dispersion;
uniform float2 light;
uniform float rim;
uniform float haze;
uniform float saturation;
uniform float4 ridgeA;
uniform float ridgeB;
uniform float4 splits;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

float depthAt(float2 p) { return mask.eval(p).a * maxDepth; }

// After Kyant's glass clock, so the face reads as a pane: softer contrast, a touch darker, more colour, a wash.
half3 material(half3 c) {
    c = (c - 0.5) * 0.85 + 0.5 - 0.04;
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    return mix(c, half3(1.0), half(haze));
}

float ridgeAt(float x) {
    if (x < splits.x) return ridgeA.x;
    if (x < splits.y) return ridgeA.y;
    if (x < splits.z) return ridgeA.z;
    if (x < splits.w) return ridgeA.w;
    return ridgeB;
}

half4 main(float2 p) {
    float depth = depthAt(p);
    // Outside every glyph (the clip keeps only the font's outline, whose soft edge may sit a pixel past the map's).
    if (depth <= 0.0 && depthAt(p + float2(1.5, 0.0)) + depthAt(p - float2(1.5, 0.0))
            + depthAt(p + float2(0.0, 1.5)) + depthAt(p - float2(0.0, 1.5)) <= 0.0) return half4(0.0);
    float edge = max(min(bevel, ridgeAt(p.x) * share), 2.0);
    // The flat face (most of each digit) shows the wallpaper straight through: no edge maths.
    if (depth > edge + 1.0) return half4(material(content.eval(p).rgb), 1.0);
    float reach = max(edge * 0.5, 2.0);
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
    // An angled edge: one even slope (one even bend, lit as one facet) that softly rounds into the flat face over
    // its inner 40%. The outline itself stays crisp: the clip is the font's own.
    float t = clamp(depth / edge, 0.0, 1.0);
    float curve = 1.0 - smoothstep(0.6, 1.0, t);
    float d = curve * edge * bend * clamp(slope * 2.0, 0.0, 1.0);
    float2 s = p - n * d;
    float split = d * dispersion * clamp(abs(n.x * n.y) * 2.0, 0.0, 1.0) * 0.5;
    half3 c = half3(content.eval(s - n * split).r, content.eval(s).g, content.eval(s + n * split).b);
    c = material(c);
    // The curve brightens facing the light (Kyant's glass clock) and darkens a little facing away.
    float facing = dot(n, light);
    c *= half(1.0 + 0.4 * curve * max(facing, 0.0) - 0.15 * curve * max(-facing, 0.0));
    // A thin glint right on the outline along the light; the far side at half.
    float side = pow(max(facing, 0.0), 2.0) + 0.5 * pow(max(-facing, 0.0), 2.0);
    c += half(side * 0.5 * (1.0 - smoothstep(0.0, rim * 1.5, depth)) + 0.06 * (1.0 - smoothstep(0.0, rim, depth)));
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private var shader: RuntimeShader? = null

    /**
     * The render effect for a node holding the digits' depth ([GlyphDepth]: [maxDepth] px at full alpha). [ridges]
     * holds each character's stroke half-width, left to right ([SLOTS]); [splits] where each character's slot ends.
     */
    fun effect(
        p: GlassParams, content: Shader, lightDeg: Float, frost: Float, maxDepth: Float, density: Float,
        ridges: FloatArray, splits: FloatArray,
    ): RenderEffect {
        val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
        val a = Math.toRadians(lightDeg.toDouble())
        s.setInputShader("content", content)
        s.setFloatUniform("maxDepth", maxDepth)
        s.setFloatUniform("bevel", p.bevelPx)
        s.setFloatUniform("bend", p.amountPx / p.bevelPx)
        s.setFloatUniform("share", p.share)
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("light", cos(a).toFloat(), sin(a).toFloat())
        s.setFloatUniform("rim", 1f * density)
        s.setFloatUniform("haze", 0.15f + 0.2f * frost.coerceIn(0f, 1f))
        s.setFloatUniform("saturation", 1.25f)
        s.setFloatUniform("ridgeA", ridges[0], ridges[1], ridges[2], ridges[3])
        s.setFloatUniform("ridgeB", ridges[4])
        s.setFloatUniform("splits", splits[0], splits[1], splits[2], splits[3])
        return RenderEffect.createRuntimeShaderEffect(s, "mask")
    }
}
