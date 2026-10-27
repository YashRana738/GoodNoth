# NTweaks — Lock Screen Editor Design

Date: 2026-10-27
Status: draft, awaiting review
Depends on: Phase 1 clock faces (`2026-10-27-ntweaks-clock-faces-design.md`)

## Goal

Move clock picking out of Nothing's Wallpaper app and into NTweaks, as a visual lock screen editor that looks
like Nothing OS, and make the Depth (warp) clock look and behave like One UI 9's adaptive clock:

1. A live preview of the user's own lock screen (wallpaper, subject cut-out, clock).
2. For NTweaks faces: size, position, font (bundled, phone, or imported), weight, warp on/off, gap to subject.
3. Big clocks hide Nothing's lock screen widgets area.
4. Depth uses a One UI–like font and can sit right against the subject.
5. On AOD, Depth becomes a plain tall clock (no warp); on wake it morphs back into the warp, smoothly, frame by
   frame at the display rate (60–120 fps).
6. Fix the current AOD glitch: digits go short on AOD and stay short until a later redraw.

## Decisions (made by the user)

- The editor covers **all faces**. Nothing's faces get name cards and the colour options; NTweaks faces get a
  live preview and every option.
- Fonts: **bundled + import**. Bundled OFL fonts: Inter Tight (default), Outfit, Manrope. Phone fonts from
  `/system/fonts` are listed too (Roboto Flex has a condensed preset). "Import font…" takes any .ttf/.otf.
- Height means **size + position**: two sliders.
- Preview approach **A**: NTweaks draws the preview itself with the same renderer code SystemUI runs. Embedding
  SystemUI's own keyguard preview (B) is a possible later upgrade.
- UI style follows Nothing OS: black/white surface, Ndot-57 headings, monochrome controls, red `#D71921` for the
  selected item, rounded cards, dotted dividers.

## Editor screen (app)

Opened as **Lock screen** from NTweaks' main settings; it replaces the "Choose face" list (`FaceListFragment`).

```
┌──────────────────────────────┐
│  LOCK SCREEN          [Apply]│
│   ┌──────────────────────┐   │
│   │  12:00  (preview)    │   │  wallpaper + subject + clock, phone-shaped
│   │      ⌒ subject ⌒     │   │
│   └──────────────────────┘   │
│  ◀ [Depth][Dot][NSeg][…] ▶   │  face carousel
│  ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─ ─   │
│  STYLE  SIZE  FONT  COLOUR   │  Nothing faces: COLOUR only
│  …controls for the tab…      │
└──────────────────────────────┘
```

- **Carousel:** every face ID from today's list. NTweaks faces show a live mini render; Nothing's faces show a
  name card in Ndot (Nothing's Wallpaper app has no per-face thumbnails, only `clock_default_thumbnail`). The
  applied face is marked.
- **Tapping a face** previews it. **Apply** writes `lock_screen_custom_clock_face` through `Root`, as today.
- **Sliders and switches** save immediately to remote prefs; the hooks redraw live. Only the face switch
  waits for Apply.
- **SIZE tab:** Size (% of screen height), Position (dp up/down), Hide widgets area (Auto / On / Off).
- **STYLE tab:** Warp around subject, Gap to subject, Weight.
- **FONT tab:** one row per font, each sample drawn in that font; last row "Import font…" (Storage Access
  Framework `OpenDocument`, `font/*` plus `application/octet-stream`).
- **COLOUR tab:** today's colour mode, colour dialog, transparency, AOD colour.

The preview needs the user's wallpaper and Nothing's subject cut-out. On opening the editor (and on "Refresh
wallpaper"), the app copies the first existing of `/data/system/users/0/wallpaper_lock_orig`, `wallpaper_lock`, `wallpaper_orig`, `wallpaper` and
`/data/system/users/0/depth_effect_wallpaper` into its cache via `Root`. The preview places the cut-out at the
same screen offset SystemUI uses (scaled to the preview), so the subject lookup in the preview reads the
bitmap directly.

## Settings (remote prefs, group `settings`)

| Key | Type | Default | Applies to |
|---|---|---|---|
| `clock_size` | Int, % of screen height, 10–60 | Depth 40, Dot Seconds 0 (= Nothing's height) | NTweaks faces |
| `clock_offset` | Int, dp, −200…200 | 0 | NTweaks faces |
| `clock_font` | String: `bundled:<name>`, `system:<file>`, `file:<name>` | `bundled:InterTight` | NTweaks faces |
| `clock_weight` | Int, 100–900 | 600 | Depth (replaces `depth_weight`) |
| `clock_warp` | Boolean | true | Depth |
| `clock_gap` | Int, dp, 0–48 | 0 | Depth |
| `hide_widgets` | String: `auto`/`on`/`off` | `auto` | all |

`auto` hides the widgets area when the applied face is Depth, or any NTweaks face with `clock_size` above
Nothing's default height. Unknown or out-of-range values fall back to the default.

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

### Depth renderer

- Built from a `ClockStyle` (font, weight, warp, gap) instead of the hard-coded Roboto Flex.
- Format stays `HH:mm` with leading zeros (`DepthWarp.timeText`).
- **Super close:** gap defaults to 0; minimum digit height drops from 30% to 15% of the clock height; side
  padding comes from the font's own spacing instead of a fixed 10%; subject sampling uses a 2 px grid and alpha
  > 64 (was 4 px and > 128), so digits stop at the outline.

### Size and position

`onMeasure` for NTweaks faces uses `clock_size` × screen height (Depth used ×1.8 before); `clock_offset` is
applied as `translationY` on the face view.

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
`GONE` when `hide_widgets` resolves to on, `VISIBLE` otherwise. Re-evaluated when `hide_widgets` changes or a
face is applied. If the class or view id is missing, the feature reports missing in Feature status, like the
existing features.

## Error handling

- Missing font → default font, one log line.
- No depth image (feature off or no subject) → unwarped clock, in the preview and on the lock screen.
- Wallpaper copy fails in the app → preview shows a neutral background and a "Refresh wallpaper" row with the
  error.
- Renderer exception → falls back to Nothing's drawing for that frame (as today), logs once.

## Testing

JVM unit tests:
- `ClockStyle` from prefs: defaults, each key, out-of-range and garbage values fall back.
- Font spec parser: `bundled:`, `system:`, `file:`, unknown prefix → default.
- `DepthWarp`: gap 0 lets the digit reach the subject; minimum height 15%; `morphHeight(warp, full, eased)` at
  0, 0.5, 1.
- "Big clock" rule for `hide_widgets = auto`.
- Warp-cache invalidation rule: what changes trigger a recompute and what doesn't (doze amount alone does not).

On-device checks (the user unlocks the phone; notifications are not captured):
1. The editor previews Depth over the hat wallpaper.
2. Size, position, gap, weight and font sliders move the preview live and the lock screen after.
3. Apply switches the face (Depth → NSEGMENTS → Depth).
4. Gap 0: digits touch the subject.
5. An imported TTF shows up on the lock screen.
6. Screen off → AOD shows a plain tall clock; wake → morphs back to warp with no short-digit frame; repeat 5×.
   `dumpsys gfxinfo com.android.systemui` shows no janky-frame spike during the morph.
7. Widgets area hidden with Depth, back with NSEGMENTS; `widget_area` in Feature status.

## Out of scope

- Embedding SystemUI's real keyguard preview (approach B).
- Size, position and font for Nothing's own faces.
- Editing AOD layout beyond the Depth morph.
