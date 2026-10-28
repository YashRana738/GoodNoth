# Liquid glass lock screen clock

Date: 2026-10-28. Builds on the custom clock in Nothing's editor (`2026-10-28-goodnoth-stock-editor-design.md`).

## Goal

The custom clock's digits look like the liquid glass bubble in KernelSU's floating bottom bar (the bubble that appears when you press or drag the bar): clear glass objects sitting on the wallpaper. The wallpaper bends and splits into colours at each digit's edge, and a rim of light moves as the phone tilts. On the lock screen the glass shows the **live** wallpaper: the Atmosphere live wallpaper, frame by frame. It must not drain the battery.

## What the user asked for

- "True liquid glass", like the KernelSU bar bubble. A clear lens, not frosted digits.
- It refracts the live pixels of the wallpaper, including Nothing's Atmosphere live wallpaper (the owner's current lock screen).
- "I don't want it to eat battery." Everything else is the agent's call.

## The look

Each digit gets the five layers of the bubble (`FloatingBottomBar.kt`, the pressed indicator), shaped to the glyph instead of a rounded rectangle:

| Layer | The bubble | Clock at Strength 50 |
|---|---|---|
| Refraction: the wallpaper bends near the edge | height 10dp, amount 14dp | bevel 10dp, amount 14dp |
| Chromatic aberration on the bent edge | 0.5 | 0.5 |
| Specular rim that follows phone tilt | `BloomStroke`, gravity-rotated | a rim lit from the tilt angle, in the shader |
| Vibrancy | saturation 1.5 | saturation 1.5 |
| Inner shadow | — | a dark edge on the side away from the light, 15% black |

Strength scales the bevel and the amount linearly: Strength 100 is double the values above, and Strength 0 turns liquid glass off. The clock's colour (any mode: default, custom, Monet, gradient) tints the glass at 15% opacity, so the colour settings still mean something. There is no blur: the lens is clear.

The digit animations (slide, fade, roll, blur), the depth warp, and the morph to always-on keep working. The glass follows whatever shape the digits have in each frame.

## How it works

### Glyph lens (GPU height field)

KernelSU's lens uses an exact signed distance function, which only exists for a rounded rectangle. For glyphs, the surface of the glass is the digit mask blurred on the GPU. The blurred alpha is high in the middle of a stroke and slopes down to its edges, so its slope gives the edge normal.

In `DepthRenderer.draw`, on the hardware canvas:

1. A `RenderNode` records the digits in white: the same `drawDigits` call, so animation and warp come for free. Its render effect is a chain: a blur of bevel radius, then a `RuntimeShader`. The shader:
   - reads the slope of the blurred mask with four taps;
   - samples the wallpaper (`content`, a `BitmapShader` uniform) at the refracted position, three times for colour split;
   - adds vibrancy, the rim from the light angle, the inner shadow and the 15% tint.
2. The node's output is clipped to the sharp digits: the node is drawn inside a layer, and a `DST_IN` layer holding the digits is drawn on top of it. This keeps hairlines and the edge exact, even for strokes thinner than the bevel.

The node is drawn only when its input changes: a new wallpaper frame, a light-angle step, an animation frame, or the minute.

### Wallpaper pixels (`WallpaperFeed`)

`WallpaperFeed` gives the renderer a shader holding the wallpaper under the clock, in the clock's own coordinates. The box is padded by the maximum refraction amount, because the glass samples outside the digits.

- **Live wallpaper on the lock screen (SystemUI):**
  - It captures the display without SystemUI's own notification shade window, which leaves only the wallpaper. SystemUI holds `READ_FRAME_BUFFER` and `CAPTURE_BLACKOUT_CONTENT` (checked on the device).
  - The capture is cropped to the padded clock box, at half resolution, and asynchronous. It never blocks SystemUI's main thread.
  - Captures are paced by `Choreographer` at a capped rate. The default cap is 30 fps; the spike sets the final value.
- **Photo wallpaper, the editor preview, or any time a live capture fails:** today's `Backdrop` still image, with the blur set to its minimum. No captures run.
- Captured frames live only in memory, as hardware buffers. They are never written to disk or logged.

### When anything runs (battery)

`FeedGate` is a pure function deciding whether the tilt sensor and the live capture run. The tilt sensor runs only when the first three conditions hold; the capture also needs the fourth:

- Strength > 0;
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

1. **Gate closed:** with the screen off, the always-on display, unlocked, occluded, or Strength 0:
   - zero captures, read from a capture counter logged at debug level;
   - no GoodNoth sensor listener in `dumpsys sensorservice`.
2. **Lock screen idle for 60 s with Strength 50:** SystemUI's CPU time (`utime + stime` from `/proc/<pid>/stat`) rises by no more than 15% over the same 60 s at Strength 0.
3. **Smoothness:** the janky-frame percentage in `dumpsys gfxinfo com.android.systemui` is no more than 2 points above the Strength 0 run over the same 60 s.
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

The setting lives in Nothing's editor, Colour section, under the existing **See-through** caption. Clock face settings stay in Nothing's editor.

| Key | Value |
|---|---|
| `clock_liquid` | Int 0..100, Strength. 0 = off (the default) |

- It is a slider labelled **Liquid glass**, from 0 to 100%.
- When it is above 0, the Transparency and Blur sliders are hidden, because liquid glass replaces frosted see-through.
- The key goes in `Keys.CLOCK_KEYS`, is staged in the editor's draft like the other clock keys, and is committed on Done.

## Units

| Unit | File | Does |
|---|---|---|
| `GlassParams` | `clock/GlassParams.kt` | Strength and density give the bevel, refraction, dispersion and tint alpha. Pure, tested. |
| `TiltMath` | `clock/TiltMath.kt` | Gravity to angle, the low-pass, and the 2° step. Pure, tested. |
| `FeedGate` | `clock/FeedGate.kt` | The gate's conditions as a data class, giving open or closed. Pure, tested. |
| `GlassShader` | `render/GlassShader.kt` | The AGSL source and its uniforms. |
| Glass path | `render/DepthRenderer.kt` | The node, the clip and the fade, alongside the frosted path. |
| `WallpaperFeed` | `hook/clock/WallpaperFeed.kt` | Live capture, or the fallback to `Backdrop`. Owns the `Choreographer` pacing. |
| `TiltLight` | `hook/clock/TiltLight.kt` | The sensor's lifetime, tied to `FeedGate`. |
| Editor slider | `hook/stock/CustomSections.kt` | The **Liquid glass** slider. |

`FaceDrawHook` wires these together: it reads `clock_liquid`, opens or closes the gate each draw, and hands the feed's shader and the light angle to the renderer.

## Error handling

- `RuntimeShader` fails to compile, or the capture throws: log once, then fall back to the frosted path, or to plain digits if there is no backdrop either. The clock never goes blank.
- The capture returns nothing, or the feed has no frame yet: use the `Backdrop` still image.
- A shade window that can't be found: no live capture, still image only.

## Testing

- **Unit tests (JVM):** `GlassParams` mapping, `TiltMath` (angle, filter, 2° step), `FeedGate` (every closing condition on its own, and all-open), and the `clock_liquid` read with out-of-range fallback.
- **On the device, under the existing phone rules:**
  - lock screen shots cropped to the clock, with Strength 0, 50 and 100;
  - the editor preview;
  - the four budget measurements above;
  - the gate closing for screen off, always-on display, unlock, camera over the lock screen, and Strength 0.

## Out of scope

- Liquid glass on Nothing's own clock faces, the date, or the status bar clock.
- Live capture in the editor preview: it uses the still preview image.
- A per-layer settings panel (separate rim, dispersion or tint controls). Strength is the one control.
