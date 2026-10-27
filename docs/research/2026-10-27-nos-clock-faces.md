# NOS 4.1 lock screen / AOD clock faces — research notes

Source: SystemUI 16.0.0 from `B4.1-260818-1726`, decompiled with jadx 1.5.6 (dex 5–8). Not obfuscated.

## How clocks are wired

- Android's stock `com.android.systemui.shared.clocks.ClockRegistry` manages clock faces.
- The selected face is stored in `Settings.Secure lock_screen_custom_clock_face`,
  e.g. `{"clockId":"DEFAULT","metadata":{...},"axes":[]}`. Writing this setting with root switches the face.
- The registry's *default provider* is Nothing's `com.nothing.systemui.shared.clocks.NTClockProvider`
  (implements `ClockProvider`). The `ClockRegistry` constructor calls `getClocks()` **once** and caches the
  result in `availableClocks`, so a hook on `getClocks()` must be installed before SystemUI builds the
  registry. Xposed hooks installed at package load satisfy that.
- `NTClockProvider.createClock(ClockSettings)` maps the clock ID to an `NTClockType` enum and returns
  `NTClockController(context, type, layoutInflater, messageBuffers)`. Unknown IDs fall back to `NTYPE_16B`.

## Built-in faces (`NTClockType`, ID string → layout → view)

| Enum | Clock ID | Listed on this phone |
|---|---|---|
| NTYPE_16B | `DEFAULT` | yes (current) |
| NDOT_16B | `NDOT_16b` | yes |
| GRAPHIC | `GRAPHIC` | yes |
| GENERAL | `GENERAL` | yes |
| LONDON_UG_16B | `LONDON_UG_16b` | yes |
| SPACE_AGE | `SPACE_AGE` | yes |
| POLYLINE | `POLYLINE` | yes |
| OLD_QUICKLOOK | `OLD_QUICKLOOK` | only if `NtFeaturesUtils.isSupport("NTF_SUPPORT_OLD_QUICKLOOK")` |
| NSEGMENTS | `NSEGMENTS` | only on Community Edition (`Asteroids`) or with `NTF_COMMUNITY_KEYGUARD_CLOCK` |
| NDOT, NTYPE, LONDON_UG | `NDOT`, `DEFAULT`, `LONDON_UG` | not listed (pre-16B versions); NTYPE shares the `DEFAULT` ID |

User confirmed 9 faces in the picker on this phone, so both feature flags are on: NSEGMENTS and
OLD_QUICKLOOK are listed. That leaves NDOT, NTYPE and LONDON_UG (pre-16B) hidden, plus
`QuickLookClockView` (ID `QUICKLOOK`), which has a view and an ID string but no `NTClockType` entry.

All views live in `com.nothing.systemui.shared.clocks.view` and extend `NTClockView`, which is
abstract with `drawClock(Canvas)`. The faces draw on a canvas; they are not view trees.

## Colour

- Faces pick a hard-coded **white (-1) or black (-16777216)** through
  `paint.setColorFilter(PorterDuffColorFilter(c, SRC_IN))`. White is used when the region behind is dark,
  in doze, or with the screen off. Seen in `NDotClockView_16B` and `NTypeClockView_16B`.
- `NTClockView.onThemeChanged(ThemeConfig)` → `isRegionDark` → `refreshColor()` → `invalidate()`.
- NOS has no user colour setting for clock faces.

## Hook plan this suggests (for the Phase 2 spec)

1. **Unlock hidden faces:** after-hook `NTClockProvider.getClocks()` and append `NSEGMENTS`,
   `OLD_QUICKLOOK`, `NDOT`, `LONDON_UG`. `createClock` also needs the non-16B IDs mapped (it currently
   falls back to NTYPE_16B for them).
2. **Colour any face:** while `drawClock` runs on an `NTClockView` (thread-local flag set before and cleared
   after), swap the white/black `PorterDuffColorFilter` color for user-chosen colours. Separate colours for
   lock screen light region, dark region, and AOD.
3. **New faces:** append our own IDs (`NTWEAKS_*`) in `getClocks()`. In `createClock`, build an
   `NTClockController` with a base type (e.g. `GENERAL`) and mark that view instance. Before-hook
   `drawClock` on marked views runs our renderer and skips the original. Nothing's controller still handles
   events, layout, AOD transitions and positioning; we only draw. No proxying of SystemUI interfaces.
4. Our app can select a face directly by writing `lock_screen_custom_clock_face` over root, even if
   Nothing's picker doesn't show our faces.

## Open questions

- Does Nothing's lock screen clock picker list every ID in `availableClocks`, and how does it render
  previews/thumbnails (`getClockPickerConfig` returns one shared default thumbnail)?
- Where is the clock's tick rate and size set for a face that draws seconds?
- `NTClockProvider` is constructed in `classes.dex` (Dagger module), which hasn't been decompiled yet.
