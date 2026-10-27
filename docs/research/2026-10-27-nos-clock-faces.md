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

## The picker is a separate app with its own copy of the clocks (Frida-verified)

- Picker UI: `com.nothing.wallpaper` 1.8.24, `.picker.lockscreen.ui.LockScreenPreviewActivity`
  (action `nothing.intent.action.SET_WALLPAPER`). Long-press lock screen → Customise → clock → "Clock face"
  sheet with Clock Style list, Clock Size (large/small), Alignment. No colour option.
- While the picker runs, SystemUI only serves `lockscreen_quickaffordance/*` queries on
  `com.android.systemui.customization`. `NTClockProvider` and `ClockRegistry` in SystemUI are **not** called.
- The Wallpaper app bundles its own copy of the clock library in `classes2.dex` (272 classes; R8-obfuscated):
  - `d6.e` = its `NTClockProvider` (keeps the `"NTClockProvider"` log tag; interface methods keep their names:
    `getClocks()`, `createClock(settings)`, `getClockPickerConfig(settings)`, `initialize`).
  - `d6.f` = its `NTClockType` enum. `A7.e` maps some IDs to picker layout configs (GENERAL, GRAPHIC, OLD_QUICKLOOK).
  - The view classes keep their real names (`com.nothing.systemui.shared.clocks.view.*`).
  - `ClockSnapshotListView` → `H.G` → `S1.c.r` → `Q2.k.r` → `d6.e.createClock` once per listed face to draw
    the snapshots. Gating differs slightly from SystemUI: on SDK > 35 it lists the 16B variants, Space Age,
    Polyline, and NSegments behind `NTF_COMMUNITY_KEYGUARD_CLOCK`.
- **Consequence:** every clock-face hook must run in both `com.android.systemui` (real lock screen and AOD)
  and `com.nothing.wallpaper` (picker list and preview). Obfuscated names in the Wallpaper app will change
  between app updates, so its provider class must be found at runtime (by the `"NTClockProvider"` string),
  not hard-coded as `d6.e`.

## Depth effect ("clock behind subject")

- SystemUI: `com.nothing.wallpaper.NTDepthEffectWallpaperController` (classes8.dex) reads a pre-cut subject
  bitmap from Nothing's framework, `WallpaperManager.getDepthEffectWallpaperBitmapAsUser(userId, false)`, and
  shows it in an `ImageView` stacked above the clock (`NTDepthEffectWallpaperSection`, classes7.dex).
  It is on when `Settings.Secure depth_effect_state == 1`. Changing the lock wallpaper resets it to 0. It's
  unset on this phone today.
- Wallpaper app: `j7.j.Y(Bitmap)` (`EditWallpaperViewModel.checkDepthApplicable`) measures how much the subject
  covers the clock rect with `BitmapOpaqueUtil.f(bitmap, rect, overRate, ...)`, which returns `OpaquePercentage`
  `SATISFIED` / `NO_OPAQUE` / `EXCEEDED`. `EXCEEDED` → `NotApplicableReason.OVERLAP_TOO_MUCH`, and the effect
  can't be enabled. `BitmapOpaqueUtil` keeps its class name. Its method name is obfuscated, so match it by
  return type.
- Other reasons: `NOT_SUPPORT`, `NO_SUBJECT`, `NO_OVERLAP`, `APPLIED_GLASS_EFFECT`, `EXTENDED_WIDGET`.
- **Consequence for a wrap-around face:** draw a tall face whose lower half sits behind the subject. Nothing's
  existing depth layer does the masking. While our depth face is selected, force `EXCEEDED` → `SATISFIED`.

## Fonts on the device worth reusing

`/system/fonts`: `RobotoFlex-Regular.ttf` (variable; `wdth` 25–151 gives tall condensed digits), `NType82-*`,
`Ndot-55/57*`, `NDot55Caps`/`NDot57Caps`, `LetteraMonoLL-*`, `AndroidClock.ttf`.

## Open questions

- How the picker saves a choice (not traced: the session was cancelled to avoid changing the user's clock).
- Where is the clock's tick rate and size set for a face that draws seconds?
- `NTClockProvider` is constructed in `classes.dex` (Dagger module), which hasn't been decompiled yet.

## Dev loop (verified 2026-10-27)

```
./gradlew :app:assembleDebug && adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell su <<'X'
/data/adb/lspd/cli modules enable dev.ntweaks
/data/adb/lspd/cli scope set dev.ntweaks com.android.systemui/0 com.nothing.wallpaper/0
killall com.android.systemui
X
adb logcat -s NTweaks
```

- The Vector CLI has no `--help` flag. Run a subcommand bare to see its usage.
- In SystemUI's process, `onPackageLoaded` also fires for other packages loaded into it (`android`,
  `com.franco.kernel`), and `onPackageReady` can fire twice. Install hooks only in `onPackageLoaded` when
  `param.isFirstPackage`.
- compileSdk must be 37: libxposed `service`/`interface` 102.0.0 require it. min/target SDK stay 36.

## Fabricated overlays (verified 2026-10-27)

- `cmd overlay fabricate` only takes int-like types (`0x10`–`0x1f`, e.g. `0x10` int, `0x12` bool, `0x1c` color) or the
  names `color`/`string`/`drawable`. Dimens (`0x05`) are rejected ("dataType is out of range of [16, 31]"), so
  dimens, fonts and layouts go in overlay APKs in the KSU module.
- Created through `su` (app or adb) they are owned by `com.android.shell`: enable `com.android.shell:<name>`.
- Stored as `/data/resource-cache/com.android.shell-<name>-XXXX.frro` (+ idmap), but Android **deletes
  shell-owned fabricated overlays at boot** (verified: gone after reboot, while Nothing's own Monet frros stay).
  The app records each fabricate command and re-runs it from a `BOOT_COMPLETED` receiver. There is no shell
  command to delete one; remove the `.frro` and idmap files as root, or just reboot.
- Overlay APKs from the KSU module (Hybrid Mount, OverlayFS) are picked up at boot, and a non-static one in
  `/product/overlay` starts **enabled**.

## ADB keeps turning off (2026-10-27)

ReSuSFS's "Spoof settings" boot script (`/data/adb/ReSuSFS/scripts/ReSuSFS_apply-settings.sh`) sets
`adb_enabled 0` and `development_settings_enabled 0` on every boot. For development, a temporary KSU module
`ntweaks_adb_keeper` re-enables adb every 5 s. Remove it when done:
`/data/adb/ksud module uninstall ntweaks_adb_keeper`.

## Lock screen editor findings (2026-10-27)

- **Real clocks in another app.** `createPackageContext("com.android.systemui", CONTEXT_INCLUDE_CODE |
  CONTEXT_IGNORE_SECURITY)` loads SystemUI's clock code into NTweaks. Build
  `NTClockProvider(Context, LayoutInflater, Resources, Boolean, Vibrator)`, then call
  `com.android.systemui.plugins.clocks.ClockProvider.createClock(ClockSettings)` through the **interface**
  (hooks on the bridge method only see that path), with `ClockSettings(String id, Integer, ClockAxisStyle(Map))`.
  `getLargeClock().getView()` is the view. It draws nothing until `refreshFormat(boolean is24, Locale)` and then
  `refreshTime()` are called. No hidden-API bypass needed on NOS 4.1.
- **The class loader is cached** per package context: a second `createPackageContext` returns the same loader,
  so hooks installed on it keep whatever objects they captured the first time (the editor reuses one draft).
- **Region darkness** (white vs black digits) is the clock view's only boxed `Boolean` field (`isRegionDark`);
  SystemUI sets it from the wallpaper. Unset, NSEGMENTS draws black. The editor uses `WallpaperColors`
  (`HINT_SUPPORTS_DARK_TEXT` → light region).
- **Doze**: `NTClockFaceController` calls `NTClockView.onDozeAmountChanged(linear, eased)` every frame of the
  AOD ↔ lock transition. `isDoze` clears at the **start** of a wake while the amount is still 1 and the clock
  still sits at its AOD position — measure anything position-dependent only once the amount reaches 0.
- **Depth layer**: `NTDepthEffectWallpaperController.depthEffectWallpaperView`, `FIT_XY`, identity matrix,
  laid out at the cut-out's native size centred on the display (1188×2654 at -54,-121 on a 1080×2412 screen).
  Files: `/data/system/users/0/depth_effect_wallpaper`, lock wallpaper `wallpaper_lock` (cropped) /
  `wallpaper_lock_orig`.
- **Widgets area**: `NTWidgetContainerSection.bindData(ConstraintLayout)` holds `nt_widget_host_view_container`;
  `NTWidgetContainerBinder` keeps re-setting its visibility, so hiding it means overriding `setVisibility` for
  that one view. The large clock is the view with id `lockscreen_clock_view_large`; its top is ~10.4% of the
  display height (251/2412 px).
- **SystemUI's own live preview** (`CustomizationProvider.call` → `KeyguardRemotePreviewManager`, what Nothing's
  Wallpaper app uses) needs `BIND_WALLPAPER`, a signature permission — not usable from NTweaks, and not
  interactive anyway. The editor draws its own preview from the files above.
