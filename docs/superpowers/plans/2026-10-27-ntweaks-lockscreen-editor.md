# NTweaks Lock Screen Editor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Samsung-style lock screen editor in NTweaks (drag/resize real clocks over the user's wallpaper), clock size/position/font/style for the lock screen, digit animations, a smooth AOD morph for Depth, and an auto-hidden widgets area.

**Architecture:** Pure rules (style parsing, font specs, warp maths, animation timing, editor geometry, widget rule) are plain Kotlin with JVM tests. SystemUI hooks extend the existing `hook/clock` package. The editor loads SystemUI's clock code into NTweaks' own process; `dev.ntweaks` joins the module scope, and the module installs the same clock hooks there through a marker method (`ClockHost.attach`) that passes only framework types across class loaders.

**Tech Stack:** Kotlin, AGP 9.4.1, Gradle 9.8.2, JDK 21, SDK 36, libxposed API/service 102.0.0, androidx.preference 1.2.1, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-10-27-ntweaks-lockscreen-editor-design.md`

## Global Constraints

- Package `dev.ntweaks`; branch `feat/phase0-1-clocks` (continue on it).
- Never write to a real partition. Root only for: `settings put/get secure`, `killall com.android.systemui`, `cmd overlay`, and copying wallpaper files from `/data/system/users/0/` into the app cache.
- Hooks: API 102 style `hook(executable).intercept { chain -> … chain.proceed() }`; each inside its feature's `runCatching`; a renderer exception falls back to the original draw for that frame and logs once.
- Pref keys only in `dev.ntweaks.Keys`. Remote prefs group `settings`.
- New keys and defaults (spec table, verbatim): `clock_scale` Float 0.5–3.0 (1.0; Depth 2.2), `clock_dx` Float −0.5…0.5 (0), `clock_dy` Float −0.5…0.5 (0), `clock_font` `bundled:<name>`|`system:<file>`|`file:<name>` (`bundled:InterTight`), `clock_weight` Int 100–900 (600), `clock_warp` Boolean (true), `clock_gap` Int dp 0–48 (0), `clock_anim` `none`|`slide`|`fade`|`roll` (`slide`), `hide_widgets` `auto`|`on`|`off` (`auto`). Out-of-range or garbage → default. `depth_weight` is removed.
- Bundled fonts (OFL): Inter Tight, Outfit, Manrope, variable `[wght]` TTFs from `github.com/google/fonts` `ofl/`, shipped with `OFL.txt`.
- Depth: `HH:mm` always; min digit height 15% of clock height; subject sampled on a 2 px grid, alpha > 64.
- Digit animation: 450 ms, decelerate, changed digits only, never while dozing.
- Cross-class-loader bridge (app ↔ module in NTweaks' process): framework types only (`ClassLoader`, `SharedPreferences`, `View`, `Bitmap`, `Rect`). Never pass Kotlin function types or app classes.
- Device commands via `adb shell su <<'EOF' … EOF`. The user unlocks the phone; never type the PIN; never capture notifications (crop screenshots to the clock/editor area).
- jadx never above `-Xmx3g -j 2`.
- Build: `./gradlew :app:assembleDebug`; tests: `./gradlew :app:testDebugUnitTest`; install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Review Focus

1. **Remote prefs missing new keys (fresh install, or old prefs with `depth_weight`).** Every hook reads through `ClockStyle.read`, which must yield defaults, not crash. Pinned by `ClockStyleTest.emptyPrefsGiveDefaults` and `ClockStyleTest.garbageFallsBack` (Task 2).
2. **AOD ↔ wake while the minute changes mid-morph.** Digit animation must not run while dozing and must not leave a digit half-slid. Pinned by `DigitAnimTest.noAnimationWhileDozing` and `DigitAnimTest.finishedAtOne` (Task 3).
3. **An imported font file that is corrupt or deleted.** SystemUI must fall back to the default bundled font. Pinned by Task 4 step "corrupt font" device check and `FontSpecTest.unknownPrefixIsDefault` (Task 2).
4. **Editor Cancel after moving the clock.** The real lock screen must not change. Pinned by Task 8's `DraftPrefsTest.cancelLeavesSourceUntouched` and device check.
5. **A clock dragged or scaled off-screen.** Geometry must clamp to the allowed area. Pinned by `EditorGeometryTest.dragClampsToArea` and `.scaleClamps` (Task 7).

---

## File Structure

```
app/src/main/
  assets/fonts/InterTight.ttf, Outfit.ttf, Manrope.ttf, OFL.txt       (T4)
  java/dev/ntweaks/
    Keys.kt                                   modify (T2): new keys, F_WIDGET_AREA, F_CLOCK_LAYOUT, F_EDITOR
    clock/ClockStyle.kt                        create (T2): ClockStyle + FontSpec + hidesWidgets rule
    clock/DepthWarp.kt                         modify (T3): MIN_FRACTION, morphHeight
    clock/DigitAnim.kt                         create (T3): changed digits, animation offsets
    clock/WarpKey.kt                           create (T3): warp-cache invalidation key
    clock/EditorGeometry.kt                    create (T7): clamp/snap/scale/mapping
    hook/ModuleMain.kt                         modify (T1, T6): dev.ntweaks case, new features
    hook/clock/EditorBridge.kt                 create (T1): hooks ClockHost.attach/setSubject in NTweaks' process
    hook/clock/DepthMask.kt                    modify (T1, T5): preview subject source; 2 px / alpha 64
    hook/clock/FontLoader.kt                   create (T4)
    hook/clock/FaceDrawHook.kt                 modify (T5): ClockStyle, doze morph, warp cache, animations
    hook/clock/ClockLayoutHook.kt              create (T6): scale + translation for all faces
    hook/clock/WidgetAreaHook.kt               create (T6)
    render/FaceRenderer.kt                     modify (T5): FaceState gains doze, prev, progress, anim
    render/DepthRenderer.kt                    modify (T5)
    render/DotSecondsRenderer.kt               modify (T5): digit animation
    editor/ClockHost.kt                        create (T1): load SystemUI code, create clocks, marker methods
    editor/DraftPrefs.kt                       create (T8): in-memory SharedPreferences, commit on Done
    editor/WallpaperSource.kt                  create (T8)
    editor/PreviewView.kt                      create (T8): display-sized layered preview + selection box
    editor/LockEditorActivity.kt               create (T8, T9)
    editor/FontImport.kt                       create (T9)
    ui/FaceListFragment.kt                     delete (T9); prefs_root.xml/prefs_clock.xml entries replaced
  res/layout/activity_lock_editor.xml, item_face.xml, item_font.xml    (T8, T9)
  resources/META-INF/xposed/scope.list         modify (T1): + dev.ntweaks
app/src/test/java/dev/ntweaks/clock/
  ClockStyleTest.kt, DigitAnimTest.kt, WarpKeyTest.kt, EditorGeometryTest.kt (create); DepthWarpTest.kt (modify)
app/src/test/java/dev/ntweaks/editor/DraftPrefsTest.kt  (create)
```

---

### Task 1: Feasibility probe — real Nothing clocks in NTweaks' process

The spec makes this task a gate. If it fails in a way no reasonable fix covers, **stop and ask the user** (spec fallback: renderers + Ndot name cards, spec revised).

**Files:**
- Create: `app/src/main/java/dev/ntweaks/editor/ClockHost.kt`, `app/src/main/java/dev/ntweaks/hook/clock/EditorBridge.kt`
- Modify: `app/src/main/resources/META-INF/xposed/scope.list` (+ `dev.ntweaks`), `hook/ModuleMain.kt`, `hook/clock/DepthMask.kt`, `AndroidManifest.xml` (temporary debug launcher activity is fine; Task 8 replaces it)

**Interfaces:**
- Produces (app side, `object ClockHost`):
  - `fun attach(cl: ClassLoader, prefs: SharedPreferences, root: View)` — no-op body; the module hooks it.
  - `fun setSubject(cutout: Bitmap?, at: Rect)` — no-op body; the module hooks it. `at` is the cut-out's rect in display coordinates.
  - `fun load(context: Context, prefs: SharedPreferences, root: View): Boolean` — creates the SystemUI package context (`CONTEXT_INCLUDE_CODE or CONTEXT_IGNORE_SECURITY`), calls `attach(ctx.classLoader, prefs, root)`, constructs `NTClockProvider(ctx, LayoutInflater.from(ctx), ctx.resources, false, vibrator)`; returns false (and logs) on any failure.
  - `fun create(id: String): View?` — `provider.createClock(ClockSettings)` → large clock view (find the accessor by reflection: `getLargeClock().getView()`). Build `ClockSettings` via its constructor whose first parameter is `String` (clock id); other params default/null.
  - `fun tick(view: View)` — calls the controller's time-tick event (`getLargeClock().getEvents().onTimeTick()`), whatever name the probe finds.
- Produces (module side): `EditorBridge.install(m: XposedModule, appCl: ClassLoader, onClocks: (ClassLoader, SharedPreferences) -> Unit)` — hooks `dev.ntweaks.editor.ClockHost.attach` / `setSubject` in the app's class loader; `attach` runs `onClocks` once per loaded class loader; `setSubject` forwards to `DepthMask.setPreview(cutout, at, root)`.
- `DepthMask.subjectTop(...)`: when a preview subject is set and the asking view's root is the editor `root`, map the view's position with `root.offsetDescendantRectToMyCoords` (display coordinates, unscaled) and sample the cut-out bitmap; otherwise the existing SystemUI path.

- [ ] **Step 1:** Add `dev.ntweaks` to `scope.list`. In `ModuleMain.onPackageLoaded` add a `Keys.APP_PKG` branch: `Feature(Keys.F_EDITOR) { EditorBridge.install(this, cl) { sysCl, draft -> install(clockFeatures(draft) { ClockEnvLocator.systemUi(sysCl) }) } }`. (`Keys.F_EDITOR = "editor"` added here.)
- [ ] **Step 2:** Write `ClockHost` and a bare debug activity `editor.DebugClockActivity` (exported, debug only) that loads the host and shows `create("NSEGMENTS")` and `create("NTWEAKS_DEPTH")` stacked full-width. It also writes one remote pref from intent extras, used by Tasks 5–6 before the editor exists: `--es key <name>` plus one of `--ef fvalue`, `--ei ivalue`, `--es svalue`, `--ez bvalue`, e.g. `adb shell am start -n dev.ntweaks/.editor.DebugClockActivity --es key clock_scale --ef fvalue 1.5`.
- [ ] **Step 3:** `./gradlew :app:assembleDebug` → `BUILD SUCCESSFUL`. Install; in Vector enable `dev.ntweaks` in the module's scope (`/data/adb/lspd/cli` or the manager); force-stop and open the debug activity.
- [ ] **Step 4:** Check `adb logcat -d -s NTweaks` and a cropped screenshot of the activity.
  Expected: log line `dev.ntweaks: N/N features` with `editor` not failed; the NSEGMENTS face and the Depth face both draw.
  If a hidden-API `NoSuchMethodError`/`NoSuchFieldError` appears: add `org.lsposed.hiddenapibypass:hiddenapibypass:6.1` and call `HiddenApiBypass.addHiddenApiExemptions("")` before `load`; ledger it as a Ruling.
- [ ] **Step 5:** Commit: `git commit -m "feat: real SystemUI clocks inside NTweaks (editor probe)"`.

---

### Task 2: ClockStyle, FontSpec, widgets rule

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/ClockStyle.kt`, `app/src/test/java/dev/ntweaks/clock/ClockStyleTest.kt`
- Modify: `Keys.kt` (keys `CLOCK_SCALE`, `CLOCK_DX`, `CLOCK_DY`, `CLOCK_FONT`, `CLOCK_WEIGHT`, `CLOCK_WARP`, `CLOCK_GAP`, `CLOCK_ANIM`, `HIDE_WIDGETS`; remove `DEPTH_WEIGHT`; `CLOCK_KEYS` = colour keys + all of these; `F_WIDGET_AREA = "widget_area"`, `F_CLOCK_LAYOUT = "clock_layout"`), `res/xml/prefs_clock.xml` (drop the `depth_weight` row)

**Interfaces:**
- Produces:
  - `sealed interface FontSpec { data class Bundled(val name: String); data class System(val file: String); data class Imported(val name: String); companion object { val DEFAULT = Bundled("InterTight"); fun parse(s: String?): FontSpec; } }` and `fun FontSpec.encode(): String`
  - `data class ClockStyle(val scale: Float, val dx: Float, val dy: Float, val font: FontSpec, val weight: Int, val warp: Boolean, val gapDp: Int, val anim: String, val hideWidgets: String) { companion object { fun read(all: Map<String, *>, face: String?): ClockStyle } }` — `read` takes `prefs.all`; `face` picks the scale default (Depth 2.2, else 1.0).
  - `fun hidesWidgets(hideWidgets: String, face: String?, clockBottom: Int, widgetsTop: Int): Boolean` — `on` → true, `off` → false, `auto` → `face == "NTWEAKS_DEPTH" || clockBottom > widgetsTop`.

- [ ] **Step 1: Write the failing tests** in `ClockStyleTest`:
  - `emptyPrefsGiveDefaults`: `read(emptyMap(), "NSEGMENTS")` == `ClockStyle(1.0f, 0f, 0f, FontSpec.DEFAULT, 600, true, 0, "slide", "auto")`; `read(emptyMap(), "NTWEAKS_DEPTH").scale == 2.2f`.
  - `eachKeyRead`: a map with every key set to a valid non-default value yields exactly those values.
  - `garbageFallsBack`: `clock_scale = 9f`, `clock_dx = "x"`, `clock_weight = 50`, `clock_anim = "spin"`, `hide_widgets = 3` → all defaults; `clock_gap = 60` → 0.
  - `oldDepthWeightIgnored`: map with only `depth_weight = 300` → weight 600.
  - `FontSpecTest`-style cases in the same file: `parse("bundled:Outfit") == Bundled("Outfit")`, `parse("system:RobotoFlex-Regular.ttf")`, `parse("file:font_my.ttf")`, `parse(null)` and `unknownPrefixIsDefault` (`parse("http:x")`) → `DEFAULT`; `encode` round-trips all three.
  - `widgetsRule`: `on`/`off` ignore geometry; `auto` hides for Depth regardless; `auto` hides when `clockBottom = 900, widgetsTop = 800`, not when `700, 800`.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "dev.ntweaks.clock.ClockStyleTest"` → FAIL (unresolved `ClockStyle`).
- [ ] **Step 3:** Implement `ClockStyle.kt` and the `Keys` changes. Read values with `as? Float`/`as? Int`/`as? String`/`as? Boolean`, then range-check.
- [ ] **Step 4:** Run the same command → PASS; full `./gradlew :app:testDebugUnitTest` → PASS (fix the `DEPTH_WEIGHT` reference in `FaceDrawHook` by reading `ClockStyle.read(prefs.all, face).weight`).
- [ ] **Step 5:** Commit: `feat: ClockStyle and FontSpec for lock screen clock settings`.

---

### Task 3: Warp morph, digit animation, warp cache key

**Files:**
- Modify: `clock/DepthWarp.kt`, `test/.../DepthWarpTest.kt`
- Create: `clock/DigitAnim.kt`, `clock/WarpKey.kt`, `test/.../DigitAnimTest.kt`, `test/.../WarpKeyTest.kt`

**Interfaces:**
- Produces:
  - `DepthWarp.MIN_FRACTION = 0.15f`; `fun DepthWarp.morphHeight(warp: Float, full: Float, eased: Float): Float` (linear lerp, `eased` clamped 0..1).
  - `object DigitAnim { const val DURATION_MS = 450L; fun changed(old: String?, new: String): Set<Int>; fun progress(elapsedMs: Long, dozing: Boolean, anim: String): Float }` — `changed` returns indices of differing chars (all indices when `old` is null or a different length; never the `:`); `progress` returns 1f when dozing or `anim == "none"`, else `DecelerateInterpolator`-equivalent `1 - (1 - t)^2` with `t = elapsed / DURATION_MS` clamped.
  - `data class WarpKey(val minute: Int, val clockX: Int, val clockY: Int, val clockW: Int, val clockH: Int, val maskId: Int, val maskX: Int, val maskY: Int, val style: Int)` and `fun WarpKey.needsRecompute(old: WarpKey?, dozing: Boolean): Boolean` — false while dozing; true when `old` is null or any field differs.

- [ ] **Step 1: Write the failing tests:**
  - `DepthWarpTest`: `gapZeroReachesSubject` (`digitHeight(800, 300, 100, 800, 0) == 500`); `morphEnds` (`morphHeight(300f, 800f, 0f) == 300f`, `1f → 800f`, `0.5f → 550f`, `2f → 800f`).
  - `DigitAnimTest`: `changedDigits` (`changed("12:09","12:10") == setOf(3, 4)`, `changed("12:59","13:00") == setOf(1, 3, 4)`, `changed(null,"07:00") == setOf(0,1,3,4)`); `noAnimationWhileDozing` (`progress(10, true, "slide") == 1f`); `noneIsInstant`; `finishedAtOne` (`progress(450, false, "slide") == 1f`, `progress(10_000, …) == 1f`); `midwayIsDecelerated` (`progress(225, false, "fade") == 0.75f`).
  - `WarpKeyTest`: `firstAlwaysComputes`; `sameKeyDoesNot`; `maskMoveRecomputes` (only `maskY` differs → true); `dozingNever` (different key, `dozing = true` → false).
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "dev.ntweaks.clock.*"` → FAIL on the new names.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run → PASS; full suite PASS.
- [ ] **Step 5:** Commit: `feat: warp morph, digit animation timing, warp cache key`.

---

### Task 4: Fonts — bundled assets and FontLoader

**Files:**
- Create: `app/src/main/assets/fonts/{InterTight,Outfit,Manrope}.ttf`, `assets/fonts/OFL.txt`, `hook/clock/FontLoader.kt`

**Interfaces:**
- Consumes: `FontSpec` (Task 2).
- Produces: `class FontLoader(private val m: XposedInterface?, private val context: Context) { fun typeface(spec: FontSpec, weight: Int): Typeface }` — `m` null in contexts without remote files. Bundled: `context.createPackageContext(Keys.APP_PKG, 0).assets`, path `fonts/<name>.ttf`. System: `/system/fonts/<file>`. Imported: `m.openRemoteFile(name)` → `Typeface.Builder(pfd.fileDescriptor)`. Variable axes `'wght' $weight`. Cache by `(spec, weight)`. Any failure (exception or `Typeface.DEFAULT` result from a builder) → `typeface(FontSpec.DEFAULT, weight)`, one log line per spec.

- [ ] **Step 1:** Download the three variable fonts and the licence:
  ```
  https://raw.githubusercontent.com/google/fonts/main/ofl/intertight/InterTight%5Bwght%5D.ttf
  https://raw.githubusercontent.com/google/fonts/main/ofl/outfit/Outfit%5Bwght%5D.ttf
  https://raw.githubusercontent.com/google/fonts/main/ofl/manrope/Manrope%5Bwght%5D.ttf
  https://raw.githubusercontent.com/google/fonts/main/ofl/intertight/OFL.txt
  ```
  Save as `InterTight.ttf`, `Outfit.ttf`, `Manrope.ttf`, `OFL.txt` (each font folder has its own OFL; keep all three, concatenated, in `OFL.txt`). If GitHub raw is blocked on the PC network, download on the phone with busybox `wget` and `adb pull`.
  Expected: each `.ttf` starts with bytes `00 01 00 00` and is > 50 KB.
- [ ] **Step 2:** Implement `FontLoader`.
- [ ] **Step 3:** `./gradlew :app:assembleDebug` → success; the APK contains `assets/fonts/InterTight.ttf` (`unzip -l`).
- [ ] **Step 4:** Commit: `feat: bundled OFL clock fonts and FontLoader`.

(FontLoader is exercised on device in Task 5.)

---

### Task 5: Depth/Dot rendering — style, AOD morph, warp cache, animations, glitch fix

**Files:**
- Modify: `render/FaceRenderer.kt`, `render/DepthRenderer.kt`, `render/DotSecondsRenderer.kt`, `hook/clock/FaceDrawHook.kt`, `hook/clock/DepthMask.kt`

**Interfaces:**
- Consumes: `ClockStyle.read`, `DepthWarp.morphHeight/MIN_FRACTION`, `DigitAnim`, `WarpKey`, `FontLoader`.
- Produces:
  - `class FaceState(val now: Calendar, val is24: Boolean, val dozing: Boolean, val regionDark: Boolean, val doze: Float = 0f, val prev: String? = null, val progress: Float = 1f, val anim: String = "none")`.
  - `DepthRenderer(typeface: Typeface, style: ClockStyle)` with `fun warp(w: Int, h: Int, subjectTop: (Int, Int) -> Int?): IntArray` (heights for the 4 digit slots, computed once per `WarpKey`) and `draw(...)` that uses the last `warp` result, `morphHeight(warp[i], h, s.doze)`, and animates `DigitAnim.changed(s.prev, now)` slots by `s.progress` (`slide`: old digit translates up by `progress × slotH` and new one in from below, both clipped to the slot; `fade`: alpha crossfade; `roll`: like slide with the intermediate value drawn between). Changed digits also lerp height from their old warp height.
  - `DotSecondsRenderer(typeface: Typeface)` applies the same `slide/fade/roll` to its HH:mm text, per digit.
  - In `FaceDrawHook`:
    - hook `baseView.onDozeAmountChanged(float, float)`: store `eased` in a `WeakHashMap<View, Float>`, `invalidate()`;
    - per view keep `prevText`, `animStart` (uptime ms); on a new minute set them and drive frames with `v.postInvalidateOnAnimation()` until `progress == 1f`;
    - Depth: build `WarpKey` from `getLocationOnScreen`, size, `DepthMask.maskKey()` (identity hash of the bitmap + mask view screen position), `style.hashCode()`; if `needsRecompute(last, dozing)` → `renderer.warp(...)`. While the key keeps changing (wake/unlock animation) re-check on the next animation frame, not a 150 ms timer. Remove `lastDepthLoc` and the 150 ms loop.
    - renderer cache keyed by `(face, ClockStyle)`; typefaces from one `FontLoader` per process.
  - `DepthMask`: sampling grid 2 px, alpha threshold 64; `fun maskKey(): Triple<Int, Int, Int>?`; once per new bitmap logs `depth view rect=<l,t,r,b> scaleType=<name> matrix=<9 floats> bitmap=<w>x<h>` (read by Task 8).

- [ ] **Step 1:** Update the existing renderers/hook as above. Keep `DepthWarpTest` and all suite tests green: `./gradlew :app:testDebugUnitTest` → PASS.
- [ ] **Step 2:** `./gradlew :app:assembleDebug`, install, `killall com.android.systemui`. Face is `NTWEAKS_DEPTH` (already applied). Ask the user to wake the phone.
- [ ] **Step 3: Device checks** (screenshots cropped to the clock area):
  - Digits touch the hat with default gap 0, drawn in Inter Tight (compare with the earlier Roboto Flex screenshot).
  - `DebugClockActivity --es key clock_font --es svalue bundled:Outfit` → the lock screen switches to Outfit live.
  - Screen off (`input keyevent KEYCODE_POWER`): AOD shows four equal-height digits. Wake (`KEYCODE_WAKEUP`): digits morph to the warp. Repeat 5×; no short-digit frame afterwards (screenshot 1 s after each wake).
  - `adb shell dumpsys gfxinfo com.android.systemui reset`, do 3 wake/sleep cycles, `dumpsys gfxinfo com.android.systemui` → janky frames % no higher than the same test with face NSEGMENTS.
  - Wait for a minute change with the screen on: changed digits slide.
  - Corrupt font check: point `clock_font` at `file:missing.ttf` (via the debug activity from Task 1 writing remote prefs) → clock still renders in Inter Tight, one log line `font file:missing.ttf failed`.
- [ ] **Step 4:** Commit: `feat: Depth AOD morph, cached warp, digit animations; fixes short digits on AOD`.

---

### Task 6: Size/position for all faces and the widgets area

**Files:**
- Create: `hook/clock/ClockLayoutHook.kt`, `hook/clock/WidgetAreaHook.kt`
- Modify: `hook/ModuleMain.kt` (SystemUI list: `Feature(Keys.F_CLOCK_LAYOUT) { ClockLayoutHook.install(this, env, prefs) }` inside `clockFeatures`, `Feature(Keys.F_WIDGET_AREA) { WidgetAreaHook.install(this, cl, prefs) }` in the SystemUI list only), `FaceDrawHook.kt` (NTweaks faces: `onMeasure` height = `style.scale ×` Nothing's measured height; remove the ×1.8)

**Interfaces:**
- Consumes: `ClockStyle.read`, `hidesWidgets`, `FaceCreateHook.liveViews`, `FaceCreateHook.faceOf`.
- Produces:
  - `ClockLayoutHook.install(m, env, prefs)`: after `baseView.onLayout`, for each face view: `pivotX = width / 2f`, `pivotY = 0f`; Nothing faces `scaleX = scaleY = style.scale`; NTweaks faces scale 1 (they measure bigger); `translationX = style.dx × display width`, `translationY = style.dy × display height`; set `clipChildren = false` on the parent and grandparent. Re-applied for all `liveViews` when any `CLOCK_KEYS` pref changes.
  - `ClockLayoutHook.clockBottom(): Int?` — the applied clock's bottom on screen after transforms (for the widgets rule).
  - `WidgetAreaHook.install(m, cl, prefs)`: hook `com.nothing.systemui.keyguard.ui.view.layout.sections.NTWidgetContainerSection.bindData(ConstraintLayout)`; after it, find `nt_widget_host_view_container` (by `getIdentifier` in SystemUI's package), keep a weak ref, set `GONE`/`VISIBLE` by `hidesWidgets(style.hideWidgets, currentFace, clockBottom, container.top on screen)`; re-evaluate on pref changes and after each clock layout. `currentFace` from `Settings.Secure lock_screen_custom_clock_face` (`clockId` regex, as `FaceListFragment` does today).

- [ ] **Step 1:** Implement; `./gradlew :app:testDebugUnitTest` → PASS; `./gradlew :app:assembleDebug` → success.
- [ ] **Step 2: Device checks:** apply NSEGMENTS via root (`settings put secure lock_screen_custom_clock_face '{"clockId":"NSEGMENTS",…}'`), write `clock_scale = 1.5`, `clock_dy = 0.05` from the Task 1 debug activity; ask the user to wake the phone. Expected: NSEGMENTS 1.5× larger, lower, not clipped; widgets area hidden when the clock reaches it; Feature status lists no failure for `widget_area`/`clock_layout`. Reset scale 1.0 → widgets visible again. Switch back to `NTWEAKS_DEPTH` → widgets hidden.
- [ ] **Step 3:** Commit: `feat: clock size and position for every face; hide widgets area for big clocks`.

---

### Task 7: Editor geometry

**Files:**
- Create: `clock/EditorGeometry.kt`, `test/.../EditorGeometryTest.kt`

**Interfaces:**
- Produces `object EditorGeometry`:
  - `data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int)` (allowed area, display px).
  - `fun drag(dx: Float, dy: Float, clock: Area, allowed: Area, screenW: Int, screenH: Int, curDx: Float, curDy: Float): Pair<Float, Float>` — new `clock_dx/dy` fractions; keeps `clock` inside `allowed`; result clamped to −0.5..0.5.
  - `fun scale(cur: Float, factor: Float, min: Float = 0.5f, max: Float = 3f): Float`.
  - `fun snap(value: Float, target: Float, thresholdPx: Float, pxPerUnit: Float): Pair<Float, Boolean>` — snapped value and whether it snapped (drives the haptic tick and the guide).
  - `fun toPreview(x: Float, scale: Float): Float` / `fun toScreen(x: Float, scale: Float): Float`.

- [ ] **Step 1: Write the failing tests:** `dragMoves` (move 108 px right on a 1080 screen → dx 0.1); `dragClampsToArea` (drag far up → clock top stops at `allowed.top`); `scaleClamps` (`scale(2.5f, 2f) == 3f`, `scale(0.6f, 0.5f) == 0.5f`); `snapWithinThreshold` (8 dp threshold: 5 px away snaps, 20 px doesn't); `mappingRoundTrips` (`toScreen(toPreview(540f, 0.4f), 0.4f) == 540f`).
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "dev.ntweaks.clock.EditorGeometryTest"` → FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run → PASS; full suite PASS.
- [ ] **Step 5:** Commit: `feat: editor drag, resize and snap geometry`.

---

### Task 8: Editor screen — preview, gestures, Cancel/Done

**Files:**
- Create: `editor/DraftPrefs.kt`, `editor/WallpaperSource.kt`, `editor/PreviewView.kt`, `editor/LockEditorActivity.kt`, `res/layout/activity_lock_editor.xml`, `test/.../editor/DraftPrefsTest.kt`
- Modify: `AndroidManifest.xml` (register `LockEditorActivity`, theme `Theme.AppCompat.DayNight.NoActionBar`; remove the Task 1 debug activity), `res/xml/prefs_root.xml` (row "Lock screen" → launches the activity), `strings.xml`

**Interfaces:**
- Consumes: `ClockHost` (Task 1), `ClockStyle`, `EditorGeometry`, `Root`.
- Produces:
  - `class DraftPrefs(source: Map<String, *>) : SharedPreferences` — in-memory copy; editor writes notify registered listeners synchronously; `fun changes(): Map<String, Any?>`; `fun commitTo(target: SharedPreferences)` writes only changed keys.
  - `object WallpaperSource { fun copy(context: Context): Result }` where `Result(wallpaper: File?, cutout: File?, error: String?)` — root `cp` of the first existing of `wallpaper_lock_orig`, `wallpaper_lock`, `wallpaper_orig`, `wallpaper`, and `depth_effect_wallpaper`, into `cacheDir`, `chmod 644`.
  - `class PreviewView(context) : FrameLayout` — child is a display-sized (`WindowManager.currentWindowMetrics.bounds`) `FrameLayout` scaled by `min(w / displayW, h / displayH)` with pivot 0,0 and centred. Layers: wallpaper `ImageView` (`CENTER_CROP`), clock container, cut-out `ImageView`, selection overlay (dashed rect + 4 corner handles, guides).
  - Cut-out placement copies SystemUI exactly: `DepthMask` (SystemUI) writes the depth `ImageView`'s screen rect, `scaleType` and `imageMatrix` values into remote-readable form once per new bitmap — as a log line `depth view rect=… scaleType=… matrix=[9 floats]` — and this step reads it once with `adb logcat -d -s NTweaks` to pick the editor's rule: if `scaleType` is a standard type, the editor uses the same type on a view with the same rect; if it is `MATRIX`, the editor applies the same 9 values. Ledger the rule found as a Ruling. Expected on this device: rect origin near (54,121) for a 1188×2654 bitmap.
  - Gestures in `PreviewView`: tap selects; drag moves via `EditorGeometry.drag`; corner-handle drag and `ScaleGestureDetector` resize via `EditorGeometry.scale`; `snap` on centre-x and default position with `performHapticFeedback(CLOCK_TICK)`; double-tap resets `clock_scale/dx/dy` to defaults. Writes go to `DraftPrefs`.
  - `LockEditorActivity`: Nothing-style toolbar (Cancel · "LOCK SCREEN" in Ndot-57 from `/system/fonts/Ndot-57.otf` · Done); on create: `WallpaperSource.copy` off the main thread, `ClockHost.load(this, draft, previewRoot)`, `ClockHost.setSubject(cutoutBitmap, rect)`, `ClockHost.create(currentFace)`; ticks the clock each minute (`ACTION_TIME_TICK` receiver). Done: `draft.commitTo(remotePrefs)`, apply face via `Root` if changed, `finish()`. Cancel/back: `finish()` without writing.

- [ ] **Step 1: Write the failing test** `DraftPrefsTest`: `readsSource`; `writeNotifiesListener`; `changesOnlyEdited`; `cancelLeavesSourceUntouched` (edit draft, never commit → a `HashMap`-backed fake target is unchanged); `commitWritesOnlyChanges` (fake `SharedPreferences` over a `HashMap` in test utils).
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest --tests "dev.ntweaks.editor.DraftPrefsTest"` → FAIL.
- [ ] **Step 3:** Implement `DraftPrefs` → test PASS. Then implement the rest of the task.
- [ ] **Step 4:** `./gradlew :app:assembleDebug`, install, open NTweaks → Lock screen. Device checks (screenshots of the app only): hat wallpaper, current Depth clock, hat over the digits; tap → selection box; drag/pinch move and resize smoothly; snap tick on centre; double-tap resets; Cancel → `settings get`/remote prefs unchanged and lock screen unchanged; Done → lock screen matches the editor (ask the user to wake the phone).
- [ ] **Step 5:** Commit: `feat: Samsung-style lock screen editor with live wallpaper preview`.

---

### Task 9: Editor tabs — faces, fonts and import, colour, style

**Files:**
- Create: `editor/FontImport.kt`, `res/layout/item_face.xml`, `res/layout/item_font.xml`
- Modify: `editor/LockEditorActivity.kt`, `res/layout/activity_lock_editor.xml`, `strings.xml`, `res/xml/prefs_root.xml`
- Delete: `ui/FaceListFragment.kt` and the `choose_face` row in `prefs_clock.xml`; the colour rows move into the editor's COLOUR tab (reuse `ColorDialog`), so `ClockFragment`/`prefs_clock.xml` are removed too if empty.

**Interfaces:**
- Consumes: `ClockHost.create`, `FontSpec`, `FontLoader` (app side: construct with `m = null`; imported fonts read from the app's own copy), `ColorDialog`, `DraftPrefs`.
- Produces:
  - Tabs row `FACE · FONT · COLOUR · STYLE`, Ndot labels, selected tab underlined red `#D71921`; FONT and STYLE hidden for Nothing faces.
  - FACE: horizontal `RecyclerView` of mini clocks (`ClockHost.create(id)` scaled into 96 dp cards; on failure the face name in Ndot); selected card outlined red; applied face marked with a dot. Selecting swaps the preview's clock and sets the draft's pending face.
  - FONT: rows for `Bundled(InterTight|Outfit|Manrope)`, every `/system/fonts/*.ttf|*.otf` except Noto/emoji, each imported font (`App.service.listRemoteFiles()` filtered by `font_`), then "Import font…". Each row's sample "12:45" in that font. Weight slider 100–900 step 50.
  - `FontImport.import(context, uri): FontSpec.Imported?` — validate with `Typeface.Builder(fd).build() != Typeface.DEFAULT`; copy bytes to `App.service.openRemoteFile("font_<sanitised display name>")` and to `filesDir/fonts/` for the app's own preview; returns null with a toast on invalid fonts.
  - COLOUR: today's colour mode, colour dialog, transparency, AOD colour, bound to `DraftPrefs`.
  - STYLE: Warp switch, Gap slider 0–48 dp, Digit animation (None/Slide/Fade/Roll), Hide widgets (Auto/On/Off).
  - Visual: black/white surface by system theme, monochrome controls, rounded 20 dp cards, dotted dividers (dashed `ShapeDrawable` 2 dp dots).

- [ ] **Step 1:** Implement; `./gradlew :app:testDebugUnitTest` → PASS; `./gradlew :app:assembleDebug` → success.
- [ ] **Step 2: Device checks:** every face shows a mini clock (or a name card); pick NSEGMENTS → preview swaps; Done → lock screen NSEGMENTS; back to Depth. Pick Outfit → preview changes; Done → lock screen Outfit. Import a TTF from Downloads (push one with `adb push` first, e.g. Manrope copied as `test.ttf`) → appears in the list, works on the lock screen. Colour custom red → preview and lock screen red. Animation Roll → next minute rolls. Restart SystemUI → settings persist.
- [ ] **Step 3:** Commit: `feat: editor face, font, colour and style tabs; font import`.

---

### Task 10: Acceptance and cleanup

**Files:** `docs/research/2026-10-27-nos-clock-faces.md` (append findings: `onDozeAmountChanged`, widget container, CustomizationProvider/BIND_WALLPAPER, in-app SystemUI clocks).

- [ ] **Step 1:** Run the spec's on-device checks 1–9 in order; record each result in the ledger.
- [ ] **Step 2:** `./gradlew :app:testDebugUnitTest` → all PASS; `./gradlew :app:assembleDebug` → success.
- [ ] **Step 3:** Commit: `docs: lock screen editor findings`.
- [ ] **Step 4:** Tell the user: the temporary `ntweaks_adb_keeper` KSU module is still installed (remove with `/data/adb/ksud module uninstall ntweaks_adb_keeper` when done); their original face was NSEGMENTS; the status bar pattern is `EEE h:mm`.
