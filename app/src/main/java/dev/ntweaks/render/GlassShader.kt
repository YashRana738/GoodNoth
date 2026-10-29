// The rounded-edge profile (circleMap) and the inward sign of the refraction follow Kyant0/AndroidLiquidGlass
// (https://github.com/Kyant0/AndroidLiquidGlass, Apache 2.0), as in ui/component/liquid/Lens.kt.
package dev.ntweaks.render

import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import dev.ntweaks.clock.GlassParams
import kotlin.math.cos
import kotlin.math.sin

/**
 * What the liquid glass digits need for one draw: the look, the wallpaper behind (clock coordinates, already blurred
 * when frosted), the light, how much glass shows over the plain digits, the tint and the white wash 0..1.
 */
class GlassInput(
    val params: GlassParams, val content: Shader, val lightDeg: Float, val fade: Float,
    val tint: Int = -1, val tintAmount: Float = 0f, val white: Float = 0f,
)

object GlassPath {
    /** RenderNodes only draw on a hardware canvas; anything else keeps the plain or frosted digits. */
    fun usable(hardware: Boolean, glass: Any?) = hardware && glass != null
}

/**
 * Liquid glass for any shape, after the iOS glass clock and Kyant's glass clock. Each character is a glass slab
 * whose edge is sharp at the outline and curves smoothly into a flat face. The edge is [GlassParams.bevelPx] wide,
 * or narrower on thin strokes ([GlassParams.share] of the character's own stroke half-width). It bends the
 * wallpaper inward ([GlassParams.amountPx]): an even slope whose inner [GlassParams.round] share rounds softly into
 * the face. The edge direction
 * comes from a wide ring of depth taps: it turns smoothly round curves and fades out where a stroke's two edges
 * meet. The colours split toward diagonal edges.
 *
 * The face is clear by default: it shows the wallpaper exactly. White washes it white, up to 50%. The
 * outer rim brightens facing the light and the curve darkens a little facing away; a thin glint runs on the outline. A tint
 * multiplies the glass toward its colour with a little of it washed in. The depth comes from [GlyphDepth]: true distances, so the edge keeps the font's corners.
 */
object GlassShader {
    /** Characters with their own stroke width: HH:mm. */
    const val SLOTS = 5

    val UNIFORMS = listOf("maxDepth", "bevel", "bend", "share", "dispersion", "light", "rim", "haze", "ridgeA", "ridgeB", "splits", "rounded", "tint")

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
uniform float4 ridgeA;
uniform float ridgeB;
uniform float4 splits;
uniform float rounded;
uniform float4 tint;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

float depthAt(float2 p) { return mask.eval(p).a * maxDepth; }

// The face: Frost's white wash, then the tint.
half3 material(half3 c) {
    c = mix(c, half3(1.0), half(haze));
    return mix(c, c * half3(tint.rgb) + half3(tint.rgb) * 0.15, half(tint.a));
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
    // its inner [rounded] share. The outline itself stays crisp: the clip is the font's own.
    float t = clamp(depth / edge, 0.0, 1.0);
    float curve = 1.0 - smoothstep(1.0 - clamp(rounded, 0.03, 1.0), 1.0, t);
    float d = curve * edge * bend * clamp(slope * 2.0, 0.0, 1.0);
    float2 s = p - (n + light * 0.55) * d;
    float split = d * dispersion * clamp(abs(n.x * n.y) * 2.0, 0.0, 1.0) * 0.5;
    half3 c = half3(content.eval(s - n * split).r, content.eval(s).g, content.eval(s + n * split).b);
    c = material(c);
    // Facing the light, only the outermost rim brightens and catches a sheen, as on iOS: lighting the whole curve
    // drew a second lit line where it meets the face. Facing away, the curve darkens.
    float facing = dot(n, light);
    float outer = 1.0 - smoothstep(0.0, max(edge * 0.4, rim * 3.0), depth);
    c *= half(1.0 + 0.65 * outer * max(facing, 0.0) - 0.35 * curve * max(-facing, 0.0));
    c += half(outer * pow(max(facing, 0.0), 2.2) * 0.42);
    // A glint right on the outline along the light; a faint rim on the far side.
    float side = pow(max(facing, 0.0), 2.0) + 0.15 * pow(max(-facing, 0.0), 3.0);
    c += half(side * 0.85 * (1.0 - smoothstep(0.0, rim * 2.5, depth)) + 0.05 * (1.0 - smoothstep(0.0, rim, depth)));
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    /** The face's white wash for [white] 0..1: none when clear. */
    fun haze(white: Float) = 0.5f * white.coerceIn(0f, 1f)

    private var shader: RuntimeShader? = null

    /**
     * The render effect for a node holding the digits' depth ([GlyphDepth]: [maxDepth] px at full alpha). [ridges]
     * holds each character's stroke half-width, left to right ([SLOTS]); [splits] where each character's slot ends.
     */
    fun effect(g: GlassInput, maxDepth: Float, density: Float, ridges: FloatArray, splits: FloatArray): RenderEffect {
        val p = g.params
        val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
        val a = Math.toRadians(g.lightDeg.toDouble())
        s.setInputShader("content", g.content)
        s.setFloatUniform("maxDepth", maxDepth)
        s.setFloatUniform("bevel", p.bevelPx)
        s.setFloatUniform("bend", p.amountPx / p.bevelPx)
        s.setFloatUniform("share", p.share)
        s.setFloatUniform("dispersion", p.dispersion)
        s.setFloatUniform("light", cos(a).toFloat(), sin(a).toFloat())
        s.setFloatUniform("rim", 1f * density)
        s.setFloatUniform("haze", haze(g.white))
        s.setFloatUniform("rounded", p.round)
        s.setFloatUniform("tint", Color.red(g.tint) / 255f, Color.green(g.tint) / 255f, Color.blue(g.tint) / 255f, g.tintAmount.coerceIn(0f, 1f))
        s.setFloatUniform("ridgeA", ridges[0], ridges[1], ridges[2], ridges[3])
        s.setFloatUniform("ridgeB", ridges[4])
        s.setFloatUniform("splits", splits[0], splits[1], splits[2], splits[3])
        return RenderEffect.createRuntimeShaderEffect(s, "mask")
    }
}
