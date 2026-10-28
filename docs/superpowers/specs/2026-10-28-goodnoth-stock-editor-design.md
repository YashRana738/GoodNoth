# GoodNoth custom clock in Nothing's lock screen editor

Date: 2026-10-28. Replaces the GoodNoth full-screen editor (`2026-10-27-goodnoth-ios-editor-design.md`).

## Goal

The user customises the lock screen clock inside Nothing's own editor (`com.nothing.wallpaper`,
`LockScreenPreviewActivity`), in Nothing's design language, instead of a separate GoodNoth screen. Nothing's
stock behaviour is untouched unless the user turns on **Expand clock area**.

## What the user asked for

- The custom clock is the first face in Nothing's Clock Style list. Its tile has a **pencil** in the middle of the clock
  preview (Nothing has none; added by us). Tapping the tile selects the custom clock; tapping it again while it's
  selected opens the custom clock's options page in the Clock face sheet.
- The options page has an **Expand clock area** switch, mirroring Nothing's "Expand widget area": on, the widgets
  are hidden and the clock gets a bigger box. With it on the user picks a mode:
  - **Static:** the box is the area Nothing gives the clock and widgets in stock. It never changes.
  - **Dynamic:** the box reaches down to just above the fingerprint icon. When the notifications no longer fit below the clock, the
    clock collapses just enough to make room, and grows back as they're cleared. A notification that fits leaves
    it alone.
- Expand off: the custom clock sits in Nothing's normal clock slot (the **small** clock), widgets shown.
- All three (small, static, dynamic) are customisable. The look (colour, font, effects, date) is shared; size and
  position are kept per mode, each inside its own box.
- A **Warp** switch in the custom clock's Effects section.
- Moving between modes (in the editor, or on the lock screen after Done) animates the clock to the new box; it
  never jumps.
- Manual drag and resize in every mode, **only inside that mode's box**, with the same percentage rules as before.
- Follow Nothing's design language (their sheet rows, headers, option buttons), not Material.
- Drop: the GoodNoth editor, Glass colour mode, and every other custom face ("hidden clocks").

## Settings

Stored where Nothing stores its editor settings: `Settings.Secure`, written by the wallpaper app on **Done**
(staged until then; Cancel discards), read by SystemUI through a ContentObserver.

| Key | Value |
|---|---|
| `goodnoth_expand_clock` | `0` off, `1` static, `2` dynamic |
| `goodnoth_clock` | JSON: the custom clock's settings (below) |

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
| `scale`, `width`, `dx`, `dy` + `@small` / `@static` / `@dynamic` | 1, 1, 0, 0 | the clock's size and offset inside that mode's box (see Box rules) |
| `date` | stock | `show`, `pattern`, `caps`, `font`, `size`, `colorMode`, `color` as today |

The first implementation step verifies the wallpaper app can write new Secure keys (it already writes
`lock_screen_expand_widget_enable`). Fallback if it can't: keep the JSON in the `metadata` field of
`lock_screen_custom_clock_face`, which Nothing's code already round-trips.

**Reset:** once, the GoodNoth app writes `goodnoth_clock={}` and removes the old clock keys from its remote prefs
(the user chose a reset over migrating). Status bar settings stay in the remote prefs.

## One custom clock

The custom clock is today's Depth clock (font digits with warp). Its face id stays `NTWEAKS_DEPTH`; every other
NTweaks face and renderer is deleted. It is listed **first** in Nothing's Clock Style and selected like any face.

- GoodNoth's layout (box, widgets hidden, notifications below the clock) applies when `goodnoth_expand_clock` is
  not `0` **and** the face is `NTWEAKS_DEPTH`. Picking another face leaves the expand value saved but unused.
- Expand clock and Nothing's Expand widget area are mutually exclusive: turning one on turns the other off.

## Nothing's editor (hooks in `com.nothing.wallpaper`)

Hook points from the decompiled app (names as jadx shows them; resolve by structure where obfuscated):

- **Clock face sheet:** `ClockPickerBottomSheet` / `ClockPickerPage` (`layout/clock_picker_page.xml`).
  - The custom clock's tile in `ClockSnapshotListView` gets a pencil (the app's `ic_edit`) centred on the clock
    preview, re-applied on every bind since tiles are recycled. A tap on the tile while it's selected opens the
    options page (the first tap selects it as usual).
  - The options page covers the stock sections (`clock_style_text` … `clockAlign`, which go INVISIBLE so the
    sheet keeps its size): a back arrow and "Custom clock" title row, then the Expand clock area row built like
    `layout/widget_list_head.xml` (56dp card, radius 16, `material_color_on_primary`, title
    `ntRobotoMediumTextAppearance.Primary`, `NtSwitch`, tips "Turn on to expand the clock area and hide widgets."),
    then, while on, Static / Dynamic as two `bg_clock_edit_settings_item` option buttons, then a scrolling
    container of our sections, using `NTClockEditTextStyle` headers:
    - **Colour:** preset circles; Custom (Solid / Monet / Gradient) with its controls; Opacity; AOD colour.
    - **Font:** weight; font list; "Import font…".
    - **Effects:** digit animation (each choice plays a preview tick); gap; Warp.
    - **Date:** show, format (presets + custom pattern), caps, font, size, colour.
  - Back (arrow or system back) returns to the stock sections.
- **Boxes:** with expand on, hide the widget `CellLayout`, its empty view and `accessibility_layout`; grow the
  clock border (`ClockHostEditBorderView`, height from `ClockHostEditPreview.I()`) down by the stock clock and widget area (333dp).
  Animate with Nothing's widget-expand motion (400 ms, `PathInterpolator(0.4, 0, 0, 1)`). Clock taps open the
  Clock face sheet as usual.
- **Drag and resize (every mode, the current mode's layout):** on the clock in `ClockHostEditPreview`:
  - drag moves; any corner resizes, width about the centre and height from the opposite edge;
  - past a limit the clock follows with a rubber band and springs back on release;
  - corner handles are excluded from the system back gesture.
- **Saving:** stage our values with Nothing's (their `select_*` SavedState keys pattern); write the Secure keys in
  the Done path (`I7/b.d()` / `J7.i.C0()` area); Cancel (`J7.i.z0()`) drops them.
- **Font import:** "Import font…" starts a small transparent GoodNoth activity that opens the system document
  picker, copies the font into the module's remote files (as `FontImport` does today), and finishes.

## Box rules

The box runs from under the date row. Its bottom:

- **Small** (expand off): Nothing's stock clock slot, 145dp.
- **Static:** down by the area Nothing's clock and widgets take in stock (333dp on the Phone 2: default face slot
  145dp + widgets 187dp; the same for the Big and small clock sizes).
- **Dynamic:** down to 16dp above the fingerprint icon (`config_udfps_sensor_props` y − radius; 2093 on the
  Phone 2); half the screen height on phones without one.

A layout is valid when:

- `scale` 0.3..1 and `width` 0.3..1 (fractions of the box);
- the clock's rect stays inside the box, with its centre in the box's middle half horizontally;
- Depth subject rule: digits never warp shorter than half the small clock (`DepthWarp.minHeight`: 50% of the
  145dp slot), the same in every mode, so a bigger clock doesn't raise the limit.

If the saved layout is already invalid (wallpaper changed), the gesture isn't fought until it's valid again.

**Dynamic collapse:** with notifications of total height `n` and the stack's bottom limit `limit` (where SystemUI
stops the keyguard stack), the clock's bottom is `min(saved bottom, limit − n − 12dp)`, never above the clock's top
+ 145dp (Nothing's stock clock slot). Only the clock's height shrinks; its top and width stay. Past the
floor, notifications overflow as in stock.

## SystemUI

- Read `goodnoth_expand_clock` and `goodnoth_clock` (ContentObserver; redraw on change) instead of the clock keys
  in remote prefs.
- Custom clock selected: measure and place it in the current mode's box at that mode's saved `scale` / `width` /
  `dx` / `dy` (both `lockscreen_clock_view` slots); warp as today. Expand on also hides Nothing's widget area
  (existing widget-area hook).
- **Notifications:** the keyguard notification stack starts 12dp below the clock's bottom
  (`KeyguardRootViewModel.onNotificationContainerBoundsChanged`). Dynamic mode also reads the stack's content height
  to collapse the clock (Box rules).
- Nothing's own faces: no GoodNoth layout or styling. The per-face size/position code is removed.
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

- JVM unit tests: `goodnoth_clock` parse/serialise (defaults, garbage, round trip); the one-time reset; box bottoms (static, dynamic); dynamic collapse; box validity (size limits, subject rule); rubber band.
- Device acceptance (Phone 2, NOS 4.1):
  - pencil on the custom clock's tile; options page and back; expand off/static/dynamic; Done and Cancel;
  - dynamic: one notification that fits leaves the clock alone; more notifications collapse it to the floor;
  - every custom setting on the real lock screen; drag and resize in each mode's box with spring-back, each mode
    keeping its own layout;
  - Warp in the Effect popup; notifications below the box;
  - expand clock and expand widgets switching each other off;
  - no crash or ANR in SystemUI or the wallpaper app.
- Restore the user's settings after testing; lock screen screenshots cropped to the clock area.
