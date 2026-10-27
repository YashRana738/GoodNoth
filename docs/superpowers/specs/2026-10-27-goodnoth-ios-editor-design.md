# GoodNoth iOS-style lock screen editor — design

Replaces the current Material lock screen editor (`LockEditorActivity` + `EditorTabs`) with an iOS-style one, and adds
the clock features asked for alongside it. Opened from GoodNoth's Customise button. Nothing's long-press editor stays as
it is (redirecting it is later work; findings in `docs/research/2026-10-27-nos-lockscreen-editor.md`).

Out of scope here: GoodNoth's own lock screen widgets, glass on home screen widgets, the long-press redirect.

## What the user gets

1. **Full-screen preview.** Wallpaper, subject cut-out (when Depth is on), the real clock, the date line, the widgets
   area and the two shortcut circles, laid out like the lock screen. **Cancel** and **Done** are frosted pills at the top.
2. **Faces by swiping.** Swiping left/right anywhere outside the clock moves to the previous/next face (order of
   `FaceList.NAMES`), with page dots under the clock and the face name shown briefly. Drag and pinch on the clock move and
   resize it as today.
3. **Tap the clock** → a floating frosted capsule under it: **Font · Colour · Style**. Each opens a frosted half-sheet
   (blurred window behind, grabber, rounded top); the preview stays visible above and updates live.
   - **Font:** weight slider; font list with a `12:45` sample per row; "Import font…". Hidden for Dot.
   - **Colour:** presets first, as a grid of round swatches (one tap applies; the selected one has a ring):
     - **Default** (Nothing's white/black), **Monet** (wallpaper colour), **Glass**;
     - 8 solid colours: white, red `#FF3B30`, orange `#FF9500`, yellow `#FFCC00`, green `#34C759`, teal `#30B0C7`,
       blue `#007AFF`, purple `#AF52DE`;
     - 6 gradients (top→bottom): Sunset `#FF5F6D→#FFC371`, Ocean `#00C6FF→#0072FF`, Aurora `#43E97B→#38F9D7`,
       Candy `#F857A6→#FF5858`, Violet `#A18CD1→#FBC2EB`, Monet (wallpaper accent1 → accent3).
     - Then transparency slider and AOD **White / Same colour**.
     - Last, a **Custom…** button opening the advanced colour sheet: segmented **Solid · Monet · Gradient · Glass**,
       then per mode: Solid → hue/saturation/brightness sliders and hex field (the existing colour dialog's controls,
       inline); Monet → **Wallpaper colour** / **Accent** with a seed picker; Gradient → two colour rows (each opens
       the same picker), **Vertical / Horizontal**, **Swap**, and "Use Monet colours"; Glass → no options. A swatch of
       the result sits at the top. Changes apply live; the sheet's back returns to the presets.
   - **Style:** Warp switch and Gap slider (Depth only); digit animation **None · Slide · Fade · Roll · Blur**
     (GoodNoth faces only). Picking an animation plays it once in the preview: the minute ticks up, then back.
   - **Date** (tapping the date line above the clock opens this sheet directly):
     - **Show date** switch.
     - **Format** presets, each row showing today's date in it: `EEE, d MMM` (stock, "Tue, 27 Oct"),
       `EEEE d MMMM` ("Tuesday 27 October"), `d MMM` ("27 Oct"), `EEE d` ("Tue 27"), `dd/MM` ("27/10"),
       `EEEE` ("Tuesday"); then **Custom…** (a pattern field validated like the status bar clock pattern).
     - **All caps** switch.
     - **Font:** Stock / Same as clock; **Size** slider 80–160 %.
     - **Colour:** Stock / Same as clock / Custom (the colour picker).
4. **Widgets area** under the clock. Shows Nothing's stock lock widgets as frosted placeholder tiles at their grid
   positions, or "+ Widgets" when there are none. Tapping it opens a sheet: **Show widgets** (Auto / On / Off = the
   existing `hide_widgets`) and **Edit Nothing widgets…** (opens Nothing's editor, where stock widgets are added and
   arranged; the tiles refresh on return).
5. **Bottom row:** left and right **shortcut** circles showing the current shortcut's icon; tapping one opens a sheet
   listing SystemUI's shortcuts (Camera, Torch, Glyph torch, Do Not Disturb, Mute, QR code scanner, Video camera, …)
   plus **None**; disabled ones are greyed with Nothing's explanation. Between them: **Wallpaper** (photo picker →
   Nothing's crop/set screen → the preview reloads) and **Depth** on/off (disabled with a hint when there is no subject
   cut-out).
6. **Done** applies everything: clock prefs, face, shortcuts, Depth. **Cancel**/back applies nothing. Wallpaper changes
   are the exception: Nothing's screen sets them immediately.

## Look

iOS, not Material: true-black-on-wallpaper; frosted surfaces (`#1C1C1E` at ~70 % over 40 dp window blur, 1 px
`#FFFFFF1A` edge); white SF-like system text (Nothing's default sans), 17 sp body, 13 sp footnotes; grouped inset rows
(12 dp radius, 0.5 dp separators); segmented controls (8 dp radius, sliding white-alpha thumb); switches green `#34C759`;
sliders thin white track. 28 dp sheet top corners. The home screen keeps its Material 3 design.

## Clock features

### Colour modes (`clock_color_mode`: default | custom | monet | gradient | glass)

A face draws with an **ink**: a colour, optionally a shader.
- **monet:** `clock_monet_source` = `wallpaper` (today's behaviour: system accent1 200 on dark regions, 600 on light)
  or `accent`: the same tones (HCT tone 80 / 40) generated from `clock_monet_seed`.
- **gradient:** `LinearGradient` from `clock_color` to `clock_color2` across the clock view, top→bottom or
  left→right (`clock_gradient_dir`: vertical | horizontal). "Use Monet colours" writes accent1 and accent3 (tone 80 dark /
  40 light) as the two colours.
- **glass:** digits filled with a blurred copy of the lock wallpaper as it sits behind them, a 22 % white tint, and a
  1 dp 45 %-white outline. The frame comes from GoodNoth: on Done (and after a wallpaper change in the editor) the app
  writes the lock frame it already builds for the preview, downscaled to 1/8, to the remote file `glass_frame.png`;
  the hook upsamples it with filtering and a 1/24 downscale blur. If the file is missing, glass draws as 35 % white.
  Limitation: a wallpaper changed outside the editor isn't picked up until the next Done.
- AOD: as today, `clock_color_aod` white or "same colour" (gradient/glass use their first colour / white on AOD).
- **Nothing's faces** can't take shaders (they draw bitmaps through colour filters): gradient uses `clock_color`, glass
  uses white at 35 %.
- Transparency (`clock_alpha`) multiplies every mode.

### Blur digit animation (`clock_anim` adds `blur`)

Over the 450 ms animation: first half, the old digit's blur radius grows 0 → 0.35 × digit height and its alpha falls
1 → 0; second half, the new digit does the reverse. Implemented with `BlurMaskFilter` (hardware-accelerated since
API 28). AOD and `none` skip it as today.

### Animation preview

The editor writes a transient `preview_shift_min` = 1 to the draft, then 0 after 1.2 s; the clock hook adds it to the
current time. Draft keys starting with `preview_` are never committed.

## Date line

SystemUI builds the lock screen date with `LockscreenSmartspaceController.buildAndConnectDateView` (view id
`date_smartspace_view`), separate from the clock face. A new SystemUI hook (feature `date`) finds the date
`TextView`(s) inside that view after it's built and re-applies the date prefs whenever the view sets its text, colour or
text size (the smartspace view refreshes them itself):
- text: `DateFormat.format(pattern, now)` (uppercased with All caps); stock pattern leaves Nothing's text untouched;
- typeface: the clock's (`FontLoader`, clock weight) when Font = Same as clock;
- size: Nothing's size × `date_size` / 100;
- colour: the clock's resolved solid colour (gradient/glass → first colour / white), or `date_color`.
Hidden → `View.GONE` on the date view. The exact child view holding the text is confirmed on the device first (the
plugin providing the view isn't in the decompiled sources); if it can't be found, feature `date` reports unsupported.
The editor preview draws the date itself, above the clock, with the same prefs.

## Shortcuts

Draft keys `shortcut_start` / `shortcut_end` hold an affordance id or `none`; absent means unchanged. On Done the app
commits them like any pref; a new SystemUI hook (feature `shortcuts`) watches them and applies them in-process through
`content://com.android.systemui.customization/lockscreen_quickaffordance/selections` (insert `slot_id` +
`affordance_id`; `none` → delete with args `[slot]`), then removes the keys. The app lists slots, selections and
affordances with root `content query` (works today) and loads icons from SystemUI's resources via the package context it
already creates.

## Depth and wallpaper

- Depth on/off writes `settings put secure depth_effect_state 1|0` (root) on Done. Disabled without a cut-out file.
- Wallpaper: `PickVisualMedia` → `WallpaperManager.getCropAndSetWallpaperIntent(uri)` (with read grant) → on return,
  reload `WallpaperSource`, re-read Depth (setting a wallpaper resets it to 0), rewrite the glass frame if glass is on.

## Stock widget tiles

Read `settings get secure systemui_widget_infos` (JSON `[{id, cellX, cellY, spanX, spanY, …}]`). Grid: cell =
`(screenW − 2 × 48 px) / 4` (Nothing's `fix_widget_cell_size_padding`) → 246 px on this phone, 4 columns centred, top = bottom of the clock; at most 2
rows unless `lock_screen_expand_widget_enable` = 1. Malformed JSON → no tiles. "Edit Nothing widgets…" starts
`com.nothing.wallpaper/.picker.lockscreen.ui.LockScreenPreviewActivity` explicitly.

## Prefs added

| Key | Type / values | Default |
|---|---|---|
| `clock_color_mode` | + `gradient`, `glass` | `default` |
| `clock_monet_source` | `wallpaper` / `accent` | `wallpaper` |
| `clock_monet_seed` | ARGB Int | `0xFF4285F4` |
| `clock_color2` | ARGB Int | `0xFF7C4DFF` |
| `clock_gradient_dir` | `vertical` / `horizontal` | `vertical` |
| `clock_anim` | + `blur` | `slide` |
| `shortcut_start`, `shortcut_end` | affordance id / `none` | absent |
| `preview_shift_min` | Int, editor-only | 0 |
| `glass_version` | Long, set on Done when the glass frame is rewritten (hook reloads it) | 0 |
| `date_show` | Boolean | true |
| `date_pattern` | String, `""` = stock | `""` |
| `date_caps` | Boolean | false |
| `date_font` | `stock` / `clock` | `stock` |
| `date_size` | Int 80..160 (%) | 100 |
| `date_color_mode` | `stock` / `clock` / `custom` | `stock` |
| `date_color` | ARGB Int | white |

Unknown values fall back to defaults, as today.

## Errors

- No root / `su` fails: Done still saves prefs; a toast names what didn't apply (Depth, face).
- Shortcut provider call fails in SystemUI: logged, feature `shortcuts` reported unsupported in Feature status.
- Wallpaper intent unavailable: the button shows a toast.
- The preview loads as today (loading indicator, SystemUI clock load failure toast).

## Testing

Unit (JVM): new `ClockStyle`/colour prefs parsing; Monet seed tones; ink selection per mode and AOD; blur phases;
`preview_` keys not committed; widget-info JSON → tile rects; `content query` row parsing for affordances/selections.
Device: each colour mode on a GoodNoth face and a Nothing face, blur animation on the lock screen and in the preview,
shortcuts change on the lock screen, Depth toggles, wallpaper change reloads the preview, widget tiles match stock widgets,
Cancel leaves everything untouched.
