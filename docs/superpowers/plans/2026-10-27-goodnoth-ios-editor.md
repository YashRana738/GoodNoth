# GoodNoth iOS-style Editor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace GoodNoth's Material lock screen editor with an iOS-style one and add colour presets/gradient/glass/Monet-seed, the blur digit animation, date-line styling, shortcuts, Depth/wallpaper buttons and stock widget tiles.

**Architecture:** Pure Kotlin models in `clock/` (prefs parsing, ink, presets, animation maths) are unit-tested on the JVM. SystemUI hooks in `hook/` read them from remote prefs (date, shortcuts, ink drawing). The editor in `editor/` keeps the existing preview pipeline (`PreviewView` + `ClockHost` + `DraftPrefs`) and swaps the Material chrome for an iOS kit in `ui/Ios.kt`.

**Tech Stack:** Kotlin, Android SDK 36, libxposed API 102, Material Components 1.14 (only `Hct` and `BottomSheetDialog`), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-10-27-goodnoth-ios-editor-design.md`

## Global Constraints

- minSdk 36; no new dependencies.
- Package `dev.ntweaks` and Kotlin packages unchanged; user-facing name is GoodNoth.
- Settings live in remote prefs group `settings` (`Keys.PREFS_GROUP`); new keys exactly as the spec's "Prefs added" table.
- Root commands go through `Root.run` (`su -M`).
- Every new hook is its own `Feature` with an id in `Keys` (`F_SHORTCUTS = "shortcuts"`, `F_DATE = "date"`); a failing install disables only that feature.
- Unknown/out-of-range pref values fall back to defaults.
- Preset colours, gradient stops, tones (80 dark / 40 light), glass numbers (1/8 frame, 22 % tint, 1 dp 45 % outline, 35 % white fallback), blur radius 0.35 × digit height, date size 80–160 % are fixed by the spec.
- Run tests with `./gradlew -q :app:testDebugUnitTest` from the repo root; build with `./gradlew -q :app:assembleDebug`.

## Review Focus

1. `systemui_widget_infos` is `null`, `[]`, or malformed → no tiles, no crash (Task 12 test `malformedInfosGiveNoTiles`).
2. A shortcut row whose `enablement_explanation` contains commas (the real "Device controls" row) parses intact and comes out disabled (Task 7 test `parsesRowWithCommasInValue`).
3. A saved custom date pattern that is invalid → stock date, never a crash in SystemUI (Task 1 test `invalidDatePatternFallsBackToStock`).
4. `preview_shift_min` left at 1 by a killed editor must never reach the real lock screen (Task 6 test `previewKeysNeverCommitted`).
5. Swiping past the last/first face wraps instead of stopping or crashing (Task 10 test `nextWraps`).

---

### Task 1: Prefs model

**Files:**
- Modify: `app/src/main/java/dev/ntweaks/Keys.kt`, `app/src/main/java/dev/ntweaks/clock/ClockStyle.kt`, `app/src/main/java/dev/ntweaks/clock/ColorResolver.kt`
- Create: `app/src/main/java/dev/ntweaks/clock/DateStyle.kt`
- Test: `app/src/test/java/dev/ntweaks/clock/ColorPrefsTest.kt`, `app/src/test/java/dev/ntweaks/clock/DateStyleTest.kt`, `app/src/test/java/dev/ntweaks/clock/ClockStyleTest.kt`

**Interfaces:**
- Produces: `Keys.CLOCK_MONET_SOURCE, CLOCK_MONET_SEED, CLOCK_COLOR2, CLOCK_GRADIENT_DIR, SHORTCUT_START, SHORTCUT_END, PREVIEW_SHIFT ("preview_shift_min"), GLASS_VERSION ("glass_version", Long), DATE_SHOW, DATE_PATTERN, DATE_CAPS, DATE_FONT, DATE_SIZE, DATE_COLOR_MODE, DATE_COLOR, F_SHORTCUTS, F_DATE`; `Keys.DATE_KEYS: Set<String>`; `CLOCK_KEYS` gains the new clock keys, `PREVIEW_SHIFT` and `GLASS_VERSION`.
- Produces: `data class ColorPrefs(mode, color, alpha, aod, color2: Int = 0xFF7C4DFF, vertical: Boolean = true, monetSource: String = "wallpaper", seed: Int = 0xFF4285F4)` and `ColorPrefs.read(all: Map<String, *>): ColorPrefs` (modes `default|custom|monet|gradient|glass`, unknown → `default`).
- Produces: `data class DateStyle(show: Boolean, pattern: String, caps: Boolean, font: String, sizePct: Int, colorMode: String, color: Int)` with `DateStyle.read(all: Map<String, *>)`; `pattern == ""` means stock.
- Produces: `ClockStyle` animations include `"blur"`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ColorPrefsTest
@Test fun readsGradient() {
    val p = ColorPrefs.read(mapOf("clock_color_mode" to "gradient", "clock_color" to 0xFFFF5F6D.toInt(), "clock_color2" to 0xFFFFC371.toInt(), "clock_gradient_dir" to "horizontal"))
    assertEquals("gradient", p.mode); assertEquals(0xFFFFC371.toInt(), p.color2); assertFalse(p.vertical)
}
@Test fun unknownModeIsDefault() = assertEquals("default", ColorPrefs.read(mapOf("clock_color_mode" to "neon")).mode)
@Test fun monetSeedDefaults() { val p = ColorPrefs.read(emptyMap<String, Any>()); assertEquals("wallpaper", p.monetSource); assertEquals(0xFF4285F4.toInt(), p.seed) }
// DateStyleTest
@Test fun defaults() = assertEquals(DateStyle(true, "", false, "stock", 100, "stock", -1), DateStyle.read(emptyMap<String, Any>()))
@Test fun invalidDatePatternFallsBackToStock() = assertEquals("", DateStyle.read(mapOf("date_pattern" to "EEE '")).pattern)
@Test fun sizeOutOfRangeIsDefault() = assertEquals(100, DateStyle.read(mapOf("date_size" to 300)).sizePct)
// ClockStyleTest
@Test fun blurAnimationAccepted() = assertEquals("blur", ClockStyle.read(mapOf("clock_anim" to "blur"), null).anim)
```

- [ ] **Step 2: Run, expect FAIL** — `./gradlew -q :app:testDebugUnitTest` → unresolved `ColorPrefs.read`, `DateStyle`; blur test fails with `slide`.
- [ ] **Step 3: Implement.** Date pattern validity uses `ClockPattern.isValid`. `FaceDrawHook.colors()` switches to `ColorPrefs.read(prefs.all)`.
- [ ] **Step 4: Run, expect PASS** (whole suite).
- [ ] **Step 5: Commit** `feat: prefs for colour modes, Monet seed, date line, shortcuts`

### Task 2: Ink and Monet seed tones

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/Ink.kt`
- Modify: `app/src/main/java/dev/ntweaks/clock/ColorResolver.kt`
- Test: `app/src/test/java/dev/ntweaks/clock/InkTest.kt`

**Interfaces:**
- Produces: `sealed interface Ink { val color: Int }` with `data class Solid(color)`, `data class Gradient(color: Int, to: Int, vertical: Boolean)`, `data class Glass(color: Int)` (color = the 35 %-white fallback × alpha). Alpha is already applied to every colour.
- Produces: `ColorResolver.ink(p: ColorPrefs, nothingColor: Int, regionDark: Boolean, dozing: Boolean, wallpaperMonet: (dark: Boolean) -> Int): Ink`. Monet `accent` → `MonetTones.tone(p.seed, if (regionDark) 80 else 40)`. Dozing: `aod == "white"` → `Solid(white)`; `follow` → gradient/glass collapse to `Solid(first colour)` / `Solid(white)`.
- Produces: `object MonetTones { fun tone(seed: Int, tone: Int): Int }` (Material `Hct`, `@SuppressLint("RestrictedApi")`).
- Keeps: `ColorResolver.resolve` / `recolor` (Nothing faces, date) now implemented as `ink(...).color`.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun gradientInkCarriesBothStopsWithAlpha() {
    val p = ColorPrefs("gradient", 0xFFFF5F6D.toInt(), 50, "white", 0xFFFFC371.toInt(), false)
    assertEquals(Ink.Gradient(0x80FF5F6D.toInt(), 0x80FFC371.toInt(), false), ColorResolver.ink(p, WHITE, true, false) { 0 })
}
@Test fun glassFallsBackTo35PercentWhite() = assertEquals(Ink.Glass(0x59FFFFFF), ColorResolver.ink(ColorPrefs("glass", 0, 100, "white"), WHITE, true, false) { 0 })
@Test fun gradientOnAodFollowUsesFirstColour() =
    assertEquals(Ink.Solid(0xFFFF5F6D.toInt()), ColorResolver.ink(ColorPrefs("gradient", 0xFFFF5F6D.toInt(), 100, "follow", 0xFF000000.toInt()), WHITE, true, true) { 0 })
@Test fun accentMonetUsesSeedTone() {
    val c = ColorResolver.ink(ColorPrefs("monet", 0, 100, "white", monetSource = "accent", seed = 0xFF4285F4.toInt()), WHITE, true, false) { 0 }.color
    assertEquals(80.0, Hct.fromInt(c).tone, 1.0)
}
@Test fun wallpaperMonetUsesSystemAccent() =
    assertEquals(0xFFAABBCC.toInt(), ColorResolver.ink(ColorPrefs("monet", 0, 100, "white"), WHITE, true, false) { if (it) 0xFFAABBCC.toInt() else 0 }.color)
```

- [ ] **Step 2: FAIL** (unresolved `Ink`, `ink`). **Step 3: Implement.** **Step 4: PASS** (suite, existing `ColorResolverTest` still green).
- [ ] **Step 5: Commit** `feat: clock ink with gradient, glass and Monet seed tones`

### Task 3: Renderers draw with Ink (gradient + glass)

**Files:**
- Create: `app/src/main/java/dev/ntweaks/render/InkPaint.kt`, `app/src/main/java/dev/ntweaks/hook/clock/GlassSource.kt`
- Modify: `render/FaceRenderer.kt`, `render/DepthRenderer.kt`, `render/DotSecondsRenderer.kt`, `hook/clock/FaceDrawHook.kt`
- Test: `app/src/test/java/dev/ntweaks/render/GlassMathTest.kt`

**Interfaces:**
- Changes: `FaceRenderer.draw(canvas: Canvas, w: Int, h: Int, s: FaceState, ink: Ink, glass: GlassFill?)`.
- Produces: `class GlassFill(val small: Bitmap, val scale: Float, val originX: Int, val originY: Int)` — `small` is the 1/8 frame further reduced to 1/24 of the screen; `scale` maps it back; origin = clock view's screen position (`DepthMask.locate`).
- Produces: `object InkPaint { fun fill(paint: Paint, ink: Ink, w: Int, h: Int, glass: GlassFill?); fun outline(ink: Ink, density: Float): Paint? }` — Gradient → `LinearGradient` over 0..h (vertical) or 0..w; Glass with fill → `ComposeShader(BitmapShader(small, CLAMP, CLAMP) with local matrix scale(scale) then translate(-originX, -originY), solid 22 % white, SRC_OVER)`, `FILTER_BITMAP_FLAG`; outline → stroke 1 dp, `0x73FFFFFF`; Solid/no glass → `paint.shader = null; paint.color = ink.color`.
- Produces: `object GlassSource { var override: Bitmap?; fun frame(m: XposedInterface?, version: Long): Bitmap? }` — reads remote file `glass_frame.png`, caches by `version`, returns it downscaled by 3 (1/8 → 1/24); `override` is set by the editor (in-app preview).
- Produces: `object GlassMath { fun reduce(w: Int, h: Int, factor: Int): Pair<Int, Int> }` (each side `max(1, side / factor)`).
- Nothing faces: `recolor` uses `ink.color` (gradient → first colour, glass → 35 % white), as the spec says.

- [ ] **Step 1: Failing test** `reduceNeverZero`: `assertEquals(1 to 1, GlassMath.reduce(5, 7, 24))`; `assertEquals(45 to 100, GlassMath.reduce(1080, 2400, 24))`.
- [ ] **Step 2: FAIL. Step 3: Implement** (renderers call `InkPaint.fill` before drawing digits/colon and draw `outline` as a second pass of the same text when non-null; `FaceDrawHook` passes `GlassFill` only when ink is `Glass` and a frame exists). **Step 4: PASS + `assembleDebug`.**
- [ ] **Step 5: Commit** `feat: gradient and glass clock fills`

### Task 4: Blur digit animation

**Files:** Modify `clock/DigitAnim.kt`, `render/DigitPainter.kt`; Test `app/src/test/java/dev/ntweaks/clock/DigitAnimTest.kt`

**Interfaces:**
- Produces: `data class BlurStep(val showNew: Boolean, val radius: Float, val alpha: Float)` (radius as a fraction of digit height) and `DigitAnim.blur(progress: Float): BlurStep`.
- `DigitPainter.animate` gains `"blur"`: `paint.maskFilter = BlurMaskFilter(step.radius * height, NORMAL)` when the radius ≥ 0.5 px, draws `from` or `to` at `dy = 0` with `step.alpha`, then clears the mask filter.

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun blurStartsSharpOld() = assertEquals(BlurStep(false, 0f, 1f), DigitAnim.blur(0f))
@Test fun blurMidpointFullyBlurredAndGone() { val s = DigitAnim.blur(0.5f); assertEquals(0.35f, s.radius, 1e-4f); assertEquals(0f, s.alpha, 1e-4f) }
@Test fun blurQuarterIsHalfway() = assertEquals(BlurStep(false, 0.175f, 0.5f), DigitAnim.blur(0.25f))
@Test fun blurThreeQuartersNewArriving() = assertEquals(BlurStep(true, 0.175f, 0.5f), DigitAnim.blur(0.75f))
@Test fun blurEndsSharpNew() = assertEquals(BlurStep(true, 0f, 1f), DigitAnim.blur(1f))
```

- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS. Step 5: Commit** `feat: iOS-style blur digit animation`

### Task 5: Date line hook

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/DateText.kt`, `app/src/main/java/dev/ntweaks/hook/DateHook.kt`
- Modify: `hook/ModuleMain.kt` (register `Feature(Keys.F_DATE)` for SystemUI)
- Test: `app/src/test/java/dev/ntweaks/clock/DateTextTest.kt`

**Interfaces:**
- Produces: `DateText.text(style: DateStyle, original: CharSequence, now: Date, locale: Locale): CharSequence` — stock pattern → original; else `SimpleDateFormat(pattern, locale)`; caps → `uppercase(locale)`.
- Produces: `DateHook.install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences)`.

- [ ] **Step 1: Find the date view on the device.** Temporarily log, from an after-hook on `com.android.systemui.statusbar.lockscreen.LockscreenSmartspaceController.buildAndConnectDateView(ViewGroup, boolean)`, the returned view's class and every descendant `TextView` (class, id name, text). Install, restart SystemUI, lock once (the user unlocks), read `logcat -s NTweaks`. Record the result in the ledger as a ruling (which views receive the date). Remove the logging.
- [ ] **Step 2: Failing tests**

```kotlin
private val tue = GregorianCalendar(2026, Calendar.OCTOBER, 27).time
@Test fun stockKeepsNothingsText() = assertEquals("Tue, 27 Oct", DateText.text(DateStyle.read(emptyMap<String, Any>()), "Tue, 27 Oct", tue, Locale.UK).toString())
@Test fun customPattern() = assertEquals("Tuesday 27 October", DateText.text(style("EEEE d MMMM"), "x", tue, Locale.UK).toString())
@Test fun capsUppercasesStockToo() = assertEquals("TUE, 27 OCT", DateText.text(DateStyle.read(mapOf("date_caps" to true)), "Tue, 27 Oct", tue, Locale.UK).toString())
```

- [ ] **Step 3: FAIL. Step 4: Implement** `DateText` and `DateHook`: remember the date `TextView`s found in Step 1 (WeakHashMap with Nothing's original text size); hook `TextView.setText(CharSequence, TextView.BufferType, Boolean, Int)` for remembered views to substitute `DateText.text`, then apply typeface (`FontLoader`, clock font/weight, when `font == "clock"`), size (original × `sizePct`/100), colour (`clock` → `ColorResolver.ink(...).color`; `custom` → `color`); `show == false` → date view `GONE`. Re-apply on `DATE_KEYS`/clock-key pref changes. **Step 5: PASS + build.**
- [ ] **Step 6: Commit** `feat: lock screen date styling`

### Task 6: Animation preview shift and transient draft keys

**Files:** Modify `editor/DraftPrefs.kt`, `hook/clock/FaceDrawHook.kt`; Test `app/src/test/java/dev/ntweaks/editor/DraftPrefsTest.kt`

**Interfaces:** `DraftPrefs.commitTo` skips keys starting with `"preview_"`. `FaceDrawHook` adds `prefs.getInt(PREVIEW_SHIFT, 0).coerceIn(-1, 1)` minutes to the drawn time.

- [ ] **Step 1: Failing test** `previewKeysNeverCommitted`: draft edits `preview_shift_min = 1` and `clock_anim = "blur"`; after `commitTo(target)` the target has `clock_anim` and not `preview_shift_min`.
- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS. Step 5: Commit** `feat: preview minute shift for animation previews`

### Task 7: Shortcuts

**Files:**
- Create: `app/src/main/java/dev/ntweaks/editor/Shortcuts.kt`, `app/src/main/java/dev/ntweaks/hook/ShortcutsHook.kt`, `app/src/main/java/dev/ntweaks/clock/ShortcutPlan.kt`
- Modify: `hook/ModuleMain.kt` (register `Feature(Keys.F_SHORTCUTS)` for SystemUI)
- Test: `app/src/test/java/dev/ntweaks/editor/ShortcutsTest.kt`, `app/src/test/java/dev/ntweaks/clock/ShortcutPlanTest.kt`

**Interfaces:**
- Produces: `data class Affordance(val id: String, val name: String, val icon: Int, val enabled: Boolean, val explanation: String?)`; `Shortcuts.parseRows(out: String): List<Map<String, String>>` (split each `Row: N` line on `, (?=[a-z_]+=)`); `Shortcuts.affordances(): List<Affordance>`, `Shortcuts.selections(): Map<String, String>` (blocking, root `content query` on `.../lockscreen_quickaffordance/affordances` and `/selections`); `Shortcuts.icon(sysui: Context, id: Int): Drawable?`.
- Produces: `sealed interface ShortcutOp { object Keep; data class Set(val id: String); object Clear }` and `ShortcutPlan.op(pref: String?, current: String?): ShortcutOp` (null pref → Keep; equal → Keep; `none` → Clear if current != null else Keep; else Set).
- `ShortcutsHook.install(m, cl, prefs)`: on install and on `SHORTCUT_START`/`SHORTCUT_END` changes, for slots `bottom_start`/`bottom_end`: query current selection through `context.contentResolver`, then `Set` → `insert(selections, ContentValues(slot_id, affordance_id))`, `Clear` → `delete(selections, null, arrayOf(slot))`. The editor removes both keys from the remote prefs the next time it opens if `selections()` already matches (Ruling to ledger: the hook can't write remote prefs).

- [ ] **Step 1: Failing tests**

```kotlin
@Test fun parsesRowWithCommasInValue() {
    val row = "Row: 4 id=home, name=Device controls, icon=2131232329, is_enabled=0, enablement_explanation=To add the Home app as a shortcut, make sure that the app is installed, enablement_action_text=NULL"
    val m = Shortcuts.parseRows(row).single()
    assertEquals("To add the Home app as a shortcut, make sure that the app is installed", m["enablement_explanation"]); assertEquals("0", m["is_enabled"])
}
@Test fun noneClearsOnlyWhenSet() { assertEquals(ShortcutOp.Clear, ShortcutPlan.op("none", "camera")); assertEquals(ShortcutOp.Keep, ShortcutPlan.op("none", null)) }
@Test fun sameIsKept() = assertEquals(ShortcutOp.Keep, ShortcutPlan.op("camera", "camera"))
@Test fun newIsSet() = assertEquals(ShortcutOp.Set("flashlight"), ShortcutPlan.op("flashlight", "camera"))
```

- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS + build.** Device: set `shortcut_end=flashlight` via the app later (Task 12); for now `content query .../selections` unchanged after install (no prefs set).
- [ ] **Step 5: Commit** `feat: lock screen shortcuts from GoodNoth prefs`

### Task 8: iOS kit

**Files:** Create `app/src/main/java/dev/ntweaks/ui/Ios.kt`; Create `app/src/main/res/drawable/ios_frost.xml` (rounded rect `#B31C1C1E`, 1 px `#1AFFFFFF` stroke) as needed.

**Interfaces (all built in code like `M3`):**
- `Ios.sheet(activity: Activity, title: String?, content: View, onBack: (() -> Unit)? = null): BottomSheetDialog` — window blur behind 40 dp (`window.attributes.blurBehindRadius`, `FLAG_BLUR_BEHIND`), 28 dp top corners, grabber, transparent dim.
- `Ios.group(c, rows: List<View>): View` (12 dp radius, 0.5 dp separators), `Ios.row(c, title, detail: CharSequence? = null, trailing: View? = null, onClick: (() -> Unit)? = null): View`
- `Ios.segmented(c, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View` (8 dp, sliding thumb)
- `Ios.toggle(c, checked: Boolean, onChange: (Boolean) -> Unit): View` (track `#34C759`)
- `Ios.slider(c, from: Int, to: Int, value: Int, onChange: (Int) -> Unit): View` (thin white track)
- `Ios.pill(c, text: String, primary: Boolean, onClick: () -> Unit): View` (frosted capsule; primary = white bg, black text)
- `Ios.swatch(c, colors: List<Int>, selected: Boolean, label: String?, onClick: () -> Unit): View` (circle; 2 colours → diagonal gradient; `null`-like special swatches drawn by caller via `colors`)
- Colours: text white, secondary `#99EBEBF5`, separator `#38545458`.

- [ ] **Step 1: Implement.** **Step 2: `assembleDebug` succeeds.** (UI only; verified on device in Tasks 10–12.)
- [ ] **Step 3: Commit** `feat: iOS-style UI kit`

### Task 9: Colour presets model

**Files:** Create `app/src/main/java/dev/ntweaks/clock/ColorPresets.kt`; Test `app/src/test/java/dev/ntweaks/clock/ColorPresetsTest.kt`

**Interfaces:**
- `data class Preset(val id: String, val label: String, val swatch: List<Int>, val values: Map<String, Any>)`; `ColorPresets.all(monetA1: Int, monetA3: Int): List<Preset>` in spec order: `default`, `monet`, `glass`, white, red `#FF3B30`, orange `#FF9500`, yellow `#FFCC00`, green `#34C759`, teal `#30B0C7`, blue `#007AFF`, purple `#AF52DE`, Sunset `#FF5F6D→#FFC371`, Ocean `#00C6FF→#0072FF`, Aurora `#43E97B→#38F9D7`, Candy `#F857A6→#FF5858`, Violet `#A18CD1→#FBC2EB`, Monet gradient (`monetA1→monetA3`). Gradient presets write mode `gradient`, both colours, dir `vertical`; Monet preset writes source `wallpaper`.
- `ColorPresets.selected(all: Map<String, *>, presets: List<Preset>): String?` — id of the preset whose `values` all match, else null (shows no ring; "Custom…" is the state).

- [ ] **Step 1: Failing tests**: `presetsInSpecOrder` (ids list equals the 17 above), `oceanSelectedWhenPrefsMatch`, `editedGradientSelectsNothing` (Ocean with `clock_color2` changed → null).
- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS. Step 5: Commit** `feat: colour presets`

### Task 10: Editor shell (full-screen preview, faces, capsule)

**Files:**
- Modify: `editor/LockEditorActivity.kt`, `editor/PreviewView.kt`, `res/layout/activity_lock_editor.xml`, `clock/FaceList.kt`, `res/values/strings.xml`
- Delete: `editor/EditorTabs.kt`, unused strings/arrays it alone used
- Test: `app/src/test/java/dev/ntweaks/clock/FaceListTest.kt`

**Interfaces:**
- Produces: `FaceList.next(current: String?, dir: Int): String` over `NAMES.keys` (wraps; unknown current → first).
- `PreviewView` fills the screen (no padding, `fit` to the window); draws the date line above the clock from `DateStyle` (format via `DateText`, Nothing's default size 16 sp × `sizePct`); exposes callbacks `onSwipe: (dir: Int) -> Unit`, `onClockTap`, `onDateTap`, `onWidgetsTap`, `onShortcutTap: (slot: String) -> Unit`, and rect getters used by the activity to place the capsule. Horizontal fling (> 600 dp/s, |dx| > |dy|) starting outside the clock → `onSwipe`. Page dots under the clock (count `NAMES.size`, current filled).
- Activity layout: preview full-bleed; top bar with `Ios.pill("Cancel")` and `Ios.pill("Done", primary = true)` under the status bar inset; bottom row placeholder container (filled by Task 12). The clock tap shows a floating capsule (`Font · Colour · Style`, Font hidden for Dot) below the clock for 4 s or until another tap; each item calls the matching sheet from Task 11. Swipes call `show(FaceList.next(face, dir))` and show the face name for 1 s; a face that fails to load is skipped with the existing toast.

- [ ] **Step 1: Failing test** `nextWraps`: `assertEquals("DEFAULT", FaceList.next("NTWEAKS_DEPTH", 1))`, `assertEquals("NTWEAKS_DEPTH", FaceList.next("DEFAULT", -1))`, `assertEquals("DEFAULT", FaceList.next("BOGUS", 1))`.
- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS + build + install;** on device: editor opens full screen, swiping changes faces with dots, tapping the clock shows the capsule, Cancel/Done work as before. Screenshot (unlocked; app only).
- [ ] **Step 5: Commit** `feat: iOS-style editor shell with face swiping`

### Task 11: Sheets — Font, Colour, Style, Date

**Files:** Create `app/src/main/java/dev/ntweaks/editor/Sheets.kt`; Modify `editor/LockEditorActivity.kt`, `ui/ColorDialog.kt` (extract the HSV/hex controls into `ColorPicker.view(context, initial, onChange): View` used inline and by the dialog), `res/values/strings.xml`

**Interfaces:**
- `class Sheets(activity: LockEditorActivity, draft: DraftPrefs, refresh: () -> Unit, pickFont: () -> Unit)` with `font()`, `colour()`, `colourAdvanced()`, `style()`, `date()`; each opens an `Ios.sheet`.
- Font: weight slider 100–900 step 100; rows from `FontSpec.DEFAULT`, `FontImport.BUNDLED`, `FontImport.imported()`, `FontImport.phone()` with a `12:45` sample in that typeface; "Import font…".
- Colour: `ColorPresets.all(accent1, accent3)` grid (5 per row, ring on `selected`), transparency slider (0–100), AOD segmented (White / Same colour), "Custom…" → `colourAdvanced()` with back to presets: segmented Solid/Monet/Gradient/Glass + controls per the spec (Solid → inline `ColorPicker`; Monet → Wallpaper colour / Accent segmented + seed `ColorPicker`; Gradient → two colour rows opening `ColorDialog`, Vertical/Horizontal, Swap, "Use Monet colours"; Glass → note text). Result swatch at the top. Monet colours come from `getColor(android.R.color.system_accent1_200/600, system_accent3_200/600)` by `dark`.
- Style: Warp toggle + Gap slider 0–48 (Depth only); animation segmented None/Slide/Fade/Roll/Blur (GoodNoth faces only). Picking an animation writes `clock_anim`, then `preview_shift_min` = 1, and after 1200 ms back to 0 (posted on the preview; cancelled if the sheet closes).
- Date: Show toggle; format rows (spec presets, each showing today's date) + "Custom…" (text field validated with `ClockPattern.isValid`, error text when invalid); All caps toggle; Font segmented Stock / Same as clock; Size slider 80–160; Colour segmented Stock / Same as clock / Custom (+ colour row → `ColorDialog`).
- Glass mode on: editor sets `GlassSource.override` to the preview's wallpaper frame so the preview shows glass.

- [ ] **Step 1: Implement. Step 2: suite PASS + build + install.** Device: every sheet opens over a blurred preview; each preset changes the preview clock live; Custom… shows the advanced sheet and back returns; Blur animation preview ticks up and back; date sheet changes the preview date. Screenshots of each sheet.
- [ ] **Step 3: Commit** `feat: iOS sheets for font, colour presets, style and date`

### Task 12: Bottom row, widgets tiles, Done

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/WidgetTiles.kt`, `app/src/main/java/dev/ntweaks/editor/GlassFrame.kt`
- Modify: `editor/LockEditorActivity.kt`, `editor/PreviewView.kt`, `editor/Sheets.kt`
- Test: `app/src/test/java/dev/ntweaks/clock/WidgetTilesTest.kt`

**Interfaces:**
- `WidgetTiles.parse(json: String?, cell: Int, left: Int, top: Int, expand: Boolean): List<Rect>` — rect per info `(left + cellX·cell, top + cellY·cell, … + spanX/spanY·cell)`; rows beyond 2 dropped unless `expand`; null/`"null"`/malformed → empty (org.json in a try).
- `GlassFrame.write(service: XposedService, frame: Bitmap)` — scale to `GlassMath.reduce(w, h, 8)`, PNG into remote file `glass_frame.png`; the activity then puts `glass_version = System.currentTimeMillis()` in the draft.
- Preview: widget tiles (frosted rounded rects inset by Nothing's 29 px padding) under the clock, or a "+ Widgets" frosted capsule; two 52 dp frosted shortcut circles with the current affordance icon (`Shortcuts.icon`) at the bottom corners; between them `Wallpaper` and `Depth` frosted round buttons (Depth filled white when on, disabled without cut-out).
- Widgets sheet: Show widgets segmented Auto/On/Off (`hide_widgets`), row "Edit Nothing widgets…" → `startActivity(Intent().setClassName("com.nothing.wallpaper", "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"))`; tiles reload in `onResume`.
- Shortcut sheet: rows from `Shortcuts.affordances()` with icons + "None"; disabled ones greyed with `explanation` as detail and not selectable; writes `shortcut_start|shortcut_end` into the draft.
- Wallpaper: `PickVisualMedia(ImageOnly)` → `WallpaperManager.getCropAndSetWallpaperIntent(uri)` with `FLAG_GRANT_READ_URI_PERMISSION`; on return reload `WallpaperSource`, re-read Depth; missing activity → toast.
- Depth: toggles a local `depthOn`; Done runs `settings put secure depth_effect_state 1|0` when changed.
- Done order: `draft.commitTo(remote)` → (glass mode) `GlassFrame.write` + `glass_version` committed → face apply → depth apply; failures toast what didn't apply. On editor start, remove `shortcut_*` from remote if `Shortcuts.selections()` already matches.

- [ ] **Step 1: Failing tests** `malformedInfosGiveNoTiles` (`null`, `"null"`, `"[{"` → empty), `tilesOnGrid` (`[{"id":1,"cellX":0,"cellY":0,"spanX":2,"spanY":2},{"id":2,"cellX":2,"cellY":0,"spanX":2,"spanY":1}]`, cell 246, left 48, top 900 → `Rect(48,900,540,1392)`, `Rect(540,900,1032,1146)`), `thirdRowDroppedUnlessExpanded`.
- [ ] **Step 2: FAIL. Step 3: Implement. Step 4: PASS + build + install.**
- [ ] **Step 5: Commit** `feat: editor shortcuts, wallpaper, depth and widget tiles`

### Task 13: Device acceptance

- [ ] Each colour mode on Depth (GoodNoth) and on NSegments (Nothing) on the real lock screen; glass matches the wallpaper behind the digits.
- [ ] Blur minute animation on the lock screen; preview animation in the editor.
- [ ] Date: format, caps, size, colour, font, hidden — on the lock screen.
- [ ] Shortcuts change on the lock screen; None clears; disabled ones not selectable.
- [ ] Depth toggles; wallpaper change reloads the preview.
- [ ] Widget tiles match a stock widget added through "Edit Nothing widgets…".
- [ ] Cancel leaves everything untouched (prefs, face, depth, shortcuts).
- [ ] Restore the user's settings afterwards except what they chose; stop frida-server if used; lock screen screenshots cropped to the clock/date area only.
- [ ] Commit any fixes; ledger the results.
