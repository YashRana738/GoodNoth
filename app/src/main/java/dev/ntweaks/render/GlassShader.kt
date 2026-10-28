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
 * Liquid glass for any shape, after the iOS glass clock. Each character is a bevelled glass slab:
 * - a thin steep wall at the outline;
 * - a straight chamfer [GlassParams.bevelPx] wide, or narrower on thin strokes ([GlassParams.share] of the
 *   character's own stroke half-width);
 * - a sharp crease onto a flat face.
 *
 * The wall bends the wallpaper inward by up to 3x the chamfer's width, as iOS does. The chamfer shifts it by a
 * constant amount, and at the crease the bending stops at once. The edge direction comes from a wide ring of depth
 * taps: it turns smoothly round curves and fades out where a stroke's two edges meet. The colours split toward
 * diagonal edges.
 *
 * Kyant's glass-clock material applies: saturation 1.5 and a light white wash. The chamfer is shaded as one tilted
 * facet. The crease and the outer wall each catch a thin line along the light, the far side at half or dark. Frost
 * blurs the wallpaper (done by the caller) and thickens the wash. The depth comes from [GlyphDepth]: true
 * distances, so the bevel keeps the font's corners.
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
    // The slab's section: a steep rounded wall at the outline, a straight chamfer, then a sharp crease onto the
    // flat face. The chamfer's constant slope shifts the wallpaper by a constant amount, so the crease is where the
    // bending stops at once: the crisp inner line that makes it read as cut glass.
    float wall = min(rim, edge * 0.4);
    float chamfer = 1.0 - smoothstep(edge - 0.75, edge + 0.75, depth);
    float steep = circleMap(1.0 - clamp(depth / wall, 0.0, 1.0));
    float d = (0.35 + 0.65 * steep) * chamfer * edge * bend * clamp(slope * 2.0, 0.0, 1.0);
    float2 s = p - n * d;
    float split = d * dispersion * clamp(abs(n.x * n.y) * 2.0, 0.0, 1.0) * 0.5;
    half3 c = half3(content.eval(s - n * split).r, content.eval(s).g, content.eval(s + n * split).b);
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    c = mix(c, half3(1.0), half(haze));
    // The chamfer is one tilted facet: lit where it faces the light, shaded where it faces away.
    float facing = dot(n, light);
    c *= half(1.0 + chamfer * (0.3 * max(facing, 0.0) - 0.12 * max(-facing, 0.0)));
    // The crease catches a thin line: bright facing the light, dark facing away.
    float crease = 1.0 - smoothstep(0.0, rim * 0.6, abs(depth - edge));
    c += half(crease * (0.1 + 0.35 * max(facing, 0.0)));
    c *= half(1.0 - crease * 0.2 * max(-facing, 0.0));
    // A thin glint on the outer wall along the light; the far wall at half.
    float side = pow(max(facing, 0.0), 2.0) + 0.5 * pow(max(-facing, 0.0), 2.0);
    float glint = 0.65 * (1.0 - smoothstep(0.0, rim * 1.5, depth)) + 0.15 * (1.0 - smoothstep(0.0, rim * 4.0, depth));
    c += half(side * glint + 0.06 * (1.0 - smoothstep(0.0, rim, depth)));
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
        s.setFloatUniform("haze", 0.08f + 0.25f * frost.coerceIn(0f, 1f))
        s.setFloatUniform("saturation", 1.5f)
        s.setFloatUniform("ridgeA", ridges[0], ridges[1], ridges[2], ridges[3])
        s.setFloatUniform("ridgeB", ridges[4])
        s.setFloatUniform("splits", splits[0], splits[1], splits[2], splits[3])
        return RenderEffect.createRuntimeShaderEffect(s, "mask")
    }
}
