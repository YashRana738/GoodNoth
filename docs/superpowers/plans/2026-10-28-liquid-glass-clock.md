# Liquid Glass Clock Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The custom lock screen clock's digits become KernelSU-bubble liquid glass, refracting the live wallpaper, within a measured battery budget.

**Architecture:**
- **Renderer:** the digits are recorded white into a `RenderNode`. The node's render effect chains a blur (the glass height field) into an AGSL shader, which refracts a wallpaper shader and adds dispersion, vibrancy, a tilt-lit rim, an inner shadow and a tint. The result is clipped to the sharp digits with `DST_IN`.
- **Wallpaper pixels:** SystemUI captures the display without its own shade window, cropped to the clock and paced by `Choreographer`. Pure gates decide when the capture and the tilt sensor may run.
- **Elsewhere:** the editor preview and photo wallpapers use today's `Backdrop` still image.

**Tech Stack:** Kotlin, libxposed API 102 hooks in SystemUI and `com.nothing.wallpaper`, `android.graphics.RuntimeShader` / `RenderEffect` / `RenderNode` (minSdk 36), hidden `ScreenCapture` APIs reached by reflection, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-10-28-liquid-glass-clock-design.md`

## Global Constraints

- **Branch:** work on a new branch `feat/liquid-glass-clock`, cut from the current `feat/app-miuix` HEAD. The app branch is not merged yet.
- **Tests:** `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`, which prints `<N> tests, 0 failures`. Never run it in parallel with an assemble. Build with `./gradlew -q :app:assembleDebug`.
- **Look at Strength 50:** bevel 10dp, refraction amount 14dp, chromatic aberration 0.5, saturation 1.5, inner shadow 15% black, tint is the clock ink at 15% opacity, no blur. Strength scales bevel and amount linearly (100 = double); 0 = off.
- **Setting:** `clock_liquid`, Int 0..100, default 0. Editor slider label **Liquid glass**, unit `%`, under the **See-through** caption. Transparency and Blur are hidden while it is above 0.
- **Gate:**
  - tilt runs when Strength > 0, the screen is interactive, doze < 1, and the clock view is attached, shown and its window visible;
  - capture additionally needs a live lock wallpaper, and runs in SystemUI only.
- **Capture:** asynchronous, cropped to the clock box padded by the refraction amount, half resolution, at most one in flight, default cap 30 fps (the spike may lower it). Frames stay in memory only. Never written to disk or logged.
- **Tilt:** gravity sensor at `SENSOR_DELAY_UI`, low-pass, redraw only on a ≥ 2° step. The angle is offset by −45°, so an upright phone is lit from the top left. The editor uses that fixed light and no sensor.
- **Always-on display:** dozing draws plain digits; during the morph the glass layer's alpha is `1 − doze`.
- **Failure:** any shader or capture failure logs once, then falls back to frosted, or to plain digits. The clock never goes blank. A software canvas always takes the old path.
- **Phone rules:**
  - Check the user isn't using the phone before driving it, and stop if they are.
  - Never `am force-stop com.nothing.wallpaper`.
  - Don't look at notifications; crop lock screen shots to the clock; delete shots that catch other apps or notifications.
  - Never type a PIN.
  - Snapshot settings and restore test changes; don't revert the user's saved settings.
  - Set `stay_on_while_plugged_in 7` for a session and restore it to `0` after.
  - No Frida.
  - adb is `/c/android/platform-tools/adb` with `MSYS_NO_PATHCONV=1`.

## Review Focus

1. **A software canvas** (editor tiles or any bitmap-backed draw): `drawRenderNode` throws on it. The renderer must take the old path. This is pinned by a `GlassPath.usable` test in Task 3.
2. **The gate flickering open and closed every frame** during wake (doze 0.99 → 0) and unlock slides: register and unregister churn costs more than it saves. Gate changes are acted on once per change, not once per draw. This is pinned by the `Edge` test in Task 2.
3. **A capture result arriving after the gate closed, or after the view detached:** it must close its buffer and not invalidate. This is checked in Task 5's device step: screen off mid-capture, then the log shows no draw.
4. **Angle wrap at ±180°** in the low-pass: a phone turned upside down must not spin the light the long way round. Pinned in Task 2.
5. **Strength out of range or of the wrong type** in Secure JSON (−5, 300, "50"): it reads as 0 (off), not as a crash or as maximum. Pinned in Task 1.

---

### Task 1: Strength setting, glass parameters, editor slider

**Files:**
- Modify: `app/src/main/java/dev/ntweaks/Keys.kt` (add `CLOCK_LIQUID`, include it in `CLOCK_KEYS`)
- Modify: `app/src/main/java/dev/ntweaks/clock/ColorResolver.kt` (`ColorPrefs.liquid`)
- Create: `app/src/main/java/dev/ntweaks/clock/GlassParams.kt`
- Modify: `app/src/main/java/dev/ntweaks/hook/stock/CustomSections.kt:129-134`
- Test: `app/src/test/java/dev/ntweaks/clock/GlassParamsTest.kt`, `app/src/test/java/dev/ntweaks/clock/ColorPrefsTest.kt`

**Interfaces:**
- Produces:
  - `Keys.CLOCK_LIQUID = "clock_liquid"`;
  - `ColorPrefs.liquid: Int` (0..100, default 0);
  - `data class GlassParams(val bevelPx: Float, val amountPx: Float, val dispersion: Float, val tintAlpha: Float)` with `companion fun of(strength: Int, density: Float): GlassParams?` (null when strength ≤ 0).

- [ ] **Step 1: Create the branch**

Run: `git switch -c feat/liquid-glass-clock`
Expected: `Switched to a new branch 'feat/liquid-glass-clock'`

- [ ] **Step 2: Write the failing tests**

```kotlin
// GlassParamsTest
@Test fun offAtZero() = assertNull(GlassParams.of(0, 3f))
@Test fun bubbleValuesAtFifty() {
    val p = GlassParams.of(50, 3f)!!
    assertEquals(30f, p.bevelPx, 0.01f); assertEquals(42f, p.amountPx, 0.01f)
    assertEquals(0.5f, p.dispersion, 0f); assertEquals(0.15f, p.tintAlpha, 0f)
}
@Test fun doubleAtHundred() = assertEquals(84f, GlassParams.of(100, 3f)!!.amountPx, 0.01f)
@Test fun clampsAboveHundred() = assertEquals(GlassParams.of(100, 3f), GlassParams.of(300, 3f))

// ColorPrefsTest additions
@Test fun liquidDefaultsOff() = assertEquals(0, ColorPrefs.read(emptyMap<String, Any>()).liquid)
@Test fun liquidReads() = assertEquals(70, ColorPrefs.read(mapOf("clock_liquid" to 70)).liquid)
@Test fun liquidOutOfRangeIsOff() {
    assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to -5)).liquid)
    assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to 300)).liquid)
    assertEquals(0, ColorPrefs.read(mapOf("clock_liquid" to "50")).liquid)
}
@Test fun liquidIsAClockKey() = assertTrue(dev.ntweaks.Keys.isClock("clock_liquid"))
```

- [ ] **Step 3: Run the tests to verify they fail**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
Expected: compile failure (`Unresolved reference: GlassParams` / `liquid`).

- [ ] **Step 4: Implement**

- `GlassParams.of`: clamp strength to 0..100; `bevelPx = 10 * density * s / 50`, `amountPx = 14 * density * s / 50`, dispersion `0.5f`, tint `0.15f`.
- `ColorPrefs.liquid`: read with `(all[Keys.CLOCK_LIQUID] as? Int)?.takeIf { it in 0..100 } ?: 0`.
- Editor: after the Blur slider, add `slider(ctx, "Liquid glass", 0, 100, 1, "%", Keys.CLOCK_LIQUID) { ColorPrefs.read(it).liquid }`. Hide the Transparency and Blur rows while `liquid > 0`: give Transparency a `val` and extend the existing refresher, so Blur shows only when `alpha < 100 && liquid == 0`.

- [ ] **Step 5: Run the tests to verify they pass**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
Expected: `145 tests, 0 failures` (137 + 8).

- [ ] **Step 6: Commit**

```bash
git add -A app/src && git commit -m "feat(clock): liquid glass strength setting and parameters"
```

---

### Task 2: Tilt maths, gates, frame pacer

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/TiltMath.kt`, `app/src/main/java/dev/ntweaks/clock/FeedGate.kt`
- Test: `app/src/test/java/dev/ntweaks/clock/TiltMathTest.kt`, `app/src/test/java/dev/ntweaks/clock/FeedGateTest.kt`

**Interfaces:**
- Produces:
  - **`TiltMath`:**
    - `fun angle(gx: Float, gy: Float): Float`: screen-space light angle in degrees, `atan2(-gy, gx)` in degrees, minus 45, normalised to (−180, 180];
    - `const val EDITOR = -135f`;
    - `fun lowPass(prev: Float, next: Float, k: Float = 0.2f): Float`: moves along the shorter way round, normalised;
    - `fun stepped(drawn: Float, now: Float, step: Float = 2f): Boolean`: the shorter-way difference is ≥ step.
  - **`FeedGate`:**
    - `data class GateState(val strength: Int, val interactive: Boolean, val doze: Float, val clockShown: Boolean, val liveWallpaper: Boolean)`;
    - `object FeedGate { fun tilt(s: GateState): Boolean; fun capture(s: GateState): Boolean }`;
    - `class Edge { fun changed(open: Boolean): Boolean }`: true only on the first call, and when the value flips.
  - **`FramePacer`** (in `FeedGate.kt`): `class FramePacer(capFps: Int) { fun due(nowNanos: Long): Boolean }`. True on the first call, then once elapsed ≥ 0.9 × (1e9 / cap). A true result records `now`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TiltMathTest
@Test fun uprightIsTopLeft() = assertEquals(-135f, TiltMath.angle(0f, 9.8f), 0.5f)
@Test fun editorMatchesUpright() = assertEquals(TiltMath.EDITOR, TiltMath.angle(0f, 9.8f), 0.5f)
@Test fun lowPassGoesTheShortWay() = assertEquals(174f, TiltMath.lowPass(170f, -170f, 0.2f), 0.5f) // 170 → -170 is +20° (170 + 0.2 × 20), not −340°
@Test fun stepNeedsTwoDegrees() { assertFalse(TiltMath.stepped(10f, 11.5f)); assertTrue(TiltMath.stepped(10f, 12f)) }
@Test fun stepAcrossWrap() = assertTrue(TiltMath.stepped(179f, -178f))

// FeedGateTest
private val open = GateState(50, interactive = true, doze = 0f, clockShown = true, liveWallpaper = true)
@Test fun allOpen() { assertTrue(FeedGate.tilt(open)); assertTrue(FeedGate.capture(open)) }
@Test fun strengthZeroCloses() = assertFalse(FeedGate.tilt(open.copy(strength = 0)))
@Test fun screenOffCloses() = assertFalse(FeedGate.tilt(open.copy(interactive = false)))
@Test fun fullDozeCloses() = assertFalse(FeedGate.tilt(open.copy(doze = 1f)))
@Test fun hiddenClockCloses() = assertFalse(FeedGate.tilt(open.copy(clockShown = false)))
@Test fun photoWallpaperTiltsButNeverCaptures() { val p = open.copy(liveWallpaper = false); assertTrue(FeedGate.tilt(p)); assertFalse(FeedGate.capture(p)) }
@Test fun edgeFiresOnlyOnChange() { val e = Edge(); assertTrue(e.changed(true)); assertFalse(e.changed(true)); assertTrue(e.changed(false)) }
@Test fun pacerAt30() { val p = FramePacer(30); assertTrue(p.due(0)); assertFalse(p.due(16_600_000)); assertTrue(p.due(33_300_000)) }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
Expected: compile failure (`Unresolved reference: TiltMath`).

- [ ] **Step 3: Implement the three files per the Interfaces block.** They are pure Kotlin, with no Android imports.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
Expected: `158 tests, 0 failures`.

- [ ] **Step 5: Commit**

```bash
git add -A app/src && git commit -m "feat(clock): tilt maths, glass gates and frame pacer"
```

---

### Task 3: Glass shader and renderer path (still wallpaper)

**Files:**
- Create: `app/src/main/java/dev/ntweaks/render/GlassShader.kt`
- Modify: `app/src/main/java/dev/ntweaks/render/DepthRenderer.kt` (`draw`)
- Modify: `app/src/main/java/dev/ntweaks/hook/clock/FaceDrawHook.kt` (wiring)
- Modify: `app/src/main/java/dev/ntweaks/hook/clock/Backdrop.kt` (allow blur 0 as the clear lens)
- Test: `app/src/test/java/dev/ntweaks/render/GlassShaderTest.kt`

**Interfaces:**
- Consumes: `GlassParams.of`, `ColorPrefs.liquid`, `TiltMath.EDITOR`.
- Produces:
  - **`object GlassShader`:**
    - `const val SOURCE: String`;
    - `val UNIFORMS = listOf("bevel", "amount", "dispersion", "light", "tint", "saturation", "shadow")`;
    - `fun effect(p: GlassParams, content: Shader, lightDeg: Float, tint: Int): RenderEffect`, which caches the `RuntimeShader` and rebuilds only the uniforms.
  - **`object GlassPath { fun usable(hardware: Boolean, glass: Any?): Boolean }`:** true only when both hold. Pure, so it can be tested.
  - **`class GlassInput(val params: GlassParams, val content: Shader, val lightDeg: Float, val fade: Float)`.**
  - **`DepthRenderer.glass: GlassInput?`:** set before each draw, like `backdrop`.

- [ ] **Step 1: Write the failing test**

```kotlin
class GlassShaderTest {
    @Test fun everyUniformIsDeclared() = GlassShader.UNIFORMS.forEach { assertTrue(it, Regex("uniform\\s+\\w+\\s+$it;").containsMatchIn(GlassShader.SOURCE)) }
    @Test fun maskAndContentAreShaders() { assertTrue("uniform shader mask;" in GlassShader.SOURCE); assertTrue("uniform shader content;" in GlassShader.SOURCE) }
    @Test fun softwareCanvasTakesOldPath() { assertFalse(GlassPath.usable(false, Any())); assertFalse(GlassPath.usable(true, null)); assertTrue(GlassPath.usable(true, Any())) }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
Expected: compile failure (`Unresolved reference: GlassShader`).

- [ ] **Step 3: Write `GlassShader.SOURCE`.** It is the algorithm the signature doesn't fix. Keep the Apache-2.0 credit line for Kyant0/AndroidLiquidGlass, because the `circleMap` profile and the sign of the refraction come from `ui/component/liquid/Lens.kt`.

```glsl
uniform shader mask;      // the digits, white, blurred by `bevel`: the glass height field
uniform shader content;   // the wallpaper, in clock coordinates
uniform float bevel; uniform float amount; uniform float dispersion;
uniform float2 light;     // unit vector, screen space, towards the light
uniform half4 tint;       // premultiplied ink at 15%
uniform float saturation; uniform float shadow;

float circleMap(float x) { return 1.0 - sqrt(1.0 - x * x); }

half4 main(float2 p) {
    float h = mask.eval(p).a;
    float2 g = float2(mask.eval(p + float2(1, 0)).a - mask.eval(p - float2(1, 0)).a,
                      mask.eval(p + float2(0, 1)).a - mask.eval(p - float2(0, 1)).a);
    float2 n = length(g) > 1e-4 ? -normalize(g) : float2(0);   // outward normal
    float t = clamp((h - 0.5) * 2.0, 0.0, 1.0);                  // 0 at the edge, 1 deep inside
    float d = circleMap(1.0 - t) * amount;
    float2 s = p - n * d;                                        // KernelSU's sign: sample inward
    half3 c = half3(content.eval(s - n * d * dispersion * 0.5).r,
                    content.eval(s).g,
                    content.eval(s + n * d * dispersion * 0.5).b);
    half lum = dot(c, half3(0.2126, 0.7152, 0.0722));
    c = mix(half3(lum), c, half(saturation));
    float edge = 1.0 - t;
    c *= 1.0 - half(max(dot(n, -light), 0.0) * edge * shadow);
    c += half(pow(max(dot(n, light), 0.0), 3.0) * edge * 0.6);
    c = mix(c, tint.rgb / max(tint.a, 0.001), tint.a);
    return half4(c, 1.0);
}
```

- [ ] **Step 4: Implement the renderer path and wiring.**
  - **`effect`:**
    - chain the effects with `RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "mask"), RenderEffect.createBlurEffect(bevel, bevel, Shader.TileMode.DECAL))`;
    - set `content` with `setInputShader`;
    - pass `light = (cos, sin)` of `lightDeg`, `saturation = 1.5`, `shadow = 0.15`, and `tint` = the ink colour with alpha × `tintAlpha`, premultiplied.
  - **`DepthRenderer.draw`:** when `GlassPath.usable(canvas.isHardwareAccelerated, glass)`:
    1. draw the plain digits with `ink`;
    2. record `drawDigits(…, Ink.Solid(-1))` into a reused `RenderNode` sized `w×h`, and set the effect;
    3. `saveLayer` with paint alpha = `fade × 255`, then `drawRenderNode`;
    4. `saveLayer` with a `DST_IN` paint, then `drawDigits` white;
    5. restore both layers.

    Otherwise use today's code unchanged.
  - **`FaceDrawHook`:**
    - when `colors.liquid > 0 && !s.dozing`, build `GlassParams.of(liquid, density)` and `content = Backdrop.shader(v, 0)`;
    - if `content` is null, set `glass = null`; then the frosted or plain path draws as before;
    - set `r.glass = GlassInput(params, content, TiltMath.EDITOR, 1f - (st.doze ?: 0f))`;
    - set `r.backdrop = null` while glass is set.

    Wrap the glass draw so an exception logs once (`loggedFailure` pattern, its own flag) and retries the old path in the same draw.
  - **`Backdrop`:** `down(0)` already gives 2, which is half resolution. No code change is needed if `shader(v, 0)` works. Confirm by reading `down`. Edit only if it doesn't.

- [ ] **Step 5: Run the tests and the build**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh && ./gradlew -q :app:assembleDebug && echo BUILD_OK`
Expected: `161 tests, 0 failures` then `BUILD_OK`.

- [ ] **Step 6: Commit**

```bash
git add -A app/src && git commit -m "feat(clock): liquid glass digits over the still wallpaper"
```

- [ ] **Step 7 (phone): Visual check in the editor**
  1. Install the build and restart the wallpaper app with a plain kill (`kill $(pidof com.nothing.wallpaper)`), never a force-stop.
  2. Open Nothing's editor, select the custom clock, set Liquid glass to 50.
  3. Take a screenshot cropped to the clock.

  Expected: the digits show the wallpaper bent at their edges with colour fringes and a top-left rim, with no blur. At 0 the clock looks as before.

  Restore the user's Liquid glass value (0) with Cancel, not Done.

---

### Task 4: Spike — live capture go / no-go (throwaway)

**Files:**
- Temporary only: `app/src/main/java/dev/ntweaks/hook/clock/CaptureProbe.kt`, called from the SystemUI clock draw behind `Log.isLoggable("NTweaksProbe", Log.DEBUG)`. Reverted at the end of the task.
- Modify (kept): the spec's new section `## Spike results`.

**Interfaces:**
- Produces, for Task 5:
  - the working capture call, with its exact reflective signature;
  - how the shade `SurfaceControl` is obtained;
  - `CAP_FPS` (30, 20 or 15), or **no-go**.

- [ ] **Step 1: Write the probe.** In SystemUI:
  1. Get the clock's root `ViewRootImpl` by reflection (`View.getViewRootImpl`), then `getSurfaceControl()`.
  2. Call `WindowManagerGlobal.getWindowManagerService().captureDisplay(displayId, args, listener)`, where:
     - `args` = `ScreenCapture.CaptureArgs.Builder()` + `setSourceCrop` (clock screen rect padded by `amountPx`) + `setFrameScale(0.5f)` + `setExcludeLayers(arrayOf(shadeSc))`;
     - the listener comes from `ScreenCapture.createSyncCaptureListener` or a `ScreenCaptureListener(Consumer)`.
  3. List the real method signatures first, with `javap` against the framework jar pulled from the phone (`adb pull /system/framework/framework.jar`), or with reflection logging. Adapt the call to what exists on SDK 36.
  4. If hidden-API reflection is denied in the hook, record it. Adding `org.lsposed.hiddenapibypass:hiddenapibypass` is allowed; it is the only dependency this plan may add.
  5. Log per capture: wall latency (request → callback), and `Bitmap` size. Write one PNG of a single capture to `/data/local/tmp/probe.png`, for this check only. Delete it after viewing.

- [ ] **Step 2: Run the probe on the phone**
  1. Snapshot the settings: `settings get global stay_on_while_plugged_in`.
  2. Set `stay_on_while_plugged_in 7`.
  3. `setprop log.tag.NTweaksProbe DEBUG`, then restart SystemUI.
  4. Show the lock screen without unlocking: key `26`, then `224`.

  Expected: the PNG shows only the wallpaper (no clock, no notifications, no lock icons). The logs show the latencies. If the PNG shows any UI or a notification, delete it unviewed beyond that fact, and record the leak.

- [ ] **Step 3: Measure at caps 30, 20 and 15.** For each cap, 60 s on the lock screen at Strength 50, then the same 60 s at Strength 0:
  - CPU: `pid=$(pidof com.android.systemui); awk '{print $14+$15}' /proc/$pid/stat` at the start and the end;
  - jank: `dumpsys gfxinfo com.android.systemui reset` at the start, then `dumpsys gfxinfo com.android.systemui | grep "Janky frames"` at the end.

  Expected: a table of CPU ticks and jank % per cap. **Go** = the highest cap where CPU(50) ≤ 1.15 × CPU(0) and jank(50) ≤ jank(0) + 2. **No-go** = none passes, or the PNG leaked UI.

- [ ] **Step 4: Record and revert**
  1. Write `## Spike results` into the spec: the call used, the signatures, the table, and the verdict with `CAP_FPS`.
  2. Delete `CaptureProbe.kt` and its call site.
  3. Restore `stay_on_while_plugged_in 0`, `setprop log.tag.NTweaksProbe ""`, and `rm /data/local/tmp/probe.png`.

  Run: `git status --short` → only the spec changed.

- [ ] **Step 5: Commit**

```bash
git add docs/superpowers/specs/2026-10-28-liquid-glass-clock-design.md && git commit -m "docs: liquid glass capture spike results"
```

**Stop point:** on **no-go**, tell the owner the numbers before Task 5. Task 5 then builds the one-shot variant: one capture per closed→open edge, and no pacer.

---

### Task 5: WallpaperFeed (live capture in SystemUI)

**Files:**
- Create: `app/src/main/java/dev/ntweaks/hook/clock/WallpaperFeed.kt`
- Modify: `app/src/main/java/dev/ntweaks/hook/clock/FaceDrawHook.kt`, `app/src/main/java/dev/ntweaks/hook/ModuleMain.kt` (pass `live = true` for SystemUI only)

**Interfaces:**
- Consumes:
  - `FeedGate.capture`, `Edge`, `FramePacer`, `GlassParams.amountPx`;
  - the Task 4 capture call and `CAP_FPS`.
- Produces:
  - `class WallpaperFeed(capFps: Int)`, created only in SystemUI;
  - `fun update(v: View, state: GateState)`: starts or stops a `Choreographer.FrameCallback` loop on gate edges only;
  - `fun shader(v: View): Shader?`: the latest frame as a `BitmapShader` in clock coordinates (scale 2, translated by `-padding`), or null;
  - `FaceDrawHook.install(m, env, prefs, live: Boolean)`.

- [ ] **Step 1: Implement**
  - The loop runs only while the gate is open. Each frame, `pacer.due(frameTimeNanos)` with no capture in flight requests one capture.
  - A result that arrives with the gate closed, or with the view detached, closes its `HardwareBuffer` and is dropped.
  - Otherwise the result replaces the frame (the old buffer is closed) and the view gets `postInvalidateOnAnimation()`.
  - A capture exception logs once, disables the feed for the process lifetime, and `shader` returns null.
  - Every 5 s while open, log `glass feed open, captures=<n>` at debug level. Never log pixel data.
  - **`GateState` in `FaceDrawHook`:**
    - `interactive` = `PowerManager.isInteractive`;
    - `doze` = `st.doze`;
    - `clockShown` = `v.isAttachedToWindow && v.isShown && v.windowVisibility == View.VISIBLE`;
    - `liveWallpaper` = `WallpaperManager.getWallpaperInfo(FLAG_LOCK) ?: getWallpaperInfo()` is non-null, cached for 5 s like `Backdrop`'s lock check.
  - The content is `feed.shader(v) ?: Backdrop.shader(v, 0)`.
  - The gate must close when the clock stops drawing (screen off, unlock). `onDraw` stops being called then, so also run `update` from the existing `watchMoves` pre-draw listener and from `View.OnAttachStateChangeListener.onViewDetachedFromWindow`, plus a `ACTION_SCREEN_OFF` receiver registered once per process.
  - **No-go variant:** replace the pacer with one capture per `Edge.changed(true)`.

- [ ] **Step 2: Run the tests and the build**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh && ./gradlew -q :app:assembleDebug && echo BUILD_OK`
Expected: `161 tests, 0 failures`, `BUILD_OK`.

- [ ] **Step 3 (phone): Gate closes**
  1. Install, restart SystemUI, Strength 50, lock screen on.
  2. Run `logcat -s NTweaks` for 20 s each in: lock screen, screen off, always-on display, unlocked home, camera opened over the lock screen (double-press power), and Strength 0.

  Expected: `glass feed open` lines only in the lock screen state. None in the other five. A capture landing during screen-off logs no draw.

- [ ] **Step 4 (phone): Live glass**
  On the lock screen with Atmosphere, take a screenshot cropped to the clock, twice, 2 s apart.

  Expected: the digits refract the wallpaper, and the two shots differ where Atmosphere moved.

- [ ] **Step 5: Commit**

```bash
git add -A app/src && git commit -m "feat(clock): live wallpaper feed for the liquid glass clock"
```

---

### Task 6: TiltLight

**Files:**
- Create: `app/src/main/java/dev/ntweaks/hook/clock/TiltLight.kt`
- Modify: `app/src/main/java/dev/ntweaks/hook/clock/FaceDrawHook.kt`

**Interfaces:**
- Consumes: `FeedGate.tilt`, `Edge`, `TiltMath.angle` / `lowPass` / `stepped`.
- Produces:
  - `class TiltLight`, SystemUI only;
  - `fun update(v: View, state: GateState)`: registers or unregisters on gate edges;
  - `val angle: Float`: starts at `TiltMath.EDITOR`.

- [ ] **Step 1: Implement**
  - Use `Sensor.TYPE_GRAVITY` at `SensorManager.SENSOR_DELAY_UI`.
  - On each event, `angle = lowPass(angle, angle(x, y))`. If `stepped(drawnAngle, angle)`, record `drawnAngle` and `postInvalidateOnAnimation()`.
  - Unregister in the same calls that stop the feed: gate edge, detach, screen off.
  - In `FaceDrawHook`, pass `tilt?.angle ?: TiltMath.EDITOR` as `lightDeg`.

- [ ] **Step 2: Run the tests and the build**

Run: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh && ./gradlew -q :app:assembleDebug && echo BUILD_OK`
Expected: `161 tests, 0 failures`, `BUILD_OK`.

- [ ] **Step 3 (phone): Sensor lifetime**
  `dumpsys sensorservice | grep -i -B1 -A1 "gravity" | grep -i systemui`, run on the lock screen, then with the screen off, then unlocked.

  Expected: a SystemUI gravity listener on the lock screen only, and none in the other two. Compare against a Strength 0 run, in case SystemUI holds its own gravity listener. Tilting the phone moves the rim on the clock.

- [ ] **Step 4: Commit**

```bash
git add -A app/src && git commit -m "feat(clock): tilt-lit rim for the liquid glass clock"
```

---

### Task 7: Battery budget sign-off

**Files:**
- Modify: `docs/superpowers/specs/2026-10-28-liquid-glass-clock-design.md` (`## Budget results`)

- [ ] **Step 1 (phone): Budgets 2 and 3.** Rerun Task 4 Step 3's measurement against the real build, with the feed, tilt and glass all on, at the chosen cap.
  Expected: CPU(50) ≤ 1.15 × CPU(0), and jank(50) ≤ jank(0) + 2. If it fails, lower `CAP_FPS` one step, rebuild, and rerun. Ledger it as a Ruling.

- [ ] **Step 2 (phone): Budget 1.** The Task 5 Step 3 and Task 6 Step 3 results stand as budget 1 if no code changed since. Otherwise rerun them.

- [ ] **Step 3 (phone): Budget 4.** Set a photo lock wallpaper only if the owner agrees, because it changes their wallpaper. Otherwise record this budget as unverified.
  With a photo wallpaper: `dumpsys gfxinfo com.android.systemui reset`, then 30 s still on the lock screen, then `Total frames rendered`.
  Expected: a low count (minute ticks and tilt steps only), and no `glass feed open` lines.

- [ ] **Step 4: Record and restore.** Write the numbers into `## Budget results`, then restore `stay_on_while_plugged_in 0` and any setting snapshot diffs.

Run: `git add docs/superpowers/specs/2026-10-28-liquid-glass-clock-design.md && git commit -m "docs: liquid glass battery budget results"`
Expected: one commit.
