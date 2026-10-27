# GoodNoth custom clock in Nothing's editor — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the lock screen clock's customisation into Nothing's own editor behind an "Expand clock area" switch, with one custom clock, and delete the GoodNoth editor.

**Architecture:** The custom clock's settings live in one flat JSON in `Settings.Secure` (`goodnoth_clock`), keyed by the existing `Keys` names, so the SystemUI hooks keep reading a `SharedPreferences` — now `SecurePrefs`, an adapter over that JSON. In `com.nothing.wallpaper` a `DraftPrefs` seeded from the same JSON stages edits (live preview through the same hooks) and is written back on Done. Nothing's Clock face sheet, boxes and Effect popup are extended with views built from Nothing's own resources.

**Tech Stack:** Kotlin, libxposed API 102 (Vector), Android 16 / NOS 4.1, JUnit 4 on the JVM.

**Spec:** `docs/superpowers/specs/2026-10-28-goodnoth-stock-editor-design.md`

## Global Constraints

- Systemless only; hooks in `com.android.systemui`, `com.nothing.wallpaper`, `dev.ntweaks` (scope.list unchanged).
- Secure keys: `goodnoth_expand_clock` (`0` off, `1` static, `2` dynamic), `goodnoth_clock` (JSON). (`goodnoth_stock_face` dropped with the spec revision of 2026-10-28.)
- Ruling on the spec's field table: `goodnoth_clock` uses the existing flat `Keys` names (`clock_color_mode`, `clock_color`, `date_pattern`, …) instead of `colorMode`/nested `date`, so the hooks keep reading a `SharedPreferences`. Same values and defaults as the table.
- Ruling on Box rules: the default layout already fills the box, so `scale` is the clock's height as a fraction of the box (0.3..1) instead of the spec's 0.5..3 multiplier of Nothing's face size; `width` 0.3..1 as in the spec.
- One custom clock: face id `NTWEAKS_DEPTH`, listed in Nothing's Clock Style with our pencil centred on its tile.
- No Glass anywhere. No other NTweaks faces, no unlocked hidden Nothing faces (`FaceList.EXTRA` / `LAYOUT_FOR` go).
- Modes: `SMALL` (expand off, Depth face), `STATIC`, `DYNAMIC`. Box from under the date row; bottom: SMALL top + 145dp, STATIC top + 333dp, DYNAMIC 50% of the screen. Layout keys per mode: `clock_scale@<mode>` etc. (`small`, `static`, `dynamic`); the look keys are shared. Dynamic collapse floor: clock top + 145dp; gap to notifications 12dp. Valid layout: `scale` 0.3..1 (height fraction of the box), `width` 0.3..1 (fraction of the box width), clock rect inside the box, Depth subject rule `DepthWarp.clearance(...) >= DepthWarp.MIN_FRACTION` (0.5).
- Changes in Nothing's editor are staged; written only on Done; Cancel discards.
- Expand clock area and Nothing's Expand widget area (`lock_screen_expand_widget_enable`) are mutually exclusive.
- New UI in Nothing's editor uses Nothing's resources (`widget_list_head`, `NTClockEditTextStyle`, `bg_clock_edit_settings_item`, `NtSwitch`), English strings in code.
- Never attach Frida to `dev.ntweaks`. Restore the user's settings after device tests; crop lock screen shots to the clock area.
- Test runner: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh` (copy of the previous run-tests.sh).

## Review Focus

1. `goodnoth_clock` missing, empty or corrupt → every hook uses defaults, no crash (Task 1 test `corruptJsonGivesEmptyMap`).
2. Face changed elsewhere to a stock face while `goodnoth_expand_clock` ≠ 0 → no GoodNoth layout, widgets shown (Task 5 test `modeNeedsDepthFace`).
3. Expand or mode changed then Cancel → expand value and JSON unchanged (Task 7 device step).
4. Turning on Nothing's Expand widget area while expand clock is on → expand clock off on Done, and the reverse (Task 7 device step).
5. Dynamic with notifications that fit below the saved clock → clock unchanged; never collapses past the floor (Task 6 tests `fittingNotificationsLeaveClock`, `collapseStopsAtFloor`).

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

### Task 5: Modes — small, static, dynamic boxes and per-mode layouts

**Files:**
- Modify: `clock/ClockSettings.kt` (drop `STOCK_FACE`, `Plan`, `onDone`, `restore*`, `GONE`; add `Mode`), `clock/ClockBox.kt`, `Keys.kt` (`isClock` accepts `@mode` layout keys), `hook/SecurePrefs.kt` (EXPAND as Int), `hook/clock/ClockLayoutHook.kt`, `hook/clock/WidgetAreaHook.kt`, `hook/DateHook.kt`
- Test: `ClockSettingsTest.kt`, `ClockBoxTest.kt`

**Interfaces:**
- Produces:
  - `enum class ClockSettings.Mode(val key: String) { SMALL("small"), STATIC("static"), DYNAMIC("dynamic") }`
  - `fun ClockSettings.mode(expand: Int, faceJson: String?): Mode?` — null unless the face is `NTWEAKS_DEPTH`; 1 → STATIC, 2 → DYNAMIC, else SMALL.
  - `val Mode.expanded get() = this != SMALL` (widgets hidden, notifications follow the clock).
  - `fun ClockBox.bottom(mode: Mode, top: Float, density: Float, screenH: Int): Float`
  - `fun ClockBox.read(all: Map<String, *>, mode: Mode): Layout` (keys `clock_scale@small` …)
  - `fun SharedPreferences.clockMode(): Mode?` (replaces `customClockActive`)

- [ ] **Step 1: Failing tests** — `modeNeedsDepthFace` (Depth + 1 → STATIC, + 2 → DYNAMIC, + 0 → SMALL, stock face + 1 → null); `smallBoxIsStockSlot` (`bottom(SMALL, 251f, 2.625f, 2412)` ≈ 632); `staticBoxIsStockArea` (≈ 1125); `dynamicBoxIsHalfScreen` (1206); `layoutIsPerMode` (`read(mapOf("clock_scale@static" to .5f), STATIC).scale == .5f`, same map for DYNAMIC → 1f); `isClockAcceptsModeKeys`.
- [ ] **Step 2:** Run; expect compile failures / FAIL.
- [ ] **Step 3:** Implement. SystemUI: the custom clock is placed in its mode's box whenever `clockMode() != null`. SMALL keeps the widgets where stock puts them (after layout, offset the widget container so its top is the SMALL box bottom, since Nothing pins it to the clock's bottom). Widgets hidden, date styling and notification-top only when `expanded`.
- [ ] **Step 4:** Tests pass; device: each of 0/1/2 with Depth → clock bounds as the tests predict, widgets at stock place in SMALL; stock face → stock bounds; restore settings.
- [ ] **Step 5:** Commit `feat: small, static and dynamic clock modes`.

### Task 6: Dynamic collapse

**Files:**
- Modify: `clock/ClockBox.kt`, `hook/clock/ClockLayoutHook.kt`
- Test: `ClockBoxTest.kt`

**Interfaces:**
- Produces: `fun ClockBox.collapse(f: Frame, limit: Float, notifications: Float, gap: Float, floor: Float): Frame` — bottom = `min(f.b, limit − notifications − gap)` but not above `f.t + floor`; keeps top and horizontal centre, width scaled by the same factor as height; `notifications == 0` → `f`.

- [ ] **Step 1: Spike (device, read-only):** find the keyguard notification stack's content height and its bottom limit in SystemUI (candidates: `NotificationStackScrollLayout` intrinsic/content height, `KeyguardRootViewModel.onNotificationContainerBoundsChanged` bottom, the keyguard max-notifications calculator). Ledger what was found. If no usable height exists, stop and ask the user.
- [ ] **Step 2: Failing tests** — `fittingNotificationsLeaveClock`; `collapseShrinksToFit`; `collapseStopsAtFloor`; `collapseKeepsCentreAndAspect`.
- [ ] **Step 3:** Implement `collapse`; in DYNAMIC, place the clock at `collapse(...)` and re-place when the stack's content height changes (animate with the stack, no jumps).
- [ ] **Step 4:** Tests pass; device: one notification that fits → clock bounds unchanged; several → clock shrinks so the stack fits, notifications 12dp below; clearing them grows it back; floor holds.
- [ ] **Step 5:** Commit `feat: dynamic clock collapses only when notifications need the room`.

### Task 7: Nothing's editor — custom clock first with a pencil, options page, Expand switch, Static/Dynamic, Done/Cancel

**Files:**
- Create/finish: `hook/stock/StockEditor.kt` (staging), `hook/stock/ClockSheet.kt` (list order, pencil, options page), `hook/stock/NtViews.kt`
- Modify: `hook/ModuleMain.kt` (wallpaper branch: `Feature(Keys.F_STOCK_EDITOR) { StockEditor.install; ClockSheet.install }`, `clockFeatures(StockEditor.draft)`), `Keys.kt` (`F_STOCK_EDITOR`)

**Interfaces:**
- Consumes: `J7.i` (ctor; `C0` Done; `z0` discard; `o0` "changed"; `D(Boolean)` widget expand; `W0(String)` select), `ClockSnapshotListView.i(List, S1.a)` (clock list), its view holder bind (`ClockSnapshotListView$a$a.e(T1.a)`, item id `T1.a.a()`), `ClockPickerPage` (3-arg ctor), `widget_list_head`, `ic_edit`, `nt_ic_arrow_back`, `bg_clock_edit_settings_item`, `NTClockEditTextStyle`.
- Produces: `object StockEditor { val draft: DraftPrefs; var expand: Int /* staged 0/1/2 */; fun setExpand(v: Int); var onChanged: (() -> Unit)? }`; `object ClockSheet { fun install(m, cl); val sections: ViewGroup? /* Task 8 fills */ }`.

- [ ] **Step 1:** StockEditor: seed draft and `expand` from Secure on the view model's creation and on discard; `o0` also true when staged ≠ saved; Done writes `goodnoth_clock` and `goodnoth_expand_clock` before Nothing's save; `setExpand(≠0)` stages Nothing's widget expand off (`D(false)`), Nothing's `D(true)` stages ours to 0. No face switching (the user picks the custom clock in Clock Style).
- [ ] **Step 2:** Clock Style list: the custom clock moves to the front of the list passed to `ClockSnapshotListView.i`. Pencil: on each tile bind, the tile whose id is `NTWEAKS_DEPTH` gets an `ic_edit` ImageView centred over the clock preview (40dp round `bg_clock_edit_settings_item` backing), others lose it (recycled tiles). Tapping it selects the custom clock (`W0`) and opens the options page.
- [ ] **Step 3:** Options page inside `ClockPickerPage` over the stock sections (those go INVISIBLE, sheet size unchanged): back arrow + "Custom clock" title row; `NtViews.switchRow("Expand clock area", "Turn on to expand the clock area and hide widgets.")`; while on, Static / Dynamic option buttons; below, a `ScrollView` `sections` container. Back arrow and system back return to the stock sections.
- [ ] **Step 4:** Device: custom clock first in Clock Style; pencil on its tile only, also after scrolling the list; options page opens/closes; expand on → Static → Done → `goodnoth_expand_clock=1`; Dynamic → Done → 2; off → 0; change then Cancel → unchanged (Review Focus 3); widget expand on ↔ clock expand off (Review Focus 4). Restore settings.
- [ ] **Step 5:** Run tests; commit `feat: custom clock first in Clock Style; its pencil opens the options`.

### Task 8: The custom clock's sections (Nothing style)

**Files:**
- Create: `hook/stock/CustomSections.kt`, `hook/stock/ColourPicker.kt`
- Modify: `hook/stock/ClockSheet.kt` (fill `sections`)

**Interfaces:**
- Consumes: `NtViews`, `StockEditor.draft/onChanged`, `ColorPresets.all/selected`, `DateText`/`ClockPattern.isValid`, `FontLoader`, the module's remote files list for imported fonts.
- Produces: `object CustomSections { fun build(ctx: Context): View }`; `object ColourPicker { fun show(ctx: Context, initial: Int, onPick: (Int) -> Unit) }` — AlertDialog in the app's theme with hue/saturation/brightness `SeekBar`s, a swatch and a `#RRGGBB` field (same validation as `ColorResolver.parseHex`).

- [ ] **Step 1:** Sections, top to bottom, each a `NtViews.header` + controls, every control writing `StockEditor.draft` then `onChanged()` (shared by all modes):
  - **Colour:** `swatches` from `ColorPresets.all(monetA1, monetA3)`; options Solid / Monet / Gradient with their controls (colour rows → `ColourPicker`; Monet source wallpaper/accent; gradient from/to/swap/direction); Opacity `slider(0, 100)`; AOD colour options.
  - **Font:** weight `slider(100, 900)` stepping 100; font list (default, bundled, imported, phone) with samples; "Import font…" (Task 11).
  - **Effects:** animation options None / Slide / Fade / Roll / Blur (Blur writes `PREVIEW_SHIFT` 1 then 0 after 1200 ms); Gap `slider(0, 48)`.
  - **Date:** Show switch row; format options (`""`, `EEEE d MMMM`, `d MMM`, `EEE d`, `dd/MM`, `EEEE`) + Custom pattern dialog validated with `ClockPattern.isValid`; Caps switch row; font Stock/Clock; size `slider(80, 160)`; colour Stock/Clock/Custom.
- [ ] **Step 2:** Device: each section visible and scrolls; a preset recolours the preview clock live; Blur ticks; date pattern updates the preview date; Done → lock screen matches in every mode; restore the user's values.
- [ ] **Step 3:** Run tests; commit `feat: custom clock settings in Nothing's clock sheet`.

### Task 9: The mode's box in Nothing's editor

**Files:**
- Create: `hook/stock/EditorBox.kt`

**Interfaces:**
- Consumes: `StockEditor.expand`, the staged face, Nothing's `ClockHostEditPreview` (border height `I()`), `ClockHostEditBorderView.d(int)`, the widget `CellLayout`, its empty view and `accessibility_layout`, `com.android.launcher3.f` (DeviceProfile), `ClockBox.bottom(mode, …)` at the preview's scale.
- Produces: `object EditorBox { fun frame(): Frame? /* current mode's box in the preview's coordinates */; fun animate(mode: Mode) }`.

- [ ] **Step 1:** When the staged mode changes (and on attach): animate the clock border to the mode's box and, for STATIC/DYNAMIC, the widget box's alpha/visibility to 0 (and back), 400 ms, `PathInterpolator(0.4f, 0f, 0f, 1f)`; widget box not tappable while expanded.
- [ ] **Step 2:** The preview clock is laid out with `ClockBox.frame(EditorBox.frame(), ClockBox.read(draft.all, mode))`.
- [ ] **Step 3:** Device: switching small/static/dynamic animates the boxes like Nothing's widget expand; the clock sits at that mode's layout; a stock face restores Nothing's boxes exactly.
- [ ] **Step 4:** Commit `feat: the custom clock's box in Nothing's editor`.

### Task 10: Drag and resize inside the mode's box

**Files:**
- Create: `hook/stock/BoxGestures.kt`
- Test: `ClockBoxTest` (add `edgeKeepsInsideBox`)

**Interfaces:**
- Consumes: `EditorBox.frame()`, `ClockBox.Layout/frame/valid`, `EditorGeometry.rubber/edge/snap`, `DepthMask` (subject top in the editor: Nothing's `wallpaper_depth_image`), `DepthWarp.clearance`.
- Produces: touch handling on `ClockHostEditPreview` while the custom clock is staged; writes `clock_dx/dy/scale/width@<mode>` to the draft.

- [ ] **Step 1: Failing test** — `@Test fun edgeKeepsInsideBox()`: from `Layout()` towards `Layout(dy = 0.4f)` with `scale = 1` the `EditorGeometry.edge` result has `dy == 0f` (± 0.01) under `ClockBox.valid` with `clearance = { 1f }`.
- [ ] **Step 2:** Implement: tap still opens Nothing's sheet; a drag moves; a touch within 28dp of a corner resizes (width about the centre, height from the opposite edge, a top corner moves the top); per gesture: wanted → per-axis `edge` against `ClockBox.valid` → shown = good + `rubber` (120 dp offsets, 0.3 scale/width); release → 280 ms `DecelerateInterpolator(1.5f)` back to good; dashed box outline while dragging; corner handles in `systemGestureExclusionRects`; an already invalid start isn't enforced until valid.
- [ ] **Step 3:** Tests pass; device: in each mode drag and resize stay inside that box, overshoot springs back, Depth subject rule holds, each mode keeps its own layout; Done → lock screen matches.
- [ ] **Step 4:** Commit `feat: drag and resize the custom clock inside its box`.

### Task 11: Warp in the Effect popup; font import

**Files:**
- Create: `hook/stock/EffectWarp.kt`, `app/src/main/java/dev/ntweaks/ui/FontImportActivity.kt`
- Modify: `AndroidManifest.xml` (exported, translucent `FontImportActivity`), `ui/FontImport.kt`
- Test: `ClockSettingsTest` add `warpOnlyWithDepthAndCustomClock`

**Interfaces:**
- Produces: `fun ClockSettings.warpEnabled(custom: Boolean, depthOn: Boolean): Boolean = custom && depthOn`; `FontImportActivity` — opens `ACTION_OPEN_DOCUMENT` (fonts), `FontImport.import(...)`, returns `RESULT_OK` with extra `"font"` = `FontSpec.encode()`, finishes.

- [ ] **Step 1: Failing test** `warpOnlyWithDepthAndCustomClock` (true only for `(true, true)`).
- [ ] **Step 2:** `EffectWarp`: after `C0773e.c()`, append a "Warp digits" item (Nothing's `item_popup_effect_menu` row; tick = `clock_warp`), enabled per `warpEnabled(custom clock staged, depth item selected)`; intercept its click before `LSF.Y3` and toggle `clock_warp` in the draft, keeping the popup open.
- [ ] **Step 3:** "Import font…" in Task 8's font list starts `FontImportActivity` for result; on result, write `clock_font` and rebuild the list.
- [ ] **Step 4:** Device: Warp row shows under Depth/No Effect, toggles the preview warp, disabled with No Effect; importing a .ttf selects it and the lock screen uses it after Done.
- [ ] **Step 5:** Run tests; commit `feat: warp in the Effect popup; font import from Nothing's editor`.

### Task 12: Device acceptance

- [ ] Snapshot `settings get secure` for `goodnoth_expand_clock`, `goodnoth_clock`, `lock_screen_custom_clock_face`, `lock_screen_expand_widget_enable`, `clock_text_size` and the remote prefs first.
- [ ] Run every spec "Device acceptance" line; no crash/ANR in `logcat` for SystemUI and `com.nothing.wallpaper`.
- [ ] Restore the user's settings exactly (compare with the snapshot); stop frida-server if anything started it; remove `ntweaks_adb_keeper` only when the user says the work is done.
- [ ] Ledger the results; commit any fixes.
