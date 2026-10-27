# NTweaks — Phase 1 Clock Faces Design

Date: 2026-10-27
Status: draft, awaiting review
Depends on: Phase 0 foundation (`2026-10-27-ntweaks-foundation-design.md`)
Research: `docs/research/2026-10-27-nos-clock-faces.md`

## Goal

More lock screen and AOD clock faces, plus colour control over all of them, on NOS 4.1:

1. Unlock every hidden Nothing face.
2. Add two new faces: **Dot Seconds** and **Depth** (a clock that wraps around the wallpaper subject).
3. Let every face, Nothing's and ours, take a custom colour, a transparency, or the Monet accent.

## Decisions (made by the user)

- Clock faces are the first feature phase, ahead of status bar and QS.
- New faces for now: Dot Seconds and Depth only.
- Unlock all hidden faces.
- The colour picker lives in the NTweaks app. A Colour row inside Nothing's own "Clock face" sheet is a
  possible later addition.

## Scope change to Phase 0

`META-INF/xposed/scope.list` gains `com.nothing.wallpaper`. Hooks branch on the package name in
`onPackageLoaded`.

## Where things run

| Process | Why |
|---|---|
| `com.android.systemui` | The real lock screen and AOD clock (`NTClockProvider`, readable names) |
| `com.nothing.wallpaper` | The picker list and previews. It has its own obfuscated copy of the clock library. |

Both processes share one face-hook implementation. The only difference is how the provider class is found:
- SystemUI: `com.nothing.systemui.shared.clocks.NTClockProvider` by name.
- Wallpaper: the obfuscated provider's constructor calls `Log.d("NTClockProvider", "init")`. A hook on
  `Log.d(String, String)` sees that tag, takes the caller class from the stack, and hooks its `getClocks()` and
  `createClock(1 arg)` before they're first called. No dex scanning or extra library.
  (`d6.e` on Wallpaper 1.8.24.)
- Other names differ too: the base view is `NTClockView` in SystemUI but `D` in Wallpaper, and `drawClock` is `h`.
  Hooks therefore resolve the base class as `GeneralClockView.superclass` (that view keeps its name in both apps)
  and hook the framework methods `onDraw(Canvas)` and `onMeasure(int, int)`, whose names never change.
  Settings and metadata objects are read and built by reflection on field types, not getter names.

## 1. Unlock hidden faces

| ID we list | Renders as | Note |
|---|---|---|
| `NDOT` | `NTClockType.NDOT` | pre-16B |
| `LONDON_UG` | `NTClockType.LONDON_UG` | pre-16B |
| `NTWEAKS_NTYPE_CLASSIC` | `NTClockType.NTYPE` | Nothing's ID is `DEFAULT`, shared with NTYPE_16B, so we give it a new one |
| `QUICKLOOK` | `QuickLookClockView` | No `NTClockType` entry. Uses the same base-type approach as new faces (see 2). |

- After-hook `getClocks()`: append any of these IDs that aren't already listed. Same `ClockMetadata` shape as Nothing's.
- `createClock(settings)`: both providers fall back to NTYPE_16B for IDs they don't know. While the original
  runs for one of our IDs, a thread-local holds the requested face, and a hook on
  `LayoutInflater.inflate(int, ViewGroup, boolean)` swaps `clock_ntype_16b` for that face's layout (`clock_ndot`,
  `clock_london_ug`, `clock_ntype`, `clock_quick_look`). Both apps ship all of these layouts. Nothing's
  controller is then built around the right view.
- NSegments and Old Quick Look are already listed on this phone (feature flags on). The hook adds them too if
  a future build drops the flags.

## 2. New faces

Mechanism, shared by all new faces and Quick Look:
- Append our IDs (`NTWEAKS_DOT_SECONDS`, `NTWEAKS_DEPTH`) in `getClocks()`.
- In `createClock`, Nothing's fallback builds an NTYPE_16B controller. While it runs, a hook on the base clock
  view's constructors tags every view it creates with our face ID, through a `WeakHashMap<View, String>`.
- Hook the base view's `onDraw(Canvas)`: if the view is tagged, our renderer draws and the original is skipped.
- Nothing's controller still owns sizing, alignment, large/small switching, wake/sleep animations and AOD
  transitions. Our renderers read the view's existing state (time, doze, region darkness, size ratio).

Renderers are plain Kotlin classes: `draw(canvas, bounds, state, colours)`. They are pure drawing code and
easy to test off-device.

### Dot Seconds
- Time `HH:mm` (or `h:mm`, following the system 12/24-hour setting) in `Ndot-57`, centred.
- Below it, 60 dots in a row (or 2 rows of 30 in the small clock size). Dots up to the current second are lit,
  the rest drawn at 20% alpha.
- Ticks every second on the lock screen: after each draw the renderer calls
  `view.postInvalidateDelayed(1000 - millis % 1000)`, unless dozing or the screen is off.
- On AOD, or with the screen off, the dots are hidden and only the time is drawn.

### Depth
- Digits `HH:mm` in `RobotoFlex-Regular.ttf` with font variation `'wdth' 25, 'wght' 400, 'opsz' 144`.
  Weight is adjustable in settings (100–900).
- Sized to fill the clock area's width. For views tagged Depth, the `onMeasure` hook sets the measured height
  to 1.8× the view's normal height, so the lower part of the digits extends into the wallpaper's subject area.
- Masking is Nothing's own depth effect: the subject bitmap layer above the clock (`depth_effect_state = 1`).
- In the Wallpaper app, while `NTWEAKS_DEPTH` is the selected face, after-hook `BitmapOpaqueUtil`'s overlap
  method (matched by its `OpaquePercentage` return type) to turn `EXCEEDED` into `SATISFIED`. All other
  faces keep Nothing's check.
- Without a detected subject the face still works. It's just a large clock with nothing in front of it.

## 3. Colour for every face

Settings (NTweaks app, Clock section):

| Key | Values | Default |
|---|---|---|
| `clock_color_mode` | `default` / `custom` / `monet` | `default` |
| `clock_color` | ARGB int (custom mode) | white |
| `clock_alpha` | 0–100 | 100 |
| `clock_color_aod` | `follow` / `white` | `white` |
| `depth_weight` | 100–900 | 400 |

Resolving the colour each time a face draws:
1. `default`: keep Nothing's white/black.
2. `custom`: `clock_color`.
3. `monet`: `android.R.color.system_accent1_200` on dark regions, `system_accent1_600` on light ones, read from
   the hooked app's context so it follows the wallpaper's palette.
4. AOD or screen off with `clock_color_aod = white`: white.
5. Apply `clock_alpha` on top.

How Nothing's faces get recoloured:
- The base view's `onDraw` hook sets a thread-local "drawing face" flag around `proceed()`.
- While the flag is set, before-hook `Paint.setColorFilter(ColorFilter)`: if the filter is a
  `PorterDuffColorFilter` whose colour is pure white or pure black, replace it with the resolved colour.
- Faces that draw with `Paint.setColor` instead of a colour filter get the same treatment through a
  `Paint.setColor(int)` hook under the same flag. Whether each of the 13 faces recolours gets checked on
  device. Faces that don't are recorded in the research notes as known limits.
- Settings changes call `invalidate()` on every live clock view (tracked in a weak set), so colours update
  without restarting SystemUI.

Note: the Wallpaper app contains unused layouts `clock_color_option` and `clock_color_and_size_button`, which look
like a dormant Nothing colour picker. Worth investigating when the in-sheet Colour row is picked up later.

## 4. Selecting a face

- Nothing's picker: new and unlocked faces appear in its list with live previews, because the Wallpaper app
  draws previews with its own copy of the same hooked code.
- NTweaks app: a "Clock face" list with every ID and a Set button. It writes
  `Settings.Secure lock_screen_custom_clock_face` over root with the same JSON shape
  (`{"clockId":"…","metadata":{"appliedTimestamp":…},"axes":[]}`). Backup path if the picker misbehaves.

## Error handling

- Each hook (unlock list, createClock routing, drawClock override, recolour, depth overlap) installs on its own
  and reports its status like any Phase 0 feature. If the Wallpaper provider can't be found, faces still work
  on the lock screen. Only the picker list misses them, and the app says so.
- If a renderer throws during draw, we catch it, log it once, and fall back to Nothing's original draw for that
  frame. The lock screen never goes blank.
- An unknown or removed face ID in settings falls back to Nothing's default, which is existing NOS behaviour.

## Testing

JVM unit tests:
- Colour resolution: mode × region × doze × AOD setting × alpha.
- The dot-seconds lit count for a given second.
- Face ID list merge: appends missing IDs, never duplicates.

On-device acceptance (adb plus screenshots):
1. Picker lists 13 Nothing faces plus 2 NTweaks faces, and every snapshot renders.
2. Each unlocked face, set through the app, shows on the lock screen and on AOD.
3. Dot Seconds lights one more dot per second on the lock screen and hides the dots on AOD.
4. Depth with a subject wallpaper: the depth effect can be enabled, and the subject visibly covers the lower
   digits on the lock screen.
5. Colour: custom red at 60% alpha shows on at least NType 16B, NDot 16B and both new faces. Monet follows
   a wallpaper change. AOD stays white by default.
6. Changing colour in the app updates the lock screen within a second, without restarting SystemUI.
7. Uninstalling or disabling the module brings back stock behaviour after a SystemUI restart. A selected NTweaks
   face falls back to Nothing's default.

## Out of scope

- A Colour row inside Nothing's own Clock face sheet (possible later).
- Gradients, per-face colour profiles, more new faces.
- Status bar clock styling beyond Phase 0's format demo.
