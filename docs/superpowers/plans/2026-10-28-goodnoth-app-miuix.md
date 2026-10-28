# GoodNoth app in Miuix: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the GoodNoth app UI in Compose + Miuix with KernelSU's floating glass bottom bar and four tabs, keeping every current feature working.

**Architecture:** One `ComponentActivity` hosts a Miuix `Scaffold` with a `HorizontalPager` (Home / Lock screen / System / Settings) and a bottom bar (KernelSU's `FloatingBottomBar`, or a docked Miuix `NavigationBar`). Pages opened on top (Feature status, About) are a list in saved state with `BackHandler`. Appearance settings and feature-status text are pure Kotlin read from maps so they unit test like the rest of the repo; root commands move from `MainActivity` into `Actions`.

**Tech Stack:** Kotlin 2.4.20, Compose BOM 2026.09.00, Compose Material3 1.5.0-alpha28 (dynamic colour only), Miuix 0.9.4 (`miuix-ui`, `miuix-icons`, `miuix-preference`, `miuix-blur`), Material Components (kept as the base), libxposed service 102.

**Spec:** `docs/superpowers/specs/2026-10-28-goodnoth-app-miuix-design.md`. Direction: `DESIGN.md`.

## Global Constraints

- Hook code (`dev.ntweaks.hook`, `dev.ntweaks.clock`, `dev.ntweaks.render`) is not changed, except deleting nothing it uses.
- Material is the base: Material Components, `Theme.NTweaks` (Material3 window theme) and `DynamicColors` in `App.kt` stay. Everything drawn on screen is Miuix.
- Glass (blur, lens, highlight) only on the floating bar. Every other surface is a solid Miuix surface.
- One accent: selected tab, switches that are on, each page's main action. No gradients, glows, decorative shadows, no animated background.
- Copy: no em dash (`—`) anywhere; no "Get started", "Learn more", "Try now", "Explore", "Discover"; no buzzwords. Use the exact strings in Task 5 and Task 6.
- KernelSU files copied in keep their original license/attribution header comments; GoodNoth is GPL-3.0.
- The app icon is not changed.
- Tests: `bash .superpowers/sdd/2026-10-28-goodnoth-stock-editor/run-tests.sh` ends `N tests, 0 failures`. Never run it at the same time as an assemble (gradle lock).
- Build: `./gradlew.bat -q assembleDebug`.
- Device rules: adb at `/c/android/platform-tools/adb` with `MSYS_NO_PATHCONV=1`; check the user isn't using the phone first; never `am force-stop com.nothing.wallpaper`; never type a PIN; no Frida.

## Review Focus

1. Vector binds late or the service dies while the app is open: Home flips from "Checking the module…" to Working / Module not active without restarting the app, and System's clock format row disables instead of crashing. (Task 5 step 6, Task 6 step 7)
2. The floating bar covers the last row of a long page: every tab's list ends with bottom padding equal to the bar height plus the navigation bar inset, so the last row scrolls fully above the bar. (Task 5 step 6, Task 6 step 7)
3. `su` is denied or hangs: the row shows progress, ignores repeat taps while running, and shows the su failure text when it fails; the UI never blocks. (Task 3 test, Task 6 step 7)
4. Rotation or theme change while on System or inside Feature status: the same tab and page are still open afterwards. (Task 5 step 6)
5. Largest system font size: bar labels, row titles and the status card wrap or shrink without clipping or overlap. (Task 7 step 4)

---

### Task 1: Build setup and licence

**Files:**
- Modify: `build.gradle.kts` (root plugins block)
- Modify: `app/build.gradle.kts` (plugins, dependencies)
- Create: `LICENSE` (GPL-3.0 full text, copied from KernelSU's root `LICENSE`)

**Interfaces:**
- Produces: Compose + Miuix on the app classpath for every later task.

- [ ] **Step 1: Root plugins.** Add `id("org.jetbrains.kotlin.android") version "2.4.20" apply false` and `id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false` next to the AGP line. (AGP 9.4.1's built-in Kotlin is 2.2.10; Miuix 0.9.4 and KernelSU's code are built with 2.4.x. Declaring 2.4.20 at the root is how KernelSU's manager does it with the same AGP.)
- [ ] **Step 2: App plugins and features.** Apply `id("org.jetbrains.kotlin.plugin.compose")`; add `compose = true` to `buildFeatures`.
- [ ] **Step 3: Dependencies.** Add `platform("androidx.compose:compose-bom:2026.09.00")`, `androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`, `androidx.compose.material3:material3:1.5.0-alpha28`, `androidx.activity:activity-compose:1.13.0`, and `top.yukonga.miuix.kmp:miuix-ui-android`, `miuix-icons-android`, `miuix-preference-android`, `miuix-blur-android`, all `0.9.4`. Keep every existing dependency.
- [ ] **Step 4: Licence.** Copy KernelSU's GPL-3.0 `LICENSE` text (in `scratchpad/ksu.zip`, `KernelSU-main/LICENSE`) to the repo root unchanged.
- [ ] **Step 5: Verify.** `./gradlew.bat -q assembleDebug` succeeds, then the test script prints `121 tests, 0 failures`. If Kotlin 2.4.20 breaks the existing code, stop and report the error instead of downgrading Miuix.
- [ ] **Step 6: Commit** `build: add Compose and Miuix; license GoodNoth under GPL-3.0`.

### Task 2: Appearance settings and theme

**Files:**
- Create: `app/src/main/java/dev/ntweaks/ui/theme/Appearance.kt`
- Create: `app/src/main/java/dev/ntweaks/ui/theme/AppTheme.kt`
- Test: `app/src/test/java/dev/ntweaks/ui/AppearanceTest.kt`

**Interfaces:**
- Consumes: `ColorPresets.all(monetA1: Int, monetA3: Int): List<Preset>` (existing).
- Produces:
  - `enum class ThemeMode { SYSTEM, LIGHT, DARK }`
  - `data class Appearance(val mode: ThemeMode = ThemeMode.SYSTEM, val accent: Int? = null, val floatingBar: Boolean = true, val glass: Boolean = true)`; `accent == null` means Monet.
  - `Appearance.Companion.read(all: Map<String, *>): Appearance`, `fun Appearance.toMap(): Map<String, Any?>` with keys `theme_mode` (enum name), `accent` (Int, absent for Monet), `floating_bar`, `glass`.
  - `fun Appearance.isDark(systemDark: Boolean): Boolean`
  - `val ACCENTS: List<Preset>`: `ColorPresets.all(0, 0)` filtered to `values[Keys.CLOCK_COLOR_MODE] == "custom"` minus the white preset.
  - `object AppearanceStore { fun get(ctx: Context): Appearance; fun set(ctx: Context, a: Appearance) }` over `ctx.getSharedPreferences("appearance", MODE_PRIVATE)`, plus `val flow: StateFlow<Appearance>` updated by `set`.
  - `@Composable fun AppTheme(appearance: Appearance, content: @Composable () -> Unit)`

- [ ] **Step 1: Write the failing tests** in `AppearanceTest`:
  - `defaultsWhenEmpty`: `Appearance.read(emptyMap())` equals `Appearance()`.
  - `roundTrips`: `Appearance(ThemeMode.DARK, 0xFF34C759.toInt(), floatingBar = false, glass = false)` survives `toMap()` then `read()`.
  - `monetHasNoAccentKey`: `Appearance().toMap()` has no non-null `"accent"`.
  - `unknownModeFallsBackToSystem`: `read(mapOf("theme_mode" to "PURPLE")).mode == ThemeMode.SYSTEM`.
  - `isDarkFollowsMode`: SYSTEM follows `systemDark`; LIGHT is false for both; DARK is true for both.
  - `accentsExcludeWhite`: `ACCENTS.none { it.swatch[0] == 0xFFFFFFFF.toInt() }` and `ACCENTS.isNotEmpty()`.
- [ ] **Step 2: Run** the test script; expect the new tests to fail (unresolved references).
- [ ] **Step 3: Implement** `Appearance.kt`.
- [ ] **Step 4: Implement `AppTheme`**: `ThemeController(mode, keyColor = accent?.let(::Color) ?: (if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)).primary, isDark = dark)` where `mode` is `ColorSchemeMode.Light`/`Dark`/`System` for a picked accent and `MonetLight`/`MonetDark`/`MonetSystem` for Monet; wrap `MiuixTheme(controller)`; set status/navigation bar icon appearance from `dark` (as KernelSU's `MiuixKernelSUTheme` does); provide `LocalContentColor` = `MiuixTheme.colorScheme.onBackground`.
- [ ] **Step 5: Run** the test script: all pass.
- [ ] **Step 6: Commit** `feat(app): appearance settings and Miuix theme`.

### Task 3: Actions and feature status

**Files:**
- Create: `app/src/main/java/dev/ntweaks/ui/Actions.kt`
- Create: `app/src/main/java/dev/ntweaks/ui/FeatureStatus.kt`
- Test: `app/src/test/java/dev/ntweaks/ui/FeatureStatusTest.kt`

**Interfaces:**
- Consumes: `Root.run(cmd): Root.Result`, `Fabricated.apply`, `ClockSettings`, `Keys` (existing). Commands and constants are exactly today's `MainActivity` ones (`killall com.android.systemui`, the fabricate command, `cmd overlay enable|disable --user 0 dev.ntweaks.overlay.test`, `cmd overlay list --user 0 dev.ntweaks.overlay.test`, `resetClock`).
- Produces:
  - `object FeatureStatus { fun failed(status: Map<String, *>): List<Pair<String, List<String>>> }`: package to failed hook ids, skipping empty values, sorted by package.
  - `class Actions(private val app: Context)` with `suspend` functions on `Dispatchers.IO`: `restartSystemUi(): Root.Result`, `applyQsColumns(): Root.Result`, `setTestOverlay(on: Boolean): Root.Result`, `testOverlayEnabled(): Boolean?` (null when su fails), `rootGranted(): Boolean` (`id -u` exits 0 and prints `0`); and non-suspend `saveClockPattern(prefs: SharedPreferences, pattern: String): Boolean` (false and nothing saved when non-empty and `!ClockPattern.isValid`), `resetClockOnce(prefs: SharedPreferences)`.
  - `fun suError(r: Root.Result): String` = `"su failed (${r.code}): ${r.out}. Grant root to GoodNoth in KernelSU."`

- [ ] **Step 1: Write the failing tests** in `FeatureStatusTest`:
  - `emptyMeansAllLoaded`: `FeatureStatus.failed(mapOf("com.android.systemui" to ""))` is empty.
  - `listsFailedIdsPerPackage`: `failed(mapOf("b.pkg" to "x,y", "a.pkg" to "z"))` equals `listOf("a.pkg" to listOf("z"), "b.pkg" to listOf("x", "y"))`.
  - `suErrorText`: `suError(Root.Result(1, "denied"))` equals `"su failed (1): denied. Grant root to GoodNoth in KernelSU."`.
- [ ] **Step 2: Run** the test script; expect failures.
- [ ] **Step 3: Implement** `FeatureStatus` and `Actions` (move the bodies out of `MainActivity`; leave `MainActivity` compiling for now).
- [ ] **Step 4: Run** the test script: all pass.
- [ ] **Step 5: Commit** `refactor(app): move root actions and feature status out of MainActivity`.

### Task 4: KernelSU bottom bar

**Files:**
- Create under `app/src/main/java/dev/ntweaks/ui/component/`: `FloatingBottomBar.kt`, `liquid/CombinedBackdrop.kt`, `liquid/InnerShadow.kt`, `liquid/Lens.kt`, `liquid/Vibrancy.kt`, `animation/DampedDragAnimation.kt`, `animation/InteractiveHighlight.kt` copied from `KernelSU-main/manager/app/src/main/java/me/weishu/kernelsu/ui/component/` (same names under `liquid/` and `miuix/animation/`) in `scratchpad/ksu.zip`.
- Create: `app/src/main/java/dev/ntweaks/ui/component/BottomBar.kt`

**Interfaces:**
- Consumes: `Appearance` (Task 2).
- Produces:
  - `FloatingBottomBar(modifier, selectedIndex, onSelected, backdrop: Backdrop, tabsCount, isBlurEnabled, content: @Composable RowScope.((Int) -> Unit) -> Unit)` and `RowScope.FloatingBottomBarItem(selected, onClick, modifier, content)`, unchanged from KernelSU apart from package and imports.
  - `enum class Tab(@StringRes val label: Int, val icon: ImageVector) { HOME, LOCK, SYSTEM, SETTINGS }`; icons from `miuix-icons` matching each meaning (home, lock, phone/device, settings).
  - `@Composable fun BottomBar(selected: Int, onSelect: (Int) -> Unit, backdrop: Backdrop, appearance: Appearance, modifier: Modifier)`: floating bar when `appearance.floatingBar` (with `isBlurEnabled = appearance.glass`, padding 28.dp sides, bottom `8.dp + nav inset` or `28.dp` with no inset, items `defaultMinSize(minWidth = 76.dp)`, label 11.sp single line), else a solid Miuix `NavigationBar` on `MiuixTheme.colorScheme.surface`.

- [ ] **Step 1: Copy** the seven files; change `package` to `dev.ntweaks.ui.component[.liquid|.animation]`; fix imports; keep each file's header comments; replace KernelSU's `isInDarkTheme()` with `!MiuixTheme.colorScheme.background.luminance().let { it > 0.5f }` or an equivalent local helper in `FloatingBottomBar.kt`. Drop nothing else.
- [ ] **Step 2: Implement** `Tab` and `BottomBar` (the floating branch mirrors KernelSU's `BottomBarMiuix`, without badges).
- [ ] **Step 3: Verify** `./gradlew.bat -q assembleDebug` succeeds.
- [ ] **Step 4: Commit** `feat(app): KernelSU floating glass bottom bar`.

### Task 5: App shell, Home and Lock screen

**Files:**
- Modify: `app/src/main/java/dev/ntweaks/ui/MainActivity.kt` (rewrite as `ComponentActivity`)
- Create: `app/src/main/java/dev/ntweaks/ui/screen/HomeScreen.kt`, `LockScreenScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: `AppTheme`, `AppearanceStore` (Task 2), `Actions`, `suError` (Task 3), `BottomBar`, `Tab` (Task 4), `App.addServiceListener` / `removeServiceListener`, `App.service`.
- Produces:
  - `sealed interface Page { data object FeatureStatus : Page; data object About : Page }` (`@Parcelize` or saved by name) and `val pages: SnapshotStateList<Page>` with `open(page)` / Back pops; used by Task 6.
  - `@Composable fun ListPadding(): PaddingValues`: bottom = bar height (floating: 64.dp + its bottom padding; docked: Miuix bar height) + nav inset; every tab's `LazyColumn` uses it as `contentPadding`.
  - `data class ModuleState(val checking: Boolean, val service: XposedService?, val root: Boolean?)` held in the activity and passed down.

- [ ] **Step 1: Strings.** Replace the app's strings with these (keep `app_name`, `xposed_description`):
  - Tabs: `Home`, `Lock screen`, `System`, `Settings`.
  - Status: `Checking the module…`; `Working`; `%1$s %2$s · API %3$d` (framework name, framework version, API); `Module not active`; `Enable GoodNoth in Vector, scope SystemUI and Nothing Wallpaper, then reboot.`; `Root granted`; `Root not granted: grant it to GoodNoth in KernelSU.`
  - Home rows: `Restart SystemUI` / `Reloads the hooks. The lock screen restarts.`; `Feature status` / `Which hooks loaded on this build`.
  - Lock screen card: `Lock screen editor`; `Clock face, widgets and bottom shortcuts are set in Nothing's own editor.`; button `Open Nothing's lock screen editor`.
- [ ] **Step 2: MainActivity.** `enableEdgeToEdge()`; `setContent { AppTheme(appearance) { Scaffold { … } } }` with `appearance` collected from `AppearanceStore.flow`. Inside: `rememberPagerState(pageCount = { 4 })` saved across config changes; `rememberLayerBackdrop { drawRect(surface); drawContent() }` applied with `Modifier.layerBackdrop` to the pager only when floating bar and glass are both on; `BottomBar` overlaid at the bottom; selecting a tab calls `animateScrollToPage`. Register the service listener in `onCreate`, remove it in `onDestroy` (as today); call `actions.resetClockOnce(prefs)` once when prefs become non-null; check `rootGranted()` once at start.
- [ ] **Step 3: HomeScreen.** Miuix `TopAppBar`/`LargeTopAppBar` titled `GoodNoth`; the status card (the only large card; accent container when working, `errorContainer` when not active, neutral while checking) with the status strings and root line; then a Miuix card of two arrow rows: Restart SystemUI (runs `actions.restartSystemUi()`, row disabled while running, `suError` shown via Miuix toast/snackbar on failure) and Feature status (`open(Page.FeatureStatus)`).
- [ ] **Step 4: LockScreenScreen.** One card with the three Lock screen strings; the button starts `Intent().setClassName("com.nothing.wallpaper", "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity")`; it is disabled with the "Module not active" text under it when `service == null`.
- [ ] **Step 5: Verify** build, then the test script.
- [ ] **Step 6: Device check** (check the user isn't using the phone first). First take the settings snapshot described in Task 7 step 1. Then install, open the app. Record: launch shows Home with Working and the framework line within a second; tap and swipe to every tab; open Nothing's editor from Lock screen then come back; scroll Home to the end and confirm the Feature status row sits fully above the floating bar; rotate (or toggle dark mode) while on System and confirm System is still selected. Kill and restart only the app process while it's open (`am kill dev.ntweaks` from another app, then reopen) and confirm Home goes from Checking to Working.
- [ ] **Step 7: Commit** `feat(app): Miuix shell with Home and Lock screen tabs`.

### Task 6: System, Settings, Feature status, About

**Files:**
- Create: `app/src/main/java/dev/ntweaks/ui/screen/SystemScreen.kt`, `SettingsScreen.kt`, `FeatureStatusScreen.kt`, `AboutScreen.kt`
- Modify: `MainActivity.kt` (route tabs 3 and 4, the `Page`s), `strings.xml`
- Delete: `app/src/main/java/dev/ntweaks/ui/M3.kt`, `app/src/main/res/layout/activity_main.xml`, drawables only `M3`/the old activity used (check with grep before deleting)

**Interfaces:**
- Consumes: everything from Tasks 2 to 5.

- [ ] **Step 1: Strings.**
  - System: header `Status bar`; row `Clock format`, summary the pattern or `Nothing's clock`; dialog title `Status bar clock format`, field hint `For example HH:mm:ss or EEE h:mm. Leave empty for Nothing's clock.`, error `That isn't a valid date pattern.`, buttons `Save` / `Cancel`. Header `Quick Settings`; row `Six columns in the split shade` / `Adds a SystemUI overlay. Applies right away.`; toast `Applied`. Header `Developer`; switch `Test overlay` / `Taller Quick Settings tiles, for testing overlays`.
  - Settings: header `Appearance`; `Theme` with options `Follow system`, `Light`, `Dark`; `Accent colour` with `Wallpaper (Monet)` then the `ACCENTS` labels; switch `Floating bar` / `Off docks the bar to the bottom edge`; switch `Glass on the bar` / `Blur and lens effect behind the floating bar`, disabled when Floating bar is off. Header `About`; row `About GoodNoth`.
  - Feature status: title `Feature status`; loading `Reading hook status…`; all loaded `All hooks loaded on this build.`; failed header `These hooks didn't load on this build:`.
  - About: title `About GoodNoth`; `Version %1$s`; `Licensed under GPL-3.0.`; `Floating bar and glass effects adapted from KernelSU (GPL-3.0).`; `Interface built with Miuix (Apache-2.0).`
- [ ] **Step 2: SystemScreen.** Miuix preference rows (`miuix-preference` arrow/switch rows). Clock format opens a Miuix dialog with a text field; Save calls `actions.saveClockPattern`; false shows the error under the field and keeps the dialog open. The row is disabled with the "Module not active" summary when `service == null`. The Quick Settings row and Test overlay switch run their `Actions`, disable while running, show `suError` on failure; the switch starts disabled until `testOverlayEnabled()` answers and stays disabled if it returns null.
- [ ] **Step 3: SettingsScreen.** Theme and Accent as Miuix dropdown/select rows; swatches show the accent colour; each change calls `AppearanceStore.set`, and the whole app re-themes immediately. About row opens `Page.About`.
- [ ] **Step 4: FeatureStatusScreen.** Reads `getSharedPreferences("status", MODE_PRIVATE).all` off the main thread; loading text until read; then the all-loaded text or one Miuix card per package listing its failed ids. Back arrow in the top bar and system Back both close it.
- [ ] **Step 5: AboutScreen.** Version from `BuildConfig.VERSION_NAME`; the three lines; no links that go nowhere.
- [ ] **Step 6: Delete** the old view UI files listed above; verify build and the test script.
- [ ] **Step 7: Device check.** Record each: clock format valid (`HH:mm:ss`) saves and the summary updates; invalid (`HH:mm:qq`) shows the error and keeps the dialog; empty saves and shows `Nothing's clock`; Quick Settings row shows Applied; Test overlay toggles and matches `cmd overlay list`; Theme Light/Dark/System re-themes live; a picked accent and back to Monet; Floating bar off shows the docked bar and Glass disables; Glass off gives a solid floating bar; About and Feature status open and Back closes them; every tab's last row scrolls above the bar. Read the code paths for service == null and su failure and note that they show the specified texts (not triggered on the device, as the spec says). Put back the clock format and overlay states you changed.
- [ ] **Step 8: Commit** `feat(app): System and Settings tabs, Feature status and About pages`.

### Task 7: Hooks check and antislop Delivery Gate

**Files:** none changed unless a check fails.

- [ ] **Step 1: Compare the snapshot** taken at Task 5 step 6 (`settings get secure goodnoth_clock`, `settings get secure goodnoth_expand_clock`, the status bar clock pattern and test overlay state) with the current values; report `SAME` or each difference and undo test changes.
- [ ] **Step 2: Hooks still load.** Restart SystemUI once (`su -c 'killall com.android.systemui'`), wake, and confirm logcat has `NTweaks` `place lock` from SystemUI. Screen off afterwards.
- [ ] **Step 3: Contrast (R-25, R-34).** Screenshot every tab in light and dark, plus the floating bar over a light page and a dark page. Sample text/background pairs (row title, summary, status card text, bar label, selected bar label, dialog text) and check each with antislop's contrast checker (`contrast-check.py` from the `antislop-human` skill folder): 4.5:1 for normal text, 3:1 for 18sp+. Fix any failure in `AppTheme`/the screen, not by hand-picking colours per pixel.
- [ ] **Step 4: Large font.** Set `settings put system font_scale 1.3`, screenshot every tab and the bar, confirm nothing clips or overlaps, then restore the previous `font_scale` value.
- [ ] **Step 5: Keyboard (R-32).** Drive with `adb shell input keyevent` (`TAB`, `DPAD_*`, `ENTER`, `BACK`) through each tab: every row, switch, the bar items and the dialog buttons get a visible focus outline and activate with Enter; Back closes the dialog and pages. Add a focus indication where Miuix shows none.
- [ ] **Step 6: Delivery Gate.** Write the full antislop PASS/FAIL report (Blocks 1 to 4 of the core gate plus the UI skill checklist), every PASS with evidence from steps 2 to 5 and Task 5/6 device checks. Any FAIL is fixed and the gate re-run before reporting to the user.
- [ ] **Step 7: Commit** any fixes `fix(app): <what the gate caught>`.
