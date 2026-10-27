# NTweaks — Lock Screen Editor Design

Date: 2026-10-27
Status: draft, awaiting review
Depends on: Phase 1 clock faces (`2026-10-27-ntweaks-clock-faces-design.md`)

## Goal

Move clock editing out of Nothing's Wallpaper app and into NTweaks, as a hands-on lock screen editor like
Samsung's One UI lock screen editor, styled like Nothing OS, and make the Depth (warp) clock look and behave like
One UI 9's adaptive clock:

1. An editor that draws the user's lock screen (wallpaper, real clock, subject cut-out) and lets them **drag the
   clock to move it and pinch or pull its handles to resize it**, plus pick face, font, colour and style.
2. Size and position work for every face; font, weight, warp and gap for NTweaks faces.
3. Big clocks hide Nothing's lock screen widgets area.
4. Depth uses a One UI–like font and can sit right against the subject.
5. NTweaks faces animate the digits that change.
6. On AOD, Depth becomes a plain tall clock (no warp); on wake it morphs back into the warp, smoothly, frame by
   frame at the display rate (60–120 fps).
7. Fix the current AOD glitch: digits go short on AOD and stay short until a later redraw.

## Decisions (made by the user)

- The editor covers **all faces**, each shown as the real clock.
- The preview is **drawn by NTweaks** and is interactive (drag, resize), Samsung style. Not SystemUI's
  embedded live surface.
- Fonts: **bundled + import**. Bundled OFL fonts: Inter Tight (default), Outfit, Manrope. Phone fonts from
  `/system/fonts` are listed too (Roboto Flex has a condensed preset). "Import font…" takes any .ttf/.otf.
- Clock **size + position**, set by direct manipulation.
- Digit-change animations for NTweaks faces.
- UI style follows Nothing OS: black/white surface, Ndot-57 headings, monochrome controls, red `#D71921` for the
  selected item, rounded cards, dotted dividers.

## Editor screen (app)

Opened as **Lock screen** from NTweaks' main settings; it replaces the "Choose face" list (`FaceListFragment`).

```
┌──────────────────────────────┐
│ Cancel     LOCK SCREEN   Done│  Ndot heading
│ ┌──────────────────────────┐ │
│ │ ┌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌┐  │ │  tap the clock: selection box,
│ │ ◻   1 2 : 0 0           ◻ │ │  drag inside to move,
│ │ └╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌╌┘  │ │  drag a corner ◻ or pinch to resize
│ │         ⌒ subject ⌒      │ │  wallpaper + subject, full-screen scale
│ │                          │ │
│ └──────────────────────────┘ │
│  ◀ [Depth][Dot][NSeg][…] ▶   │  face carousel, real mini clocks
│  FACE  FONT  COLOUR  STYLE   │  FONT/STYLE only for NTweaks faces
│  …controls for the tab…      │
└──────────────────────────────┘
```

### Interaction (Samsung style)

- **Tap the clock** → a dashed selection box with four corner handles; tap outside to deselect.
- **Drag inside the box** → moves the clock (x and y). It stays inside the allowed area: below the status bar,
  above the shortcuts/indication area, inside the screen sides.
- **Drag a corner handle, or pinch with two fingers** → resizes, keeping proportions, from 0.5× to 3× Nothing's
  default size (Depth: up to 60% of screen height).
- **Snap guides:** a vertical centre line and the default position; within 8 dp the clock snaps, the guide
  shows, and the phone ticks (`HapticFeedbackConstants.CLOCK_TICK`).
- **Double-tap the box** → reset size and position.
- **Cancel** discards; **Done** writes everything (face, size, position, font, colour, style) and applies the
  face. Until Done, nothing on the real lock screen changes.
- When the clock grows into the widgets area and `hide_widgets` is `auto`, the editor shows a small "Widgets
  hidden" hint where the widgets were.

### Tabs

- **FACE:** carousel of every face ID from today's list, each a real mini clock; current selection outlined
  red; the applied face marked.
- **FONT** (NTweaks faces): one row per font, each sample drawn in that font; weight slider; last row
  "Import font…" (Storage Access Framework `OpenDocument`, `font/*` plus `application/octet-stream`).
- **COLOUR:** today's colour mode, colour dialog, transparency, AOD colour.
- **STYLE:** Warp around subject, Gap to subject (Depth), Digit animation (NTweaks faces), Hide widgets area
  (Auto / On / Off).

### How the preview is drawn

The preview is a full-screen-sized layout (the device's real width × height) scaled down to fit, so
positions and sizes map 1:1 to the lock screen. Layers, bottom to top, as on the real lock screen:

1. The lock wallpaper, center-cropped as Android does.
2. The clock view.
3. Nothing's subject cut-out at its real screen offset, only when `depth_effect_state` is 1.

The wallpaper and cut-out come from the first existing of `/data/system/users/0/wallpaper_lock_orig`,
`wallpaper_lock`, `wallpaper_orig`, `wallpaper`, and `/data/system/users/0/depth_effect_wallpaper`, copied into the
app cache via `Root` when the editor opens and on "Refresh wallpaper". The cut-out's offset is computed from its
size and the screen size (this device: 1188×2654 at 54,121), not hard-coded.

**Real clocks in the app.** Nothing's clock code is loaded into NTweaks from SystemUI:
`createPackageContext("com.android.systemui", CONTEXT_INCLUDE_CODE or CONTEXT_IGNORE_SECURITY)`, then
`NTClockProvider(context, LayoutInflater, resources, false, vibrator).createClock(ClockSettings(id, …))` and
its large clock view. `dev.ntweaks` is added to the module's `scope.list`, and in its own process the module
installs the existing clock hooks (`ClockEnvLocator.systemUi(loadedClassLoader)`), so unlocked faces,
colours and NTweaks faces render in the editor exactly as on the lock screen. The editor ticks the clock every
minute and pushes the editor's unsaved settings to the hooks through an in-process override (not the remote
prefs), so Cancel leaves the lock screen untouched. Depth's subject lookup in the editor reads the copied
cut-out with the preview's own geometry.

**Feasibility probe first:** the plan's first task proves NTweaks can create and draw an `NTClockProvider`
clock in its own process (class loading, hidden-API access, resources). If it can't, the fallback is: NTweaks
faces drawn with their renderers, Nothing's faces as name cards in Ndot, and the spec is revised.

## Settings (remote prefs, group `settings`)

| Key | Type | Default | Applies to |
|---|---|---|---|
| `clock_scale` | Float, 0.5–3.0 (× Nothing's default size) | 1.0; Depth 2.2 | all faces |
| `clock_dx` | Float, fraction of screen width, −0.5…0.5 | 0 | all faces |
| `clock_dy` | Float, fraction of screen height, −0.5…0.5 | 0 | all faces |
| `clock_font` | String: `bundled:<name>`, `system:<file>`, `file:<name>` | `bundled:InterTight` | NTweaks faces |
| `clock_weight` | Int, 100–900 | 600 | NTweaks faces (replaces `depth_weight`) |
| `clock_warp` | Boolean | true | Depth |
| `clock_gap` | Int, dp, 0–48 | 0 | Depth |
| `clock_anim` | String: `none`/`slide`/`fade`/`roll` | `slide` | NTweaks faces |
| `hide_widgets` | String: `auto`/`on`/`off` | `auto` | all |

Fractions keep positions density-independent. `auto` hides the widgets area when the clock's bottom edge
(after scale and offset) reaches the widgets area's top, and always for Depth. Unknown or out-of-range values
fall back to the default.

## Fonts

- **Bundled** fonts live in the app's `assets/fonts/`. In SystemUI they load via
  `context.createPackageContext("dev.ntweaks", 0).assets` and `Typeface.Builder(AssetManager, path)`.
- **Imported** fonts are copied into the module's remote files (`XposedService` remote files, name
  `font_<sanitised name>`); SystemUI opens them with `XposedInterface.openRemoteFile(name)` and
  `Typeface.Builder(FileDescriptor)`. Confirmed present in libxposed API 102.
- **Phone** fonts load from `/system/fonts/<file>`.
- Variable fonts get `'wght' <clock_weight>`; static fonts ignore weight.
- A font that fails to load falls back to the default bundled font and logs once.
- Typefaces are cached by (font, weight); nothing is loaded inside `onDraw` except on a cache miss.

## SystemUI hooks

### Size and position (all faces)

- NTweaks faces: `onMeasure` uses `clock_scale` × Nothing's default clock height, so text stays crisp.
- Nothing faces: `scaleX`/`scaleY` = `clock_scale` with the pivot at top-centre; the clock's parent gets
  `clipChildren = false` so the scaled clock isn't cut off.
- All faces: `translationX/Y` = `clock_dx/dy` × screen size. Applied on the lock screen and on AOD (Nothing's
  burn-in shift still adds on top).

### Depth renderer

- Built from a `ClockStyle` (font, weight, warp, gap, animation) instead of the hard-coded Roboto Flex.
- Format stays `HH:mm` with leading zeros (`DepthWarp.timeText`).
- **Super close:** gap defaults to 0; minimum digit height drops from 30% to 15% of the clock height; side
  padding comes from the font's own spacing instead of a fixed 10%; subject sampling uses a 2 px grid and alpha
  > 64 (was 4 px and > 128), so digits stop at the outline.

### Digit animations (NTweaks faces)

- When the minute changes, only the digits that differ animate, over 450 ms with a decelerate curve, driven by
  a `ValueAnimator` (Choreographer frames, so 60/90/120 fps as the display runs):
  - `slide`: old digit slides up and out, new one slides up and in, clipped to its slot.
  - `fade`: crossfade.
  - `roll`: odometer-style vertical roll through the in-between value.
- Depth: a changed digit also animates its warp height from the old to the new value.
- No animation while dozing (AOD draws rarely to save power), or when `clock_anim` is `none`.
- Nothing's faces draw themselves and don't animate; a crossfade for them is out of scope.

### AOD morph (new) and the AOD glitch

- Hook `NTClockView.onDozeAmountChanged(linear, eased)`; store `eased` per view (0 = awake, 1 = AOD) and
  `invalidate()`. Nothing calls it every frame of its doze animation (`NTClockFaceController`), so the morph
  runs at the display's refresh rate.
- Each digit's drawn height = `lerp(warpHeight[i], fullHeight, eased)`. Fully on AOD every digit is
  `fullHeight`: a plain tall clock. When `clock_warp` is off, `warpHeight[i] = fullHeight` always.
- **Warp heights are computed off the draw path** and cached: recomputed only when the minute changes, the
  clock's screen position settles, the depth layer's bitmap / matrix / screen position changes, or a style pref
  changes. `onDraw` only lerps cached heights and draws 4 scaled glyphs plus the colon; no subject sampling, no
  allocation per frame.
- **Glitch root cause** (for the implementation to confirm with a test): today the subject is sampled on draw
  even on AOD and mid-animation, when Nothing's depth layer is hidden or moving, and the result is only
  refreshed when the *clock* moves, not when the *depth layer* does. The rule above (sample only while awake and
  settled, and re-sample when the depth layer changes) fixes it. While dozing, the cached warp heights are kept
  but not used.
- The 150 ms re-invalidate loop (`lastDepthLoc`) is removed.

### Widgets area (new feature `widget_area`)

After `NTWidgetContainerSection.bindData(ConstraintLayout)`, find `nt_widget_host_view_container` and set it
`GONE` when `hide_widgets` resolves to on, `VISIBLE` otherwise. Re-evaluated when `hide_widgets`, size,
position or the face changes. If the class or view id is missing, the feature reports missing in Feature status,
like the existing features.

## Error handling

- Missing font → default font, one log line.
- No depth image (feature off or no subject) → unwarped clock, in the editor and on the lock screen.
- Wallpaper copy fails in the app → preview shows a neutral background and a "Refresh wallpaper" row with the
  error.
- A Nothing face fails to load in the app → its card shows the face name in Ndot; the rest of the editor works.
- Renderer exception → falls back to Nothing's drawing for that frame (as today), logs once.

## Testing

JVM unit tests:
- `ClockStyle` from prefs: defaults, each key, out-of-range and garbage values fall back.
- Font spec parser: `bundled:`, `system:`, `file:`, unknown prefix → default.
- `DepthWarp`: gap 0 lets the digit reach the subject; minimum height 15%; `morphHeight(warp, full, eased)` at
  0, 0.5, 1.
- Editor geometry: drag clamps to the allowed area; resize clamps to 0.5–3×; snap within 8 dp; screen ↔ preview
  coordinate mapping round-trips.
- Changed-digit detection (12:09 → 12:10 animates two digits, 12:59 → 13:00 three).
- "Big clock" rule for `hide_widgets = auto`.
- Warp-cache invalidation rule: what changes trigger a recompute and what doesn't (doze amount alone does not).

On-device checks (the user unlocks the phone; notifications are not captured):
1. The editor shows the hat wallpaper with the real applied clock and the subject on top.
2. Dragging and pinching move and resize the clock smoothly; snap guides tick; double-tap resets.
3. Done → the lock screen matches the editor's layout; Cancel → nothing changes.
4. A Nothing face (NSEGMENTS) shows in the editor and moves/resizes on the lock screen.
5. Gap 0: Depth digits touch the subject.
6. An imported TTF shows up on the lock screen.
7. A minute change animates only the changed digits (slide, fade, roll).
8. Screen off → AOD shows a plain tall clock; wake → morphs back to warp with no short-digit frame; repeat 5×.
   `dumpsys gfxinfo com.android.systemui` shows no janky-frame spike during the morph.
9. Widgets area hidden with Depth or a big clock, back with a normal-size NSEGMENTS; `widget_area` in Feature
   status.

## Out of scope

- Embedding SystemUI's real keyguard surface in the editor.
- Font, weight and animations for Nothing's own faces.
- Moving other lock screen elements (shortcuts, smartspace, notifications).
- Editing AOD layout beyond the Depth morph.
