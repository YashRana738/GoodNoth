# NOS 4.1 stock lock screen editor: research notes

Sources: SystemUI 16.0.0 (decompile in the scratchpad `sysui/src`), `com.nothing.wallpaper` 1.8.24 (`classes2.dex`
from the earlier decompile, plus `classes.dex` decompiled now into `re/wp1`), manifests via `aapt2 dump xmltree`,
read-only `adb`/`su` queries. Nothing on the phone was changed. The clock and depth notes in
`2026-10-27-nos-clock-faces.md` still apply and aren't repeated here.

## 1. Entry point (long-press on the lock screen)

**Flow (SystemUI):**
`KeyguardTouchHandlingInteractor.onLongPress(isA11yAction)` → `showMenu()` (the "Customise" pop-up) →
`onMenuTouchGestureEnded(isClick=true)` → `showSettings()` sets `_shouldOpenSettings` →
`KeyguardSettingsViewBinder$bind$disposableHandle$1` collects `shouldOpenSettings` →
`KeyguardSettingsViewBinder.navigateToLockScreenSettings(ActivityStarter, View)` (private) →
`activityStarter.postStartActivityDismissingKeyguard(WallpaperPickerIntentUtils.INSTANCE.getIntent(ctx, "app_launched_keyguard"), 0, null, "Unlock to customize lock screen")`.
The accessibility long-press (`isA11yAction=true`) skips the menu and goes straight to `showSettings()`, so it takes the same path.

**Exact intent** (`com.android.systemui.keyguard.util.WallpaperPickerIntentUtils.getIntent(Context, String)`):
```
action  = "nothing.intent.action.SET_WALLPAPER"
package = R.string.config_wallpaperPickerPackage   // "com.nothing.wallpaper"
flags   = FLAG_ACTIVITY_NEW_TASK
extra   "com.android.wallpaper.LAUNCH_SOURCE" = "app_launched_keyguard"
```
No component and no `destination` extra. `LegacyActivityStarterInternalImpl.startActivityDismissingKeyguard` asks for
unlock first, then sets flags `0x10008000` (NEW_TASK | CLEAR_TASK) because the package equals
`config_wallpaperPickerPackage`. The target activity therefore starts **after** unlock, so it doesn't need `showWhenLocked`.

**Which activity is the lock screen editor:** `com.nothing.wallpaper/.picker.lockscreen.ui.LockScreenPreviewActivity`
(exported, no permission, sole filter `nothing.intent.action.SET_WALLPAPER`). It hosts `LockScreenFragment`.
`CustomizationPickerActivity` is the separate "Wallpaper & style" picker (`android.intent.action.SET_WALLPAPER`).
- The two are told apart by the **action**. The extra only feeds analytics: `LockScreenFragment` → `H3.a.b(intent)`
  (= LAUNCH_SOURCE == `app_launched_keyguard`) → `R7.d.r.h(1)` (tips = 2, other = 0).
- `LockScreenPreviewActivity.C0(intent)`: extra `com.nothing.userguide.extra.KEY_FROM_TIPS` = `"lock_screen_widget"`
  opens the widget picker right away (`J7.b.n("custom_widget", true)`).

**Other paths into the stock pickers:**
| Source | Intent | Lands in |
|---|---|---|
| Lock screen long-press (SystemUI) | `nothing.intent.action.SET_WALLPAPER`, LAUNCH_SOURCE `app_launched_keyguard` | `LockScreenPreviewActivity` |
| Settings › Wallpaper & style (`NothingSettings.apk` classes2) | `android.intent.action.SET_WALLPAPER`, `app_launched_settings` / `app_launched_settings_search` / `app_launched_suw` | `CustomizationPickerActivity` |
| Launcher long-press (`NothingLauncher3.apk` classes3/4) | `android.intent.action.SET_WALLPAPER`, `app_launched_launcher` | `CustomizationPickerActivity` |
| Tips app | `nothing.intent.action.SET_WALLPAPER` + `KEY_FROM_TIPS` (assumed from the extra name; not traced) | `LockScreenPreviewActivity` |

Settings and launcher dex contain no `nothing.intent.action.SET_WALLPAPER`, so only SystemUI (and possibly Tips) opens the lock editor.

**Best redirect (lock-screen launches only).** Two options:
1. **Hook (recommended):** after-hook `WallpaperPickerIntentUtils.getIntent(Context, String)`. If `args[1] == "app_launched_keyguard"`,
   return `Intent().setComponent(ComponentName("dev.ntweaks", "dev.ntweaks.editor.LockEditorActivity"))` with
   `FLAG_ACTIVITY_NEW_TASK` and the LAUNCH_SOURCE extra copied over. The keyguard long-press binder is its only caller
   (grep), so Settings and launcher stay untouched. Unlock-then-launch still works because the intent goes through the
   same `postStartActivityDismissingKeyguard`. The class is a Kotlin `object`, so hook the instance method.
   Fallback hook: replace `KeyguardSettingsViewBinder.navigateToLockScreenSettings(ActivityStarter, View)`.
2. **No hook:** an RRO setting SystemUI `string/config_wallpaperPickerPackage` = `dev.ntweaks`, plus an exported
   `LockEditorActivity` with filter `nothing.intent.action.SET_WALLPAPER` + `DEFAULT`. Only
   `WallpaperPickerIntentUtils` and the flag special-case in `LegacyActivityStarterInternalImpl` read that string.
   (Not tested.)

Either way SystemUI (uid 10243, `android.uid.systemui`, not system) starts our activity, so it must be
`exported="true"`. To keep other apps out, guard it with `android:permission="android.permission.STATUS_BAR_SERVICE"`
(signature; SystemUI holds it: `dumpsys package com.android.systemui` → `STATUS_BAR_SERVICE: granted=true`). Our own
app can still start it, because permission checks don't apply within the same app. Unverified that the guard doesn't break the launch.

## 2. Widgets

**Not AppWidgets.** These are Nothing "card" widgets (`com.nothing.cardhost.CardWidgetHost` / `CardWidgetHostView extends
FrameLayout`, backed by service package `com.nothing.cardservice`, interface `com.nothing.cardservice.ICardWidgetService`).
SystemUI hosts them in `com.nothing.systemui.widget.NTWidgetHostController`:
`startListener()` → `new MyCardWidgetHost(ctx, hostId = 1 /* KEYGUARD_HOST_ID */, H(...), cardType = 1)` → `bindService`.
`com.nothing.systemuitool` (the old widget picker, `NTWidgetConsts.WIDGET_PICKER_PACKAGE_NAME`) is **not installed**.

**Storage:** `Settings.Secure systemui_widget_infos` = Gson JSON array of
`NTWidgetHostController.CardWidgetInfo {id, cellX, cellY, seq, spanX, spanY}` (id = card widget id). It's `[]` on this phone.
Both SystemUI (`saveWidgetInfo`) and the Wallpaper app (`U5.e`, `Settings.Secure.putString(..., "systemui_widget_infos", json)`)
write it, and SystemUI observes it (`registerSettingsDB`). `Settings.Secure lock_screen_expand_widget_enable` (0 here)
allows more than 2 rows. The stock editor's "Tap to add widgets" box and picker (`WidgetPickerBottomSheet`) are drawn by
the Wallpaper app, which is itself a card host (manifest property `com.nothing.cardservice.host.api_level` = 13).

**View tree** (`res/layout/keyguard_widget.xml`, added by `NTWidgetContainerSection.addViews`):
```
NTWidgetContainer  id nt_widget_host_view_container  (LinearLayout, match_parent × wrap_content, gravity center, clipChildren=false)
 └ NTWidgetViewContainer  id nt_keyguard_widget_host_container  tag "keyguard"
    └ CellLayout  id nt_cell_layout   ← CardWidgetHostViews live here
```
Constraints (`NTWidgetContainerSection.applyConstraints`): start/end to parent, height wrap, **top → bottom of
`lockscreen_clock_view`**, and barrier `smart_space_barrier_bottom` (BOTTOM of the container and the clock), so
notifications sit below the widgets.

**Size:** `cellSize = (min(screenW, screenH) − 2·fix_widget_cell_size_padding) / 4` = (1080 − 96)/4 = **246 px**. CellLayout is
`4·cellSize` = 984 px wide (centred, 48 px each side) and `cellSize · maxCellY` tall. `maxCellY` = max(cellY+spanY),
capped at 2 rows unless expanded; with a live-update notification it's 0 (or capped to 2 when expanded). Each widget has
29 px padding (`fix_widget_cell_padding`). With no widgets the CellLayout height is 0. On-screen bounds were **not measured
live**, to avoid touching the keyguard.

**Things that will fight custom views in that container:**
- `NTWidgetContainerBinder.bind` collects `NTWidgetContainerViewModel.isWidgetVisible` and calls
  `setVisibility(VISIBLE | INVISIBLE)` on `nt_widget_host_view_container` on every emit (transitions, unlock, heads-up, AOD).
  The flow is: visible on LOCKSCREEN/PRIMARY_BOUNCER; hidden while going away, during the unlock transition or the
  auth ripple. AOD/DOZING depends on heads-up / `AODController.shouldShowAOD`; the decompile is ambiguous here, so
  assume they **can show on AOD**.
  `NTWidgetContainer.onDozingChanged` forces the inner `NTWidgetViewContainer` VISIBLE.
- `NTWidgetViewContainer.updateWidgets()` calls `mCellLayout.removeAllViews()` and re-sets CellLayout's LayoutParams
  (height = cellSize·maxCellY) on every widget update or config change. **Don't put our views in CellLayout.** Add them as a
  sibling inside `NTWidgetContainer` (or hide `NTWidgetViewContainer` and add our own child to `NTWidgetContainer`).
  `NTWidgetContainerController.onPreviewWidgetShow(true)` also calls `removeWidgets()`.
- **Touch:** the shade decides on ACTION_DOWN through `NTWidgetContainerController.shouldInterceptWidgetContainer()`
  (called from `NotificationShadeWindowViewController`, `NotificationPanelViewController` (two places) and
  `LockscreenShadeTransitionController`). It returns true only if the touch hits a **`CardWidgetHostView`**
  (`isInWidgetAread` walks the tree with `instanceof CardWidgetHostView`). Our views won't get taps or drags. The shade
  swallows them as pull-down / falsing gestures. Fix: after-hook `shouldInterceptWidgetContainer()` → true when
  `lastTouchDownX/Y` (set by `updateLastTouch`) falls in our view's rect. The method also returns false on AOD, while
  the bouncer is showing, with QS expanded, or during a drag-down.
- `NTWidgetHostController.isWidgetDisplay()` (= maxCellY > 0) drives notification icon placement and
  `widget_container_margin_top`.
- `nt_widget_host_view_container` is removed and re-added on every blueprint rebuild (`removeViews`/`addViews`),
  and the binder re-binds in `bindData`. Re-attach our views from an after-hook on `NTWidgetContainerSection.bindData(ConstraintLayout)`
  (as noted in the spec), not once.

## 3. Bottom shortcuts (`com.android.systemui.customization`)

Provider: `com.android.systemui.keyguard.CustomizationProvider`, exported, `android:permission="android.permission.CUSTOMIZE_SYSTEM_UI"`
(`signature|privileged`, declared by SystemUI). **A normal app (dev.ntweaks) can't call it.** The Wallpaper app holds it (`granted=true`).

Stock picker calls (`R2.b`, Wallpaper classes.dex), URI `content://com.android.systemui.customization/lockscreen_quickaffordance/selections`:
- set: `insert(uri, ContentValues{ "slot_id": <slot>, "affordance_id": <id> })`. Slots `bottom_start` and `bottom_end` have capacity 1.
  `KeyguardQuickAffordanceInteractor.select` drops the oldest selection when the slot is full, so inserting **replaces** the slot's selection.
- clear: `delete(uri, "slot_id", arrayOf(slot))`. The provider ignores the `where` text and reads only
  `selectionArgs` = `[slot]` (clear slot) or `[slot, affordanceId]`. Null args → `IllegalArgumentException`.

Current state: `bottom_start` = `home` (Device controls, `is_enabled=0`), `bottom_end` = empty. Affordance ids:
`camera, do_not_disturb, flashlight, glyph_torch, home, mute, qr_code_scanner, video_camera`.

From our app:
- Insert via root (not executed): `su -c "content insert --uri content://com.android.systemui.customization/lockscreen_quickaffordance/selections --bind slot_id:s:bottom_end --bind affordance_id:s:flashlight"`.
- Delete via the `content` CLI probably fails: it passes `--where` but no selectionArgs. Unverified.
- Robust option for both: do the `insert`/`delete` from our **SystemUI hook** (same process as the provider, no
  permission check), triggered by our app through IPC/broadcast. The alternative is to call
  `KeyguardQuickAffordanceInteractor.select/unselect(slotId, affordanceId)`.
- Storage behind it: per-user SharedPreferences `quick_affordance_selections` (`slot_<id>` = comma list) via `UserFileManager`.
  No such file exists on the phone yet (defaults come from config), so don't write the file directly.

## 4. Depth effect toggle

The stock toggle (`j7.j.a.c(Context, Boolean)` = `EditWallpaperViewModel`) only does
`Settings.Secure.putInt("depth_effect_state", on ? 1 : 0)`. SystemUI `NTDepthEffectWallpaperController.registerSettingsDB()` observes it:
`onChange` → `depthEffectOn = …` → `updateWallpaperViewVisibility()` + `updateDepthEffectWallpaper()`, which reads
`WallpaperManager.getDepthEffectWallpaperBitmapAsUser(user, false)`. **Writing the setting is enough to apply or remove depth
live** (root, or `pm grant dev.ntweaks android.permission.WRITE_SECURE_SETTINGS`). SystemUI doesn't check overlap or
eligibility: `SATISFIED`/`EXCEEDED` is UI-only in the Wallpaper app.

Caveats:
- The subject cut-out has to exist already. The Wallpaper app creates it when a wallpaper is set
  (`h3.a0` "WallpaperSetter" → reflective `WallpaperManager.setDepthEffectWallpaper(Bitmap, boolean, int)` or
  `setDepthEffectWallpaperWithWallpaperType(Bitmap, boolean, int, int, int)`, `n6.e`).
- Changing the lock wallpaper (`which` 2 or 3) makes SystemUI call `forgetLoadedEffectWallpaper()` and reset `depth_effect_state` to 0.
- `depth_effect_pined` is an app-local preference in the Wallpaper app (`J7.i`), not a system setting.

**Spec impact:** the phone currently has a **live** wallpaper (`wallpaper_info.xml` → `com.nothing.wallpaper/com.nothing.blurwallpaper.AtmosphereWallpaperService`,
bindSource `SET_LIVE`). `/data/system/users/0/` has **no** `wallpaper`, `wallpaper_orig`, `wallpaper_lock` or `wallpaper_lock_orig`;
only `depth_effect_wallpaper` (2026-10-27 21:18) is there. The editor preview's file list needs a live-wallpaper fallback.

## 5. Wallpaper button

In the stock editor the wallpaper card (`LockScreenFragment` click → `o4()`) does **not** start an activity. It pushes the
fragment `com.android.wallpaper.picker.g` ("NTCategorySelectorFragment") into `LockScreenPreviewActivity` with
args `key_padding_top`, `key_is_lock_screen=true`. A photo then goes through `WallpaperPickerDelegate`
(`com.android.wallpaper.picker.i`) and the internal, non-exported `EditWallpaperActivity`. Another app can't reach that fragment.

Exported entry points other apps can use:
| Component | How | Notes |
|---|---|---|
| `.picker.edit.container.StandaloneEditWallpaperActivity` | `ACTION android.service.wallpaper.CROP_AND_SET_WALLPAPER`, data = image `content://` URI, type `image/*`, `FLAG_GRANT_READ_URI_PERMISSION` (= `WallpaperManager.getCropAndSetWallpaperIntent(uri)`) | Nothing's edit screen (crop, home/lock, depth). Exits with no data URI. Optional extras `up_arrow` (bool), `com.android.wallpaper.picker.asset_id_present` (bool). Best for "pick a photo in our app → edit/set with Nothing's tool". |
| `com.android.customization.picker.CustomizationPickerActivity` (alias) | `android.intent.action.SET_WALLPAPER`, extra `com.android.wallpaper.LAUNCH_SOURCE` (e.g. `app_launched_settings`) | Full Wallpaper & style picker. The `destination` extra only understands `color` (and `custom_widget`, partly decoded). |
| `com.android.wallpaper.picker.CategoryPickerActivity` (alias, MAIN) | explicit component | Same target activity as above. |
| `.picker.lockscreen.ui.LockScreenPreviewActivity` | explicit component (our redirect hook doesn't affect explicit launches) | Lets our editor offer "Open Nothing's editor". |
| `NTColorPickerActivity`, `CreativeWallpaperActivity` | — | Guarded by `com.nothing.wallpaper.permission.SET_WALLPAPER` (signature/privileged): not usable. |

## 6. How the stock editor draws its preview

`LockScreenFragment` doesn't embed SystemUI's surface. It draws the lock screen itself: the wallpaper through
`G7.v.j(activity, wallpaperPreview CardView, …)`, using `H3.F` (`WallpaperConnection`) to bind a live wallpaper engine
into a `SurfaceView`, or a static image. The clock uses the app's own copy of the clock library (`ClockHostView`,
`ClockHostEditPreview`, `d6.e` provider), shortcuts use `ShortCutPreview` with data from the customization provider,
and widgets use the app's own card host. SystemUI's remote preview (`CustomizationProvider.call` → `KeyguardRemotePreviewManager.preview`,
needs `BIND_WALLPAPER`; client `H3.q` "PreviewUtils" + `H3.u` SurfaceViewUtils) is used by the AOSP `CustomizationPickerActivity`
screens and by the edit-wallpaper screen (`WallpaperScreenContainer`, `q7.l`, `u7.a`), **not** by `LockScreenFragment`
(no references from the lockscreen package). This fits the earlier Frida finding that SystemUI's clock code is idle
while the editor is open.

## Open / unverified

- The RRO redirect (option 1.2) and the `STATUS_BAR_SERVICE` guard: not tested.
- `content delete` from the CLI with selection args: not tested (no writes were made).
- Widget visibility on AOD: the decompiled `isWidgetVisible` combine is ambiguous; check with `NTWidgetContainerViewModel` debug logs.
- Live on-screen bounds of `nt_widget_host_view_container`: computed, not measured.
