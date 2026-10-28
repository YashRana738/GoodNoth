# Liquid glass lock screen clock

Date: 2026-10-28. Builds on the custom clock in Nothing's editor (`2026-10-28-goodnoth-stock-editor-design.md`).

## Goal

The custom clock's digits look like the liquid glass bubble in KernelSU's floating bottom bar (the bubble that appears when you press or drag the bar): clear glass objects sitting on the wallpaper. The wallpaper bends and splits into colours at each digit's edge, and a rim of light moves as the phone tilts. On the lock screen the glass shows the **live** wallpaper: the Atmosphere live wallpaper, frame by frame. It must not drain the battery.

## What the user asked for

- "True liquid glass", like the KernelSU bar bubble. A clear lens, not frosted digits.
- It refracts the live pixels of the wallpaper, including Nothing's Atmosphere live wallpaper (the owner's current lock screen).
- "I don't want it to eat battery." Everything else is the agent's call.

## The look

Revised after the first device builds. The owner asked to match the iOS liquid glass clock: squircle corners stay squircle and the effect sits at the edges. Each digit is a slab with a flat face whose sides bend the light. The edges must curve smoothly, with no facets, like KernelSU's moving bottom-bar pill (the owner's reference). The iOS 26 Glass clock has bold, clear numerals with strong refraction that changes with the wallpaper, and light that glints as the phone tilts.

- **The face is a pane.** The wallpaper shows at full resolution (the wallpaper bitmap itself, mapped onto the clock; no copy), with softer contrast, saturation 1.25 and a 15% white wash, after Kyant's glass clock. A perfectly plain face made each digit vanish into an outline.
- **Angled edge.** From the owner's iOS screenshots and notes ("angled and softly curve around edges"): an even slope that bends the wallpaper by one even amount and is lit as one facet, softly rounding into the face over its inner Curve share (1 − smoothstep(1 − curve, 1, depth / band); default 25%, between the creased chamfer and the 40% the owner found "too much again"). The outline itself stays crisp, because the clip is the font's own. At Height 50 the band is 6dp, or less on thin strokes: at most 45% of the character's own stroke half-width, measured as the median depth of its distance-map ridge. At Refraction 50 the bend is 4× the band (owner: 2.5× was "too low"); 100 is 8×. The colours split toward diagonal edges (chromatic aberration 0.5).
- **Smooth turning.** The edge direction comes from a ring of 8 depth taps half the band away (at least 2 px). It turns smoothly round curves and fades out where a stroke's two edges meet.
- **Light.** The edge brightens by up to 40% facing the light (from the tilt angle) and darkens by up to 15% facing away. A thin glint runs on the outline along the light, the far side at half, and a faint 1dp line (6%) keeps the outline elsewhere.
- **The font's shape.** The lip follows the outline exactly. Squircle corners stay squircle, because the depth is a true distance, not a blur.
- **Height** scales the band, the bend and the stroke share linearly. 100 doubles them.
- **Tint** (any colour, Tint strength 0..100, default 0) multiplies the glass toward the colour with 15% of it washed in.
- **Frost** (0..100, default 0) blurs the wallpaper seen through the glass, using the same blur scale as the see-through Blur setting, and nothing else.
- **White** (0..100, default 0) washes the face white, up to 50%. At 0 the face is completely clear: no wash, contrast or saturation change (owner: "weird whitish tint, make it completely clear", then a slider for it).
- **Chromatic aberration** (0..100, default 50: the pill's 0.5 split) sets how far the edge splits the colours; 0 is off, 100 doubles it.

The digit animations (slide, fade, roll, blur), the depth warp, and the morph to always-on keep working. The glass follows whatever shape the digits have in each frame.

## How it works

### Glyph depth (distance maps)

`GlyphDepth` keeps one depth map per digit:
- an exact Euclidean distance transform (`DistanceField`) of the glyph as it is drawn, after the clock's stretch;
- built at half size, per 6% size step (`DistanceField.bucket`) and stretched in between so resizing and warping don't rebuild every frame (2–4 ms per map on the Phone 2), from the glyph's outline path (non-zero fill), with a 6% margin because a font's ink can run past its reported bounds, depth up to 20dp stored as alpha;
- with its stroke half-width (`DistanceField.ridge`), passed to the shader per character slot;
- cached per character and 16 px height step, 16 maps at most.

The colon dots get an analytic radial ramp instead.

In `DepthRenderer.draw`, on the hardware canvas:

1. A `RenderNode` records the depth maps in the digits' places. This is the same `drawDigits` pass, so animation and warp come for free. Its render effect is the glass `RuntimeShader`, which:
   - reads the depth's slope over a ring of taps for the edge normal;
   - samples the wallpaper (`content`, blurred by Frost) at the bent position, three times for the colour split;
   - adds the lift and the highlight.
2. The node's output is clipped to the sharp digits with a `DST_IN` layer, so the outline is the font's own.

### Wallpaper pixels (`Backdrop`)

- **Lock screen (SystemUI):** a snapshot of the wallpaper layer alone (`IWindowManager.screenshotWallpaper()`, which SystemUI may call). Nothing's lock wallpaper is a live one (Atmosphere, home and lock), so there is no image file to read; the snapshot holds no notifications or clock, because those are SystemUI's own windows above the wallpaper. One snapshot per wake, taken off the main thread; a null result (wallpaper not showing yet) retries after a second. The owner's wallpaper is static, so no stream is needed (owner: "just take a snapshot").
- **Editor preview:** the preview's own image.
- Snapshots live only in memory. They are never written to disk or logged.

### When anything runs (battery)

`FeedGate` is a pure function deciding whether the tilt sensor and the live capture run. The tilt sensor runs only when the first three conditions hold; the capture also needs the fourth:

- Height > 0;
- the screen is on and not dozing (doze amount < 1);
- the clock view is attached, shown, and its window is visible. This covers unlocked, occluded (camera over the lock screen), and the shade pulled down over the clock;
- the lock wallpaper is a live wallpaper. A photo wallpaper never captures.

When the gate closes, the `Choreographer` callback and the sensor listener are removed in the same frame. A closed gate keeps no timers, no sensor and no callbacks.

### Tilt light (`TiltLight`)

- It reads the gravity sensor at `SENSOR_DELAY_UI`, only while `FeedGate` is open.
- The angle is `atan2` of gravity x and y, then low-pass filtered.
- The clock redraws only when the filtered angle moves by 2° or more. A phone lying still redraws nothing.
- The angle is offset by −45°, as the bubble's is, so an upright phone is lit from the top left. The editor preview uses that fixed top-left light and registers no sensor.

### Always-on display

Dozing draws today's plain digits. During the wake and sleep morph, the glass fades as `1 − doze`. With doze at 1 nothing glass-related runs.

## Battery budget

These are the acceptance criteria, measured on the device with the Atmosphere wallpaper:

1. **Gate closed:** with the screen off, the always-on display, unlocked, occluded, or another colour style:
   - zero captures, read from a capture counter logged at debug level;
   - no GoodNoth sensor listener in `dumpsys sensorservice`.
2. **Lock screen idle for 60 s with Height 50:** SystemUI's CPU time (`utime + stime` from `/proc/<pid>/stat`) rises by no more than 15% over the same 60 s with the Default colour style.
3. **Smoothness:** the janky-frame percentage in `dumpsys gfxinfo com.android.systemui` is no more than 2 points above the Default colour style run over the same 60 s.
4. **Photo wallpaper:** the clock draws only on the minute, animation frames and tilt steps. No continuous frames.

If budget 2 or 3 fails at 30 fps, the cap drops (20 fps, then 15 fps) until it passes. If it still fails at 15 fps, the spike's no-go path applies.

## Spike first (go / no-go)

The first plan task is a throwaway probe, run in SystemUI. It answers three questions:

1. Does a display capture that excludes the notification shade window return only the wallpaper, with no lock screen UI and no notifications?
2. What does a half-resolution capture of the clock box cost per frame, in SystemUI CPU time and in latency?
3. Do budgets 2 and 3 hold at some rate of 15 fps or more?

- **Go:** live capture as designed, at the cap the spike measured.
- **No-go:** a live wallpaper is captured **once** each time the lock screen appears. That is one frame, so it costs nothing ongoing. The glass then shows that still frame. The owner is told the measured numbers before the rest is built.

## Settings

Liquid glass is its own colour style in Nothing's editor (owner's request). The Custom row reads **Solid · Monet · Gradient · Liquid glass**, two per row.

| Key | Value |
|---|---|
| `clock_color_mode` | adds `glass` |
| `clock_liquid` | Int 1..100, Height in glass mode. Missing or invalid reads 50 |
| `clock_liquid_curve` | Int 0..100, the edge's rounded share. Default 25 |
| `clock_liquid_bend` | Int 0..100, Refraction. Default 50 (4× the band) |
| `clock_liquid_tint` | ARGB Int, the tint colour. Default white |
| `clock_liquid_tint_amount` | Int 0..100, Tint strength. Default 0 |
| `clock_liquid_white` | Int 0..100, White. Default 0 (clear) |
| `clock_liquid_split` | Int 0..100, Chromatic aberration. Default 50 |

- In glass mode a **Liquid glass ›** row opens a page of its own (owner's request): Height, Curve, Refraction, Chromatic aberration, Frost, White, Tint and Tint strength. Back returns to the Style tab.
- **Blur animation.** Glass never smears: overlapping faint depth copies make false edges that warp the wallpaper. It shows one digit at a time, swapping at the widest blur, and the changing digits' glass goes through a real RenderEffect blur.
- The See-through section (Transparency, Blur) is hidden, and the ink is full opacity. Glass is see-through already.
- On the always-on display the clock draws Nothing's plain colour, white by default.
- The key goes in `Keys.CLOCK_KEYS`, is staged in the editor's draft like the other clock keys, and is committed on Done.

## Units

| Unit | File | Does |
|---|---|---|
| `GlassParams` | `clock/GlassParams.kt` | Height, Refraction, Curve and density give the band, the bend, the rounded share and the dispersion. Pure, tested. |
| `DistanceField` | `clock/DistanceField.kt` | Exact distance transform. Pure, tested (square corners stay square). |
| `GlyphDepth` | `render/GlyphDepth.kt` | Depth maps per digit, and the dots' ramps. |
| `TiltMath` | `clock/TiltMath.kt` | Gravity to angle, the low-pass, and the 2° step. Pure, tested. |
| `FeedGate` | `clock/FeedGate.kt` | The gate's conditions as a data class, giving open or closed. Pure, tested. |
| `GlassShader` | `render/GlassShader.kt` | The AGSL source and its uniforms. |
| Glass path | `render/DepthRenderer.kt` | The node, the clip and the fade, alongside the frosted path. |
| `WallpaperFeed` | `hook/clock/WallpaperFeed.kt` | Live capture, or the fallback to `Backdrop`. Owns the `Choreographer` pacing. |
| `TiltLight` | `hook/clock/TiltLight.kt` | The sensor's lifetime, tied to `FeedGate`. |
| Editor | `hook/stock/CustomSections.kt` | The **Liquid glass** colour style and its own page (Height, Curve, Refraction, Frost, Tint). |

`FaceDrawHook` wires these together: it reads `clock_liquid`, opens or closes the gate each draw, and hands the feed's shader and the light angle to the renderer.

## Error handling

- `RuntimeShader` fails to compile, or the capture throws: log once, then fall back to the frosted path, or to plain digits if there is no backdrop either. The clock never goes blank.
- The capture returns nothing, or the feed has no frame yet: use the `Backdrop` still image.
- A shade window that can't be found: no live capture, still image only.

## Testing

- **Unit tests (JVM):** `GlassParams` mapping, `TiltMath` (angle, filter, 2° step), `FeedGate` (every closing condition on its own, and all-open), and the `clock_liquid` read with out-of-range fallback.
- **On the device, under the existing phone rules:**
  - lock screen shots cropped to the clock, in the Default style and in Liquid glass at Height 1, 50 and 100;
  - the editor preview;
  - the four budget measurements above;
  - the gate closing for screen off, always-on display, unlock, camera over the lock screen, and another colour style.

## Out of scope

- Liquid glass on Nothing's own clock faces, the date, or the status bar clock.
- Live capture in the editor preview: it uses the still preview image.
- Separate rim or dispersion controls.
