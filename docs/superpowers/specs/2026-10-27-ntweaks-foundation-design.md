# NTweaks — Phase 0 Foundation Design

Date: 2026-10-27
Status: draft, awaiting review

## Goal

A systemless UI customisation tool for one device: the user's Nothing Phone 2 on NOS 4.1.
It never writes to a real partition. Everything is removable by uninstalling an app and a KSU module.

Phase 0 builds the foundation and proves every mechanism end to end on the phone with one small
real feature. Feature work happens in later phases, each with its own spec.

## Context (verified on device, 2026-10-27)

| Item | Value |
|---|---|
| Device | AIN065 "Pong", NOS `B4.1-260818-1726`, Android 16 / SDK 36, kernel 5.10 |
| Root | official KernelSU 3.3.1, Zygisk Next 1.5.2 |
| Xposed | Vector 2.2 (LSPosed fork), API 102, CLI at `/data/adb/lspd/cli` |
| Metamodule | Hybrid Mount 6.2.5, default mode OverlayFS |
| SystemUI | `/system_ext/priv-app/SystemUI`, not obfuscated, stock AOSP classes plus Nothing `*Ex` classes |
| Status bar clock | stock `com.android.systemui.statusbar.policy.Clock` (`getSmallTime`, `updateClock`, `mShowSeconds`) |
| Overlays | `cmd overlay fabricate` available to root |

## Decisions (made by the user)

- Two deliverables: a KernelSU module carrying overlays, and an LSPosed module app.
- The settings UI lives in the LSPosed module app. No KernelSU WebUI.
- Phase order: 0 foundation → 1 clock faces (`2026-10-27-ntweaks-clock-faces-design.md`) → 2 status bar
  and QS → 3 rest of lock screen and AOD → later theming, launcher, Glyph.

## Architecture

```
NTweaks app (LSPosed module APK)            KSU module zip
├─ Settings UI ──writes──► remote prefs     └─ system/product/overlay/*.apk
├─ Root helper ──su──► cmd overlay ...          (mounted by Hybrid Mount)
└─ Hook code (runs inside SystemUI)
     ▲ reads remote prefs, listens for changes
     └─ reports feature status ──broadcast──► app
```

Where each kind of change goes:

| Change | Mechanism |
|---|---|
| Plain values: dimens, colors, ints, bools | fabricated overlays, applied by the app at runtime |
| Fonts, drawables, layouts | overlay APKs in the KSU module, enabled/disabled by the app |
| Behaviour: clock, icons, keyguard logic | Xposed hooks in SystemUI |

## Repository layout

```
settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew
app/        LSPosed module app: settings UI, root helper, hooks
overlays/   one Gradle module per overlay APK (manifest + res only, hasCode=false)
ksu/        module.prop + customize.sh template
```

One Gradle task, `packageKsuModule`, builds every overlay and zips them with the template into
`build/ntweaks-ksu.zip`, with each overlay at `system/product/overlay/<Name>/<Name>.apk`.

Toolchain: AGP 9.4.1, Gradle 9.8.2, Kotlin (built into AGP 9), JDK 21, compile/min/target SDK 36.
Package name `dev.ntweaks`. Builds are signed with the debug key, which is fine for a personal build.

## Components

### App: settings UI
- `androidx.preference` screens defined in XML. One `PreferenceFragmentCompat` per category.
- A `PreferenceDataStore` backed by libxposed remote preferences, group `settings`.
- If the Vector service isn't connected (module disabled or not scoped), the screen shows a banner
  and the controls are disabled, so no setting silently goes nowhere.
- Toolbar actions: "Restart SystemUI", and "Feature status" (see Error handling).

### App: root helper
- One small object that runs `su -c <cmd>` with `ProcessBuilder` and returns exit code plus output.
- Commands used in Phase 0: `killall com.android.systemui`, `cmd overlay enable|disable --user 0 <id>`,
  `cmd overlay fabricate ...`, `cmd overlay lookup ...`.
- Fabricated overlays are named `ntweaks_<resource>` so they can be listed and removed together.

### App: hooks (libxposed API 102)
- Entry: `META-INF/xposed/java_init.list` → `dev.ntweaks.hook.ModuleMain`.
- `META-INF/xposed/scope.list`: `com.android.systemui`, `com.nothing.wallpaper` (the second is needed by
  Phase 1; nothing hooks it in Phase 0). `module.prop`: `minApiVersion=101`,
  `targetApiVersion=102`, `staticScope=true`.
- `ModuleMain.onPackageLoaded` for SystemUI reads remote prefs and installs each feature.
- A feature is a named function `install(classLoader, prefs)`. Features live in a plain list. Each
  install runs inside its own `runCatching`. A failure is logged and recorded, never rethrown.
- Features register a prefs change listener so settings apply live where the UI allows.

### KSU module
- `module.prop` id `ntweaks`, plus a one-line `customize.sh` that just prints the version.
- Phase 0 ships one test overlay, `NTweaksTest` (`dev.ntweaks.overlay.test`), targeting
  `com.android.systemui`. It sets `dimen/qs_tile_height` from 72dp to 96dp, which is visible in QS and
  harmless. It is not static, so the app can toggle it.

## Phase 0 demo feature: status bar clock format

- Setting: clock format pattern, e.g. `HH:mm:ss` or `EEE h:mm`. Empty means stock.
- Hook: after `Clock.getSmallTime()`, return the time formatted with the user's pattern.
- If the pattern includes seconds, set the clock's `mShowSeconds` so it ticks every second.
- When the pref changes, call `updateClock()` on every live `Clock` instance (tracked in a weak set).
- An invalid pattern falls back to stock, and the app validates the pattern before saving it.

## Data flow

1. The user changes a setting → the app writes remote prefs → Vector pushes the change to SystemUI → the
   feature's listener re-applies the setting live.
2. The user toggles an overlay → root helper runs `cmd overlay enable/disable` → the change applies
   without a reboot.
3. SystemUI starts → hooks install → SystemUI sends an explicit broadcast `dev.ntweaks.STATUS` with the
   IDs of features that failed → the app's manifest receiver stores it for the status screen.

## Error handling

- NOS updates will move or rename SystemUI internals. A failed lookup disables only that feature.
  SystemUI keeps running, and the app shows "unsupported on this build" next to the feature.
- Root denied, or an `su` call fails: the app shows the command's output in a snackbar.
- Vector not active: banner plus disabled controls (see Settings UI).

## Testing and Phase 0 acceptance criteria

Unit test (JVM): clock pattern validation and formatting.

On-device checks, run over adb:
1. `gradlew assembleDebug packageKsuModule` produces the app APK and `ntweaks-ksu.zip`.
2. After installing the KSU zip and rebooting, `cmd overlay list` shows `dev.ntweaks.overlay.test`. Enabling
   it from the app changes the value reported by `cmd overlay lookup`, and disabling it restores the value.
3. With the module enabled and scoped through the Vector CLI, after a SystemUI restart the status bar clock
   uses the custom pattern. Changing the pattern in the app updates the clock without a restart.
4. A debug-only feature with a bogus class name fails to install: SystemUI does not crash, and the app
   lists it as unsupported.
5. The app applies a fabricated overlay setting SystemUI `dimen/qs_corner_radius` (stock 36dp) to 8dp,
   and `cmd overlay lookup` shows the new value.
   Whether it survives a reboot gets recorded. If it doesn't, the app re-applies it from a `BOOT_COMPLETED`
   receiver.

## Open risks, resolved by the checks above

- Whether an overlay added through Hybrid Mount's OverlayFS is picked up at boot (check 2).
- What ID a root-created fabricated overlay gets, and whether it persists across reboots (check 5).

## Out of scope for Phase 0

- Every Phase 1 and Phase 2 feature, plus theming, launcher and Glyph.
- Backup and restore of settings, an update channel, release signing.
