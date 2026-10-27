# GoodNoth custom clock in Nothing's editor — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the lock screen clock's customisation into Nothing's own editor behind an "Expand clock area" switch, with one custom clock, and delete the GoodNoth editor.

**Architecture:** The custom clock's settings live in one flat JSON in `Settings.Secure` (`goodnoth_clock`), keyed by the existing `Keys` names, so the SystemUI hooks keep reading a `SharedPreferences` — now `SecurePrefs`, an adapter over that JSON. In `com.nothing.wallpaper` a `DraftPrefs` seeded from the same JSON stages edits (live preview through the same hooks) and is written back on Done. Nothing's Clock face sheet, boxes and Effect popup are extended with views built from Nothing's own resources.

**Tech Stack:** Kotlin, libxposed API 102 (Vector), Android 16 / NOS 4.1, JUnit 4 on the JVM.

**Spec:** `docs/superpowers/specs/2026-10-28-goodnoth-stock-editor-design.md`

## Global Constraints

- Systemless only; hooks in `com.android.systemui`, `com.nothing.wallpaper`, `dev.ntweaks` (scope.list unchanged).
- Secure keys: `goodnoth_expand_clock` (`0`/`1`), `goodnoth_clock` (JSON), `goodnoth_stock_face` (face JSON).
- Ruling on the spec's field table: `goodnoth_clock` uses the existing flat `Keys` names (`clock_color_mode`, `clock_color`, `date_pattern`, …) instead of `colorMode`/nested `date`, so the hooks keep reading a `SharedPreferences`. Same values and defaults as the table.
- Ruling on Box rules: the default layout already fills the box, so `scale` is the clock's height as a fraction of the box (0.3..1) instead of the spec's 0.5..3 multiplier of Nothing's face size; `width` 0.3..1 as in the spec.
- One custom clock: face id `NTWEAKS_DEPTH`; never listed in Nothing's Clock Style list.
- No Glass anywhere. No other NTweaks faces, no unlocked hidden Nothing faces (`FaceList.EXTRA` / `LAYOUT_FOR` go).
- Box: from under the date row down by the stock clock and widget area, 333dp (`ClockBox.bottom(top, density)`). Valid layout: `scale` 0.3..1 (height fraction of the box), `width` 0.3..1 (fraction of the box width), clock rect inside the box, Depth subject rule `DepthWarp.clearance(...) >= DepthWarp.MIN_FRACTION` (0.5).
- Changes in Nothing's editor are staged; written only on Done; Cancel discards.
- Expand clock area and Nothing's Expand widget area (`lock_screen_expand_widget_enable`) are mutually exclusive.
- New UI in Nothing's editor uses Nothing's resources (`widget_list_head`, `NTClockEditTextStyle`, `bg_clock_edit_settings_item`, `NtSwitch`), English strings in code.
- Never attach Frida to `dev.ntweaks`. Restore the user's settings after device tests; crop lock screen shots to the clock area.
- Test runner: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh` (copy of the previous run-tests.sh).

## Review Focus

1. `goodnoth_clock` missing, empty or corrupt → every hook uses defaults, no crash (Task 1 test `corruptJsonGivesEmptyMap`).
2. Face changed elsewhere (Settings, adb) to a stock face while `goodnoth_expand_clock=1` → SystemUI treats the custom layout as off unless the face is `NTWEAKS_DEPTH` (Task 1 test `customActiveNeedsDepthFace`).
3. Expand toggled then Cancel → face, expand flag and JSON unchanged (Task 5 device step).
4. Turning on Nothing's Expand widget area while expand clock is on → expand clock off and the stock face restored on Done (Task 1 test `widgetExpandTurnsClockOff`).
5. Saved stock face is one GoodNoth no longer provides (e.g. `NSEGMENTS`) → restore falls back to `DEFAULT` (Task 1 test `removedStockFaceFallsBack`).

---

### Task 1: Settings model (pure)

**Files:**
- Create: `app/src/main/java/dev/ntweaks/clock/FlatJson.kt`, `clock/ClockSettings.kt`, `clock/ClockBox.kt`
- Test: `app/src/test/java/dev/ntweaks/clock/FlatJsonTest.kt`, `ClockSettingsTest.kt`, `ClockBoxTest.kt`
- Create: `.superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh` (copy of the 2026-10-27 one)

**Interfaces:**
- Produces:
  - `object FlatJson { fun encode(m: Map<String, Any?>): String; fun decode(s: String?): Map<String, Any> }` — values String, Int, Float, Boolean; floats always written with a `.`; decode: number with `.`/`e` → Float, else Int; anything unparseable → `emptyMap()`. (No org.json: it's a stub on the JVM.)
  - `object ClockSettings`:
    - `const val EXPAND = "goodnoth_expand_clock"; const val CLOCK = "goodnoth_clock"; const val STOCK_FACE = "goodnoth_stock_face"; const val FACE = "lock_screen_custom_clock_face"; const val WIDGET_EXPAND = "lock_screen_expand_widget_enable"`
    - `val KEYS: Set<String>` = `Keys.CLOCK_KEYS + Keys.DATE_KEYS` minus `HIDE_WIDGETS`, `PREVIEW_SHIFT`, `GLASS_VERSION`.
    - `fun migrate(remote: Map<String, *>): Map<String, Any>` — keeps `KEYS` only; bare `clock_scale/dx/dy/width` and every `…@face` key dropped (box layout starts fresh); `clock_color_mode=glass` → `default`.
    - `fun customActive(expand: Boolean, faceJson: String?): Boolean` — expand && face id (the `"clockId"` value) == `FaceList.DEPTH`.
    - `data class Plan(val face: String?, val stockFace: String?, val expand: Boolean, val widgetExpand: Boolean)` and `fun onDone(before: Plan, expandWanted: Boolean, widgetWanted: Boolean): Plan` — turning expand on saves `before.face` to `stockFace` and sets face `{"clockId":"NTWEAKS_DEPTH"}`; turning it off sets face to `stockFace` (or `{"clockId":"DEFAULT"}` if null or its id is not a face Nothing ships); `widgetWanted` true forces expand off; expand on forces widgetExpand off.
  - `data class Frame(val l: Float, val t: Float, val r: Float, val b: Float)` and `object ClockBox`:
    - `data class Layout(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f, val width: Float = 1f)`
    - `fun read(all: Map<String, *>): Layout` from `clock_dx`, `clock_dy`, `clock_scale`, `clock_width` (out-of-range → default; read ranges widened to 0.15..1.25 for the rubber band).
    - `fun frame(box: Frame, l: Layout): Frame` — `w = boxW*width`, `h = boxH*scale`, `left = box.l + (boxW - w)/2 + dx*boxW`, `top = box.t + dy*boxH`.
    - `fun valid(box: Frame, l: Layout, clearance: (Frame) -> Float): Boolean` — scale 0.3..1, width 0.3..1, frame inside box (±1 px), frame centre x within the box's middle half (`box.l + boxW/4 .. box.r - boxW/4`), `clearance(frame) >= DepthWarp.MIN_FRACTION`.
    - `fun bottom(top: Float, density: Float) = top + 333 * density` (stock clock + widget area)

- [ ] **Step 1: Write the failing tests**

```kotlin
// FlatJsonTest
@Test fun roundTrip() { val m = mapOf("a" to "x\"y", "b" to -12, "c" to 0.5f, "d" to true); assertEquals(m, FlatJson.decode(FlatJson.encode(m))) }
@Test fun wholeFloatStaysFloat() = assertEquals(1f, FlatJson.decode(FlatJson.encode(mapOf("s" to 1f)))["s"])
@Test fun corruptJsonGivesEmptyMap() = listOf(null, "", "{", "[1]", "{\"a\":}").forEach { assertEquals(emptyMap<String, Any>(), FlatJson.decode(it)) }

// ClockSettingsTest
@Test fun migrateKeepsClockAndDate() = assertEquals(mapOf("clock_color" to -1, "date_pattern" to "EEEE"),
    ClockSettings.migrate(mapOf("clock_color" to -1, "date_pattern" to "EEEE", "sb_clock_pattern" to "", "clock_scale@NSEGMENTS" to 2f, "clock_dy" to 0.1f)))
@Test fun migrateDropsGlass() = assertEquals("default", ClockSettings.migrate(mapOf("clock_color_mode" to "glass"))["clock_color_mode"])
@Test fun customActiveNeedsDepthFace() {
    assertTrue(ClockSettings.customActive(true, """{"clockId":"NTWEAKS_DEPTH","axes":[]}"""))
    assertFalse(ClockSettings.customActive(true, """{"clockId":"DEFAULT"}"""))
    assertFalse(ClockSettings.customActive(false, """{"clockId":"NTWEAKS_DEPTH"}"""))
}
@Test fun expandOnSavesStockFace() { val p = ClockSettings.onDone(Plan("""{"clockId":"NDOT_16b"}""", null, false, false), true, false)
    assertEquals("""{"clockId":"NDOT_16b"}""", p.stockFace); assertTrue(p.face!!.contains("NTWEAKS_DEPTH")); assertTrue(p.expand) }
@Test fun expandOffRestores() = assertEquals("""{"clockId":"NDOT_16b"}""",
    ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"NDOT_16b"}""", true, false), false, false).face)
@Test fun removedStockFaceFallsBack() = assertTrue(
    ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"NSEGMENTS"}""", true, false), false, false).face!!.contains("\"DEFAULT\""))
@Test fun widgetExpandTurnsClockOff() { val p = ClockSettings.onDone(Plan("""{"clockId":"NTWEAKS_DEPTH"}""", """{"clockId":"DEFAULT"}""", true, false), true, true)
    assertFalse(p.expand); assertTrue(p.widgetExpand); assertTrue(p.face!!.contains("DEFAULT")) }

// ClockBoxTest — box 0,100..1000,500
@Test fun defaultFillsBox() = assertEquals(Frame(0f, 100f, 1000f, 500f), ClockBox.frame(Frame(0f, 100f, 1000f, 500f), ClockBox.Layout()))
@Test fun narrowStaysCentred() = assertEquals(Frame(250f, 100f, 750f, 300f), ClockBox.frame(Frame(0f, 100f, 1000f, 500f), ClockBox.Layout(scale = 0.5f, width = 0.5f)))
@Test fun validInsideOnly() { val box = Frame(0f, 100f, 1000f, 500f); val clear = { _: Frame -> 1f }
    assertTrue(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.5f), clear))
    assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.5f, dy = 0.6f), clear))
    assertFalse(ClockBox.valid(box, ClockBox.Layout(scale = 0.2f), clear))
    assertFalse(ClockBox.valid(box, ClockBox.Layout(width = 0.3f, dx = 0.3f), clear))  // centre at 0.8 of the width
    assertFalse(ClockBox.valid(box, ClockBox.Layout(), { 0.4f })) }
@Test fun boxEndsAt35Percent() = assertEquals(844, ClockBox.bottom(2412))
```

- [ ] **Step 2: Run tests, expect FAIL (unresolved references)** — `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh`
- [ ] **Step 3: Implement the three files** to the signatures above.
- [ ] **Step 4: Run tests, expect all PASS**
- [ ] **Step 5: Commit** `feat: custom clock settings model (Secure JSON, box layout, expand plan)`

### Task 2: SystemUI reads the Secure settings; migration

**Files:**
- Create: `app/src/main/java/dev/ntweaks/hook/SecurePrefs.kt`
- Modify: `hook/ModuleMain.kt` (pass `SecurePrefs` to clock, date and widget hooks in SystemUI), `hook/clock/WidgetAreaHook.kt`, `ui/MainActivity.kt`
- Test: none new (adapter is Android-bound); device check.

**Interfaces:**
- Consumes: `FlatJson`, `ClockSettings`.
- Produces: `class SecurePrefs(context: Context) : SharedPreferences` — read-only view of `FlatJson.decode(Secure goodnoth_clock)` plus `ClockSettings.EXPAND` as a Boolean and `ClockSettings.FACE` as a String; a `ContentObserver` on all three URIs refreshes the map and calls listeners with each changed key; `edit()` throws. Needs a Context: create it lazily from the hooked Application (ModuleMain already captures it in `hookAppCreate`); until then reads are empty.

- [ ] **Step 1:** Implement `SecurePrefs`; in `ModuleMain` SystemUI branch pass `SecurePrefs` instead of `prefs` to `WidgetAreaHook`, `DateHook` and `clockFeatures` (status bar and shortcuts keep the remote prefs).
- [ ] **Step 2:** `WidgetAreaHook.update`: hide Nothing's widget area exactly when `ClockSettings.customActive(expand, face)`; drop the `HIDE_WIDGETS` auto/on/off logic and `hidesWidgets()`.
- [ ] **Step 3:** Migration in `MainActivity.onCreate`: if `Settings.Secure goodnoth_clock` is null, `Root.run("settings put secure goodnoth_clock '<FlatJson.encode(ClockSettings.migrate(remotePrefs.all))>'")` (single quotes escaped). Status bar prefs untouched.
- [ ] **Step 4:** Build, install, restart SystemUI. Verify: `adb shell settings get secure goodnoth_clock` shows the user's red colour/date keys; lock screen clock still red with the user's date pattern (crop to clock/date).
- [ ] **Step 5:** `adb shell settings put secure goodnoth_clock '{"clock_color_mode":"custom","clock_color":-16776961}'` → clock turns blue without restarting SystemUI; then put the migrated JSON back and confirm red.
- [ ] **Step 6:** Run tests; commit `feat: SystemUI reads the custom clock from Secure settings`.

### Task 3: Delete the GoodNoth editor, Glass and extra faces

**Files:**
- Delete: `editor/` except `FontImport.kt` (move to `ui/FontImport.kt`), `hook/clock/EditorBridge.kt`, `hook/clock/GlassSource.kt`, `render/DotSecondsRenderer.kt`, `clock/DotSeconds.kt`, `clock/WidgetTiles.kt`, `clock/ShortcutPlan.kt` if only the editor used it, `editor/Shortcuts.kt`, `editor/WallpaperSource.kt`, `ui/M3.kt` / `ui/ColorDialog.kt` if unused after; their tests (`DraftPrefsTest` moves with `DraftPrefs`, see below; `GlassMathTest`, `DotSecondsTest`, `WidgetTilesTest`, `ShortcutPlanTest`/`ShortcutsTest`/`WallpaperSourceTest` if their code goes).
- Keep: `editor/DraftPrefs.kt` → move to `clock/DraftPrefs.kt` (Task 5 uses it), `clock/ColorPresets.kt` (minus `glass`), `EditorGeometry.rubber/edge/snap`.
- Modify: `clock/FaceList.kt` (only `DEPTH`; delete `EXTRA`, `LAYOUT_FOR`, `NAMES`, `DOT`, `CUSTOM` → `CUSTOM = setOf(DEPTH)`), `hook/clock/FaceListHook.kt` + `FaceCreateHook.kt` (register only `NTWEAKS_DEPTH`; no layout swap), `clock/Ink.kt` + `render/InkPaint.kt` (no Glass), `clock/ClockStyle.kt` (no layout fields: `scale/dx/dy/width` now come from `ClockBox.read`), `Keys.kt` (drop `GLASS_VERSION`, `PREVIEW_SHIFT` stays for the preview tick, drop `perFace`/`isClock`'s `@` handling, drop `HIDE_WIDGETS`, `F_EDITOR`), `hook/ModuleMain.kt` (no `Keys.APP_PKG` branch), `AndroidManifest.xml` (no `LockEditorActivity`), `ui/MainActivity.kt` (lock screen card starts `Intent().setClassName("com.nothing.wallpaper", "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity")`), resources only the editor used.
- Modify: `hook/clock/DepthMask.kt` — drop the parts only the in-app preview used (keep the SystemUI and wallpaper subject mask).
- Modify: `hook/clock/ClockLayoutHook.kt` — Nothing's faces get no scale/offset; only the custom clock is placed (Task 4 fills in the box).

- [ ] **Step 1:** Delete/move as listed; fix compile errors by deleting dead callers, not by stubbing.
- [ ] **Step 2:** Update tests that referenced removed faces/glass (`FaceListTest`, `ColorPresetsTest` expects 16 presets without `glass`, `InkTest`, `ClockStyleTest`).
- [ ] **Step 3:** Run tests (all pass), `./gradlew :app:assembleDebug -q` (no errors), `grep -rn "Glass\|DOT_SECONDS\|LockEditor\|EditorBridge" app/src` → nothing.
- [ ] **Step 4:** Device: install, restart SystemUI; lock screen shows the custom clock as before (face is `NTWEAKS_DEPTH`); Nothing's Clock Style list in the stock editor no longer shows Depth, Dot Seconds or the classic faces; GoodNoth's lock screen card opens Nothing's editor.
- [ ] **Step 5:** Commit `refactor: drop the GoodNoth editor, Glass and extra faces`.

### Task 4: The box on the real lock screen; notifications below it

**Files:**
- Modify: `hook/clock/FaceDrawHook.kt` (measure), `hook/clock/ClockLayoutHook.kt` (place), `hook/clock/WidgetAreaHook.kt` or new `hook/clock/NotificationTopHook.kt`
- Test: `ClockBoxTest` already covers the math.

**Interfaces:**
- Consumes: `ClockBox.read/frame/bottom`, `ClockSettings.customActive`, `SecurePrefs`.
- Produces: `object KeyguardBox { fun frame(v: View): Frame? }` in `ClockLayoutHook.kt` — screen-coordinates box: top = bottom of `keyguard_slice_view` (date row) on screen, bottom = `ClockBox.bottom(screenH)`, full width; null when not custom-active.

- [ ] **Step 1:** Measure: in `FaceDrawHook`'s `onMeasure` hook, when custom-active and the view is a lock screen slot (`lockscreen_clock_view` or `_large`), `setMeasuredDimension(boxW*width, boxH*scale)` from `ClockBox.frame`.
- [ ] **Step 2:** Place: in `ClockLayoutHook.apply`, when custom-active, offset the view so its on-screen rect equals `ClockBox.frame(KeyguardBox.frame(v), ClockBox.read(prefs.all))` (convert with the parent's `getLocationOnScreen`); otherwise leave Nothing's layout alone.
- [ ] **Step 3:** Notifications: pull SystemUI (`adb shell pm path com.android.systemui`), jadx with `-Xmx3g -j 2`, find where the keyguard notification stack's top is set (search `SharedNotificationContainer`, `setStackTopMargin`, `notificationContainerBounds`, `KeyguardClockPositionAlgorithm`). Hook it to `max(original, box bottom + 16dp)` while custom-active. Record the class/method in the ledger.
- [ ] **Step 4:** Device (expand set by adb: `settings put secure goodnoth_expand_clock 1`, face already Depth): uiautomator shows `lockscreen_clock_view` inside y 239..844 and the first notification row's top ≥ the clock bottom; widgets hidden. `goodnoth_expand_clock 0` → stock widget area back. Restore the user's value afterwards.
- [ ] **Step 5:** Run tests; commit `feat: custom clock fills the expanded box; notifications below it`.

### Task 5: Nothing's editor — staging, Expand clock area row, Done/Cancel

**Files:**
- Create: `app/src/main/java/dev/ntweaks/hook/stock/StockEditor.kt` (draft + Done/Cancel + expand semantics), `hook/stock/ClockSheet.kt` (row + section swap shell), `hook/stock/NtViews.kt` (builders for Nothing-styled rows/headers/option buttons from the wallpaper app's resources)
- Modify: `hook/ModuleMain.kt` (`com.nothing.wallpaper` branch installs `StockEditor` and passes its draft to `clockFeatures` instead of the remote prefs)

**Interfaces:**
- Consumes: `DraftPrefs`, `FlatJson`, `ClockSettings.onDone/Plan`, Nothing classes found in the spec's hook table (`ClockPickerBottomSheet`, `ClockPickerPage`, `J7.i` Done `C0()` / Cancel `z0()`, `U5.e` widget-expand pending flow, `LockScreenFragment`).
- Produces:
  - `object StockEditor { val draft: DraftPrefs; var expand: Boolean /* staged */; fun install(m: XposedModule, cl: ClassLoader); fun onChanged(): Unit /* refresh preview + boxes */ }`
  - `object NtViews { fun switchRow(ctx: Context, title: String, tips: String, checked: Boolean, onChange: (Boolean) -> Unit): View; fun header(ctx: Context, text: String): TextView; fun options(ctx: Context, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View; fun swatches(ctx: Context, colors: List<List<Int>>, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View; fun slider(ctx: Context, from: Int, to: Int, value: Int, onSet: (Int) -> Unit): View }` — inflate/resolve by name with `res.getIdentifier(name, "layout"/"style"/"drawable", "com.nothing.wallpaper")`.
  - `ClockSheet.customContainer: (Context) -> ViewGroup?` hook point Task 6 fills.

- [ ] **Step 1:** Verify Secure writes: `adb shell dumpsys package com.nothing.wallpaper | grep WRITE_SECURE_SETTINGS` shows `granted=true`. If not, switch the store to the face JSON's `metadata` per the spec's fallback and note it in the ledger.
- [ ] **Step 2:** `StockEditor.install`: when `LockScreenPreviewActivity` starts, seed `draft` from `FlatJson.decode(Secure goodnoth_clock)` and `expand` from `goodnoth_expand_clock`; hook Done (`J7.i.C0()`) to compute `ClockSettings.onDone(before, expand, widgetWanted)` (widgetWanted = Nothing's staged widget-expand value from `U5.e`) and write `goodnoth_clock` (`FlatJson.encode(draft.all)`), `goodnoth_expand_clock`, `goodnoth_stock_face`, `lock_screen_custom_clock_face` and `lock_screen_expand_widget_enable` with `Settings.Secure.putString/putInt` after Nothing's own save; hook Cancel (`J7.i.z0()`) to drop the draft.
- [ ] **Step 3:** `ClockSheet`: after `ClockPickerPage.onAttachedToWindow`, insert `NtViews.switchRow("Expand clock area", "Turn on to make the clock area bigger and hide widgets.", StockEditor.expand)` at the top; on: hide `clock_style_text`, `clockListView`, `clock_size_text`, `clockSize`, `clock_align_text`, `clockAlign`, `unlock_animation` and show the custom container (empty `ScrollView` for now); off: the reverse. Turning it on also stages Nothing's widget expand off (call the `J7.i.D(false)` path); Nothing turning widget expand on stages ours off.
- [ ] **Step 4:** Hide `NTWEAKS_DEPTH` from the Clock Style list (filter the list passed to `ClockSnapshotListView.i`).
- [ ] **Step 5:** Device: toggle on → Done → `settings get secure` shows expand 1, face Depth, stock face saved; toggle off → Done → original face back; toggle → Cancel → nothing changed (Review Focus 3); widget expand on → clock expand off (Review Focus 4). Restore the user's face and expand afterwards.
- [ ] **Step 6:** Run tests; commit `feat: Expand clock area switch in Nothing's clock sheet`.

### Task 6: The custom clock's sections (Nothing style)

**Files:**
- Create: `hook/stock/CustomSections.kt`, `hook/stock/ColourPicker.kt`
- Modify: `hook/stock/ClockSheet.kt` (fill the container)

**Interfaces:**
- Consumes: `NtViews`, `StockEditor.draft/onChanged`, `ColorPresets.all/selected`, `DateText`/`ClockPattern.isValid`, `FontLoader` (typefaces for samples), the module's remote files list for imported fonts.
- Produces: `object CustomSections { fun build(ctx: Context): View }`; `object ColourPicker { fun show(ctx: Context, initial: Int, onPick: (Int) -> Unit) }` — AlertDialog in the app's theme with hue/saturation/brightness `SeekBar`s, a swatch and a `#RRGGBB` field (same validation as `ColorResolver.parseHex`).

- [ ] **Step 1:** Sections, top to bottom, each a `NtViews.header` + controls, every control writing `StockEditor.draft` then `onChanged()`:
  - **Colour:** `swatches` from `ColorPresets.all(monetA1, monetA3)`; options Solid / Monet / Gradient with their controls (colour rows → `ColourPicker`; Monet source wallpaper/accent; gradient from/to/swap/direction); Opacity `slider(0, 100)`; AOD colour options.
  - **Font:** weight `slider(100, 900)` stepping 100; font list (default, bundled, imported, phone) with samples; "Import font…" (Task 9).
  - **Effects:** animation options None / Slide / Fade / Roll / Blur (Blur writes `PREVIEW_SHIFT` 1 then 0 after 1200 ms); Gap `slider(0, 48)`.
  - **Date:** Show switch row; format options (`""`, `EEEE d MMMM`, `d MMM`, `EEE d`, `dd/MM`, `EEEE`) + Custom pattern dialog validated with `ClockPattern.isValid`; Caps switch row; font Stock/Clock; size `slider(80, 160)`; colour Stock/Clock/Custom.
- [ ] **Step 2:** Device: open Nothing's editor, expand on, each section visible and scrolls; changing a preset recolours the preview clock live; Blur ticks the minute; date pattern updates the preview date; Done → lock screen matches; restore the user's values.
- [ ] **Step 3:** Run tests; commit `feat: custom clock settings in Nothing's clock sheet`.

### Task 7: The expanded box in Nothing's editor

**Files:**
- Create: `hook/stock/EditorBox.kt`

**Interfaces:**
- Consumes: `StockEditor.expand`, Nothing's `ClockHostEditPreview` (border height `I()`), `ClockHostEditBorderView.d(int)`, the widget `CellLayout`, its empty view and `accessibility_layout`, `com.android.launcher3.f` (DeviceProfile) heights, `ClockBox.bottom`.
- Produces: `object EditorBox { fun frame(): Frame? /* box in the preview's coordinates */; fun animate(expand: Boolean) }`.

- [ ] **Step 1:** When `expand` changes (and on attach): animate the clock border height from Nothing's to the box bottom (`ClockBox.bottom` at the preview's scale) and the widget box's alpha/visibility to 0 (and back), 400 ms, `PathInterpolator(0.4f, 0f, 0f, 1f)`; widget box not tappable while expanded.
- [ ] **Step 2:** The preview clock is laid out with `ClockBox.frame(EditorBox.frame(), ClockBox.read(draft.all))` (same hook path as Task 4 Step 1–2, using `EditorBox.frame()` in this process).
- [ ] **Step 3:** Device: toggling the switch animates both boxes like Nothing's widget expand; the clock fills the box; turning it off restores Nothing's boxes exactly (compare screenshots).
- [ ] **Step 4:** Commit `feat: expanded clock box in Nothing's editor`.

### Task 8: Drag and resize inside the box

**Files:**
- Create: `hook/stock/BoxGestures.kt`
- Test: `ClockBoxTest` (add `edgeKeepsInsideBox`)

**Interfaces:**
- Consumes: `EditorBox.frame()`, `ClockBox.Layout/frame/valid`, `EditorGeometry.rubber/edge/snap`, `DepthMask` (subject top in the editor: Nothing's `wallpaper_depth_image`), `DepthWarp.clearance`.
- Produces: touch handling on `ClockHostEditPreview` while expanded; writes `clock_dx/dy/scale/width` to the draft.

- [ ] **Step 1: Failing test** — `@Test fun edgeKeepsInsideBox()`: from `Layout()` towards `Layout(dy = 0.4f)` with `scale = 1` the `EditorGeometry.edge` result has `dy == 0f` (± 0.01) under `ClockBox.valid` with `clearance = { 1f }`.
- [ ] **Step 2:** Implement: tap still opens Nothing's sheet; a drag moves; a touch within 28dp of a corner of the selected clock resizes (width about the centre, height from the opposite edge, a top corner moves the top); per gesture: wanted → per-axis `edge` against `ClockBox.valid` (`dx`; `dy+scale`; `width`) → shown = good + `rubber` (120 dp for offsets, 0.3 for scale/width); release → 280 ms `DecelerateInterpolator(1.5f)` back to good; dashed box outline while dragging; corner handles in `systemGestureExclusionRects`; if the starting layout is already invalid, don't enforce until it's valid.
- [ ] **Step 3:** Tests pass; device: drag and resize stay inside the box, overshoot springs back, Depth subject rule blocks covering more than half; Done → lock screen matches.
- [ ] **Step 4:** Commit `feat: drag and resize the custom clock inside the box`.

### Task 9: Warp in the Effect popup; font import

**Files:**
- Create: `hook/stock/EffectWarp.kt`, `app/src/main/java/dev/ntweaks/ui/FontImportActivity.kt`
- Modify: `AndroidManifest.xml` (exported, translucent `FontImportActivity`), `ui/FontImport.kt`
- Test: `ClockSettingsTest` add `warpOnlyWithDepthAndExpand`

**Interfaces:**
- Produces: `fun ClockSettings.warpEnabled(expand: Boolean, depthOn: Boolean): Boolean = expand && depthOn`; `FontImportActivity` — opens `ACTION_OPEN_DOCUMENT` (fonts), `FontImport.import(...)`, returns `RESULT_OK` with extra `"font"` = `FontSpec.encode()`, finishes.

- [ ] **Step 1: Failing test** `warpOnlyWithDepthAndExpand` (true only for `(true, true)`).
- [ ] **Step 2:** `EffectWarp`: after `C0773e.c()`, append a "Warp digits" item (Nothing's `item_popup_effect_menu` row; tick = `clock_warp`), enabled per `warpEnabled(StockEditor.expand, depth item selected)`; intercept its click before `LSF.Y3` and toggle `clock_warp` in the draft, keeping the popup open.
- [ ] **Step 3:** "Import font…" in Task 6's font list starts `FontImportActivity` for result from the wallpaper activity; on result, write `clock_font` and rebuild the list.
- [ ] **Step 4:** Device: Warp row shows under Depth/No Effect, toggles the preview warp, disabled with No Effect; importing a .ttf selects it and the lock screen uses it after Done.
- [ ] **Step 5:** Run tests; commit `feat: warp in the Effect popup; font import from Nothing's editor`.

### Task 10: Device acceptance

- [ ] Snapshot `settings get secure` for the five keys and the remote prefs first.
- [ ] Run every spec "Device acceptance" line; no crash/ANR in `logcat` for SystemUI and `com.nothing.wallpaper`.
- [ ] Restore the user's settings exactly (compare with the snapshot); stop frida-server if anything started it; remove `ntweaks_adb_keeper` only when the user says the work is done.
- [ ] Ledger the results; commit any fixes.
