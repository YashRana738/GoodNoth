# GoodNoth custom clock in Nothing's lock screen editor

Date: 2026-10-28. Replaces the GoodNoth full-screen editor (`2026-10-27-goodnoth-ios-editor-design.md`).

## Goal

The user customises the lock screen clock inside Nothing's own editor (`com.nothing.wallpaper`,
`LockScreenPreviewActivity`), in Nothing's design language, instead of a separate GoodNoth screen. Nothing's
stock behaviour is untouched unless the user turns on **Expand clock area**.

## What the user asked for

- An **Expand clock area** switch in the Clock face sheet (not the Widgets sheet), mirroring Nothing's
  "Expand widget area".
- On: the clock box grows, the widget area collapses, the clock becomes **one custom clock** the user can
  customise, Nothing's clock styles are hidden and the sheet shows the custom clock's settings.
- Off: stock, exactly as Nothing ships it.
- A **Warp** option under the floating Effect button.
- Manual drag and resize, **only inside the box**, with the same percentage rules as before.
- Follow Nothing's design language (their sheet rows, headers, option buttons), not Material.
- Drop: the GoodNoth editor, Glass colour mode, and every other custom face ("hidden clocks").

## Settings

Stored where Nothing stores its editor settings: `Settings.Secure`, written by the wallpaper app on **Done**
(staged until then; Cancel discards), read by SystemUI through a ContentObserver.

| Key | Value |
|---|---|
| `goodnoth_expand_clock` | `0` / `1` |
| `goodnoth_clock` | JSON: the custom clock's settings (below) |
| `goodnoth_stock_face` | the `lock_screen_custom_clock_face` JSON in use before expand was turned on |

`goodnoth_clock` fields, all optional (missing or invalid = default):

| Field | Default | Range / values |
|---|---|---|
| `colorMode` | `default` | `default`, `custom`, `monet`, `gradient` |
| `color`, `color2` | white, `#7C4DFF` | ARGB ints |
| `monetSource`, `monetSeed` | `wallpaper` | `wallpaper` / `accent` + ARGB |
| `gradientDir` | `vertical` | `vertical`, `horizontal`, `diagonal` |
| `alpha` | 100 | 0..100 |
| `aodColor` | `white` | as today |
| `font`, `weight` | default font, 600 | FontSpec string, 100..900 |
| `anim` | `slide` | `none`, `slide`, `fade`, `roll`, `blur` |
| `warp` | true | boolean |
| `gap` | 0 | 0..48 dp |
| `scale`, `width`, `dx`, `dy` | 1, 1, 0, 0 | the clock's size and offset inside the box (see Box rules) |
| `date` | stock | `show`, `pattern`, `caps`, `font`, `size`, `colorMode`, `color` as today |

The first implementation step verifies the wallpaper app can write new Secure keys (it already writes
`lock_screen_expand_widget_enable`). Fallback if it can't: keep the JSON in the `metadata` field of
`lock_screen_custom_clock_face`, which Nothing's code already round-trips.

**Migration:** once, the GoodNoth app copies the current lock screen values from its remote prefs (clock colour
keys, font, weight, alpha, AOD colour, animation, warp, gap, date keys) into `goodnoth_clock` via root
`settings put secure`. Glass colour mode migrates to `default`. Status bar settings stay in the remote prefs.

## One custom clock

The custom clock is today's Depth clock (font digits with warp). Its face id stays `NTWEAKS_DEPTH`; every other
NTweaks face and renderer is deleted. It never appears in Nothing's Clock Style list.

- Expand **on** (on Done): save the current `lock_screen_custom_clock_face` to `goodnoth_stock_face`, then select
  `NTWEAKS_DEPTH`.
- Expand **off**: restore `goodnoth_stock_face` (or Nothing's default face if empty).
- Expand clock and Nothing's Expand widget area are mutually exclusive: turning one on turns the other off.

## Nothing's editor (hooks in `com.nothing.wallpaper`)

Hook points from the decompiled app (names as jadx shows them; resolve by structure where obfuscated):

- **Clock face sheet:** `ClockPickerBottomSheet` / `ClockPickerPage` (`layout/clock_picker_page.xml`). Add the
  Expand clock area row at the top, built like `layout/widget_list_head.xml` (56dp card, radius 16,
  `material_color_on_primary`, title `ntRobotoMediumTextAppearance.Primary`, `NtSwitch`, tips text below).
  - Off: the page is untouched.
  - On: hide `clock_style_text`, `clockListView`, size, alignment and `unlock_animation`; show a scrolling
    container of our sections, using `NTClockEditTextStyle` headers and `bg_clock_edit_settings_item` option
    buttons:
    - **Colour:** preset circles; Custom (Solid / Monet / Gradient) with its controls; Opacity; AOD colour.
    - **Font:** weight; font list; "Import font…".
    - **Effects:** digit animation (Blur plays a preview tick); gap.
    - **Date:** show, format (presets + custom pattern), caps, font, size, colour.
- **Boxes:** with expand on, hide the widget `CellLayout`, its empty view and `accessibility_layout`; grow the
  clock border (`ClockHostEditBorderView`, height from `ClockHostEditPreview.I()`) down by the stock clock and widget area (333dp).
  Animate with Nothing's widget-expand motion (400 ms, `PathInterpolator(0.4, 0, 0, 1)`). Clock taps open the
  Clock face sheet as usual.
- **Drag and resize (expand on only):** on the clock in `ClockHostEditPreview`:
  - drag moves; any corner resizes, width about the centre and height from the opposite edge;
  - past a limit the clock follows with a rubber band and springs back on release;
  - corner handles are excluded from the system back gesture.
- **Effect popup:** append a "Warp digits" row to `C0773e.c()`'s list (own on/off state, independent of the
  Depth / No Effect radio); handle its click before `LSF.Y3`, which ignores unknown types. Enabled only while
  Depth (Beta) is on and expand clock is on.
- **Saving:** stage our values with Nothing's (their `select_*` SavedState keys pattern); write the Secure keys in
  the Done path (`I7/b.d()` / `J7.i.C0()` area); Cancel (`J7.i.z0()`) drops them.
- **Font import:** "Import font…" starts a small transparent GoodNoth activity that opens the system document
  picker, copies the font into the module's remote files (as `FontImport` does today), and finishes.

## Box rules

The box runs from under the date row down by the area Nothing's clock and widgets take in stock (333dp on the Phone 2: default face slot 145dp + widgets 187dp; the same for the Big and small clock sizes). A layout is valid when:

- `scale` 0.5..3 and `width` 0.3..1;
- the clock's rect stays inside the box, with its centre in the box's middle half horizontally;
- Depth subject rule: the subject's highest point inside the clock's columns is at least 50% down the clock
  (`DepthWarp.clearance(...) >= MIN_FRACTION`, `MIN_FRACTION = 0.5`); digits never warp below half height.

If the saved layout is already invalid (wallpaper changed), the gesture isn't fought until it's valid again.

## SystemUI

- Read `goodnoth_expand_clock` and `goodnoth_clock` (ContentObserver; redraw on change) instead of the clock keys
  in remote prefs.
- Expand on: hide Nothing's widget area (existing widget-area hook, driven by the switch); measure and place the
  custom clock to fill the box at the saved `scale` / `width` / `dx` / `dy` (both `lockscreen_clock_view` slots);
  warp as today.
- **Notifications:** the keyguard notification stack starts at or below the box bottom. Find where SystemUI sets
  the stack's top on the keyguard and take the max with the box bottom; verify with uiautomator bounds.
- Expand off: no GoodNoth layout or styling on Nothing's faces. The per-face size/position code is removed.
- Kept, reading the new source: colour modes (no Glass), digit animations including Blur, AOD colour, the date
  hooks.

## Removed

- `editor/` (LockEditorActivity, PreviewView, EditorSheet, DraftPrefs, GlassFrame, MiniClock, ClockHost bridge),
  `EditorBridge`, the in-app preview parts of `DepthMask`.
- Glass: `GlassSource`, `GlassMath`, glass ink, the glass preset.
- Every NTweaks face except Depth, with their renderers and `FaceList` entries.
- Per-face layout keys (`clock_scale@…`, `clock_dx@…`, `clock_dy@…`, `clock_width@…`) and the size/position
  hooks for Nothing's faces.
- The GoodNoth app's "Customise" card opens Nothing's `LockScreenPreviewActivity` instead.

## Testing

- JVM unit tests: `goodnoth_clock` parse/serialise (defaults, garbage, round trip); migration from the remote
  prefs map; box validity (stock area, size limits, subject rule); rubber band; stock-face save/restore.
- Device acceptance (Phone 2, NOS 4.1):
  - expand on/off, including restoring the stock face; Done and Cancel;
  - every custom setting on the real lock screen; drag and resize inside the box with spring-back;
  - Warp in the Effect popup; notifications below the box;
  - expand clock and expand widgets switching each other off;
  - no crash or ANR in SystemUI or the wallpaper app.
- Restore the user's settings after testing; lock screen screenshots cropped to the clock area.
