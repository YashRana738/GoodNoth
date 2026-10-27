# NTweaks Foundation + Clock Faces Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the NTweaks LSPosed module app plus KSU overlay module (Phase 0), then the clock faces feature (Phase 1): unlocked Nothing faces, Dot Seconds and Depth faces, and custom colour/alpha/Monet for every face.

**Architecture:** One Gradle build produces the module APK (settings UI, root helper, libxposed API 102 hooks running in `com.android.systemui` and `com.nothing.wallpaper`) and a KSU zip with overlay APKs. Pure logic (clock pattern, colour resolution, face-list merge, dot count) lives in plain Kotlin with JVM unit tests. Hooks are verified on the phone over adb.

**Tech Stack:** Kotlin, AGP 9.4.1, Gradle 9.8.2, JDK 21, SDK 36 (compile/min/target), `io.github.libxposed:api:102.0.0` (compileOnly), `io.github.libxposed:service:102.0.0`, `androidx.preference:preference:1.2.1`, JUnit 4.

**Specs:** `docs/superpowers/specs/2026-10-27-ntweaks-foundation-design.md`, `docs/superpowers/specs/2026-10-27-ntweaks-clock-faces-design.md`. Research: `docs/research/2026-10-27-nos-clock-faces.md`.

## Global Constraints

- Package `dev.ntweaks`. Debug-signed builds.
- Never write to a real partition. Root is used only for `cmd overlay`, `settings put secure lock_screen_custom_clock_face`, `killall com.android.systemui`.
- Gradle runs on JDK 21: `gradle.properties` sets `org.gradle.java.home=C:\\Users\\Luke\\AppData\\Local\\Programs\\Java\\jdk-21.0.12.1+1`.
- `META-INF/xposed/module.prop`: `minApiVersion=101`, `targetApiVersion=102`, `staticScope=true`, `autoHotReload=true`. `scope.list`: `com.android.systemui`, `com.nothing.wallpaper`.
- Hooks use the API 102 style only: `hook(executable).intercept { chain -> … chain.proceed() }`.
- Every hook installs inside its feature's `runCatching`. A failure disables that feature only. A renderer exception falls back to the original draw for that frame.
- Remote prefs group name: `settings`. Pref keys and face IDs live only in `dev.ntweaks.Keys` and are shared by app and hooks.
- Face IDs we add: `NDOT`, `LONDON_UG`, `NTWEAKS_NTYPE_CLASSIC`, `QUICKLOOK`, `NTWEAKS_DOT_SECONDS`, `NTWEAKS_DEPTH`, plus `NSEGMENTS` and `OLD_QUICKLOOK` when a build doesn't list them.
- Colour prefs: `clock_color_mode` (`default`|`custom`|`monet`, default `default`), `clock_color` (ARGB int, default `0xFFFFFFFF`), `clock_alpha` (0–100, default 100), `clock_color_aod` (`follow`|`white`, default `white`), `depth_weight` (100–900, default 400).
- Device commands go through `adb shell su <<'EOF' … EOF` (quoting with `su -c` breaks). The phone drops off adb after a reboot until it's unlocked.
- The PC has 15 GB RAM: never run jadx above `-Xmx3g -j 2`.

## Review Focus

1. **Module enabled but app never opened since boot.** Hooks must still read prefs (remote prefs are served by Vector, not the app) and fall back to stock when a key is missing. Pinned by Task 2's check: `adb reboot`, don't open the app, and the clock pattern still applies.
2. **A selected NTweaks face after the module is disabled.** Both providers fall back to NTYPE_16B for unknown IDs, so the lock screen must show NType, not a blank area. Pinned in Task 12, step 4.
3. **A face that draws with neither pure white nor pure black** (e.g. Graphic's grey accents). The recolour must leave non-white/black colours alone, not flatten them. Pinned by `ColorResolverTest.nonMonochromeUntouched` in Task 6.
4. **Invalid hex input or a 12-hour system clock.** The colour dialog must reject a malformed hex without crashing. Dot Seconds and Depth must follow the system 12/24-hour setting. Pinned in Task 6 (`parseHex` tests) and Task 9 (`timeText` test).
5. **The Wallpaper app updated with new obfuscated names.** The locator must fail cleanly: the picker shows only Nothing's faces, SystemUI keeps working, and the app reports `clock_wallpaper` as unsupported. Pinned in Task 7, step 5 (simulate by locating a wrong tag).

---

## File Structure

```
settings.gradle.kts, build.gradle.kts, gradle.properties, gradlew(.bat), gradle/wrapper/*
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/resources/META-INF/xposed/{module.prop,scope.list,java_init.list}
app/src/main/res/xml/{prefs_root.xml,prefs_clock.xml}, res/layout/dialog_color.xml, res/values/strings.xml
app/src/main/java/dev/ntweaks/
  Keys.kt                 pref keys, face IDs, feature IDs, broadcast action
  App.kt                  XposedService listener, exposes remote prefs
  Root.kt                 su runner
  StatusReceiver.kt       stores failed feature IDs from hooked processes
  ui/MainActivity.kt      hosts fragments, inactive banner, toolbar actions
  ui/RemotePrefsStore.kt  PreferenceDataStore over remote prefs
  ui/SettingsFragment.kt  root + clock preference screens
  ui/ColorDialog.kt       HSV sliders + hex + preview
  ui/FaceListFragment.kt  face list with Set button
  clock/ClockPattern.kt   (pure) status bar pattern validate/format
  clock/ColorResolver.kt  (pure) colour resolution + hex parsing
  clock/FaceList.kt       (pure) face ID merge
  clock/DotSeconds.kt     (pure) lit-dot count, time text
  hook/ModuleMain.kt      XposedModule entry, per-package feature lists
  hook/Features.kt        Feature type, runAll, status broadcast
  hook/StatusBarClock.kt  Phase 0 demo feature
  hook/clock/ClockEnv.kt        resolves provider/base view/metadata classes per app
  hook/clock/FaceListHook.kt    getClocks append
  hook/clock/FaceCreateHook.kt  createClock routing, inflate swap, view tagging
  hook/clock/FaceDrawHook.kt    onDraw override + recolour + live invalidate, onMeasure for Depth
  hook/clock/DepthOverlapHook.kt
  render/DotSecondsRenderer.kt
  render/DepthRenderer.kt
app/src/test/java/dev/ntweaks/clock/{ClockPatternTest,ColorResolverTest,FaceListTest,DotSecondsTest}.kt
app/src/test/java/dev/ntweaks/hook/FeaturesTest.kt
overlays/test/{build.gradle.kts, src/main/AndroidManifest.xml, src/main/res/values/dimens.xml}
ksu/{module.prop, customize.sh}
```

---

# Phase 0 — Foundation

### Task 1: Buildable module skeleton, loaded by Vector into SystemUI

**Files:** Create every root Gradle file, `app/build.gradle.kts`, `AndroidManifest.xml`, the three `META-INF/xposed` files, `Keys.kt`, `App.kt`, `ui/MainActivity.kt` (empty screen for now), `hook/ModuleMain.kt`.

**Interfaces:**
- Produces: `class ModuleMain : XposedModule()` (listed in `java_init.list` as `dev.ntweaks.hook.ModuleMain`). `object Keys { const val TAG = "NTweaks"; const val PREFS_GROUP = "settings" }`. `App.service: XposedService?` plus `App.addServiceListener((XposedService?) -> Unit)`.

- [ ] **Step 1:** Generate the wrapper: `"$LOCALAPPDATA/Programs/gradle-9.8.2/bin/gradle.bat" wrapper --gradle-version 9.8.2` (with `JAVA_HOME` set to JDK 21). Write `settings.gradle.kts` (repos `google()`, `mavenCentral()`; include `:app`), root `build.gradle.kts` (`com.android.application` 9.4.1 `apply false`), and `gradle.properties` (JDK path from Global Constraints, `android.useAndroidX=true`).
- [ ] **Step 2:** `app/build.gradle.kts`: namespace `dev.ntweaks`, compile/min/target SDK 36, Java 21. Release `isMinifyEnabled = false` (personal build; avoids keeping hook classes). `packaging.resources.merges += "META-INF/xposed/*"`. Dependencies as in Tech Stack, plus `testImplementation("junit:junit:4.13.2")`.
- [ ] **Step 3:** `ModuleMain.onPackageLoaded(param)` logs `"loaded ${param.packageName}"` via `log(Log.INFO, Keys.TAG, …)`. `App.onCreate` registers `XposedServiceHelper` as in the libxposed example.
- [ ] **Step 4:** Run `./gradlew :app:assembleDebug`. Expected: `BUILD SUCCESSFUL`, `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] **Step 5:** Install and enable on the phone:
  ```
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb shell su <<'EOF'
  /data/adb/lspd/cli modules --help
  EOF
  ```
  Use the CLI's enable and scope subcommands (discover the exact syntax from `--help`) to enable `dev.ntweaks` with scope `com.android.systemui` and `com.nothing.wallpaper`. Then `killall com.android.systemui`.
- [ ] **Step 6:** Verify: `/data/adb/lspd/cli log` (or `logcat -s NTweaks`) shows `loaded com.android.systemui`. Record the exact CLI commands in `docs/research/2026-10-27-nos-clock-faces.md` under a "Dev loop" heading.
- [ ] **Step 7:** Commit `feat: module skeleton loaded by Vector`.

### Task 2: Feature runner with status reporting, plus the status bar clock pattern feature

**Files:** Create `hook/Features.kt`, `hook/StatusBarClock.kt`, `clock/ClockPattern.kt`, `StatusReceiver.kt`. Tests: `FeaturesTest.kt`, `ClockPatternTest.kt`. Modify `ModuleMain.kt`, `AndroidManifest.xml` (receiver), `Keys.kt`.

**Interfaces:**
- Produces: `class Feature(val id: String, val install: () -> Unit)`. `fun runAll(features: List<Feature>, log: (String, Throwable) -> Unit): List<String>` returns failed IDs. `Keys.ACTION_STATUS = "dev.ntweaks.STATUS"`, extras `pkg: String`, `failed: Array<String>`. `Keys.SB_CLOCK_PATTERN = "sb_clock_pattern"`. `object ClockPattern { fun isValid(p: String): Boolean; fun hasSeconds(p: String): Boolean; fun format(p: String, t: java.util.Date, locale: java.util.Locale): String? }`. `format` returns null for blank or invalid patterns.
- Feature IDs: `sb_clock`, and debug-only `debug_bogus`.

- [ ] **Step 1: Failing tests.**
  ```kotlin
  @Test fun runAllCollectsFailures() {
      val failed = runAll(listOf(Feature("ok") {}, Feature("bad") { error("x") }), log = { _, _ -> })
      assertEquals(listOf("bad"), failed)
  }
  @Test fun pattern() {
      assertTrue(ClockPattern.isValid("HH:mm:ss")); assertFalse(ClockPattern.isValid("HH:mm 'x"))
      assertTrue(ClockPattern.hasSeconds("h:mm:ss a")); assertFalse(ClockPattern.hasSeconds("EEE h:mm"))
      assertNull(ClockPattern.format("", Date(0), Locale.US))
      assertEquals("00:00", ClockPattern.format("HH:mm", Date(0), Locale.US))  // @Before: TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
  }
  ```
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement `runAll` and `ClockPattern` (`java.text.SimpleDateFormat`; seconds means an unquoted `s` is in the pattern). In `ModuleMain.onPackageLoaded`, build the per-package feature list, call `runAll`, and send the status broadcast to package `dev.ntweaks` from the first `Application` context, obtained by hooking `Application.onCreate` once via `intercept` → `proceed()` then send. `StatusReceiver` stores `failed` per `pkg` in the app's local SharedPreferences `status`.
- [ ] **Step 4:** `StatusBarClock.install(classLoader, prefs)`: intercept `com.android.systemui.statusbar.policy.Clock.getSmallTime()`. After `proceed()`, if `ClockPattern.format(...)` is non-null, return it as `CharSequence`. Track instances in a `WeakHashMap<Any, Unit>`. A prefs listener on `SB_CLOCK_PATTERN` sets field `mShowSeconds` to `hasSeconds` and calls `updateClock()` on each instance (posted to its main looper).
- [ ] **Step 5:** Tests pass (`./gradlew :app:testDebugUnitTest`). Install, `killall com.android.systemui`, and set the pref through a temporary debug path (Task 3 adds the UI; for now write it from `App.onCreate` when `BuildConfig.DEBUG`, removed in Task 3). Screenshot: the status bar clock shows `HH:mm:ss` ticking. Then `adb reboot`, unlock, and **don't open the app**: the pattern still applies (Review Focus 1). `debug_bogus` (resolves `dev.ntweaks.DoesNotExist`) shows up in `adb shell run-as dev.ntweaks cat shared_prefs/status.xml`, and SystemUI is still running.
- [ ] **Step 6:** Commit `feat: feature runner, status reporting, status bar clock pattern`.

### Task 3: Settings UI, remote prefs store, root helper

**Files:** Create `Root.kt`, `ui/RemotePrefsStore.kt`, `ui/SettingsFragment.kt`, `res/xml/prefs_root.xml`, `res/values/strings.xml`. Modify `ui/MainActivity.kt` and `App.kt` (drop the debug pref write).

**Interfaces:**
- Consumes: `App.service`, `Keys`.
- Produces: `object Root { fun run(cmd: String): Result }` with `data class Result(val code: Int, val out: String)`. `class RemotePrefsStore(prefs: SharedPreferences) : PreferenceDataStore`, implementing get/put for String, Int, Boolean. `prefs_root.xml` has a "Status bar clock pattern" `EditTextPreference` (key `sb_clock_pattern`, validated with `ClockPattern.isValid` in `setOnPreferenceChangeListener`) and a "Clock faces" entry that opens `prefs_clock.xml` (an empty screen until Task 11).

- [ ] **Step 1:** `MainActivity`: if `App.service == null`, show a banner "NTweaks isn't active in Vector — enable it and scope SystemUI + Nothing Wallpaper" and disable the fragment's preferences. Otherwise call `preferenceManager.preferenceDataStore = RemotePrefsStore(service.getRemotePreferences(Keys.PREFS_GROUP))`. Toolbar menu: "Restart SystemUI" (`Root.run("killall com.android.systemui")`, shows a snackbar with output when `code != 0`) and "Feature status" (dialog listing `status` prefs, "All features active" when empty).
- [ ] **Step 2:** Build and install. Verify on the phone: set the pattern to `EEE h:mm` in the app, and the status bar updates within a second without a restart. Enter `HH:mm 'x`: rejected with a toast, pref unchanged. "Feature status" lists `debug_bogus` on debug builds.
- [ ] **Step 3:** Commit `feat: settings UI over remote prefs, root helper`.

### Task 4: KSU module with test overlay, overlay toggle, fabricated overlay

**Files:** Create `overlays/test/*`, `ksu/module.prop` (`id=ntweaks`, `name=NTweaks Overlays`, `version=0.1`, `versionCode=1`, `author=nickg`, `description=Systemless overlays for NTweaks`), `ksu/customize.sh` (`ui_print "- NTweaks overlays $(grep_prop version $TMPDIR/module.prop)"`). Modify `settings.gradle.kts`, root `build.gradle.kts` (`packageKsuModule`), `prefs_root.xml`, `SettingsFragment.kt`.

**Interfaces:**
- Produces: overlay package `dev.ntweaks.overlay.test`, target `com.android.systemui`, `isStatic="false"`, `priority="1"`, `res/values/dimens.xml` `<dimen name="qs_tile_height">96dp</dimen>`. Gradle task `packageKsuModule` (depends on `:overlays:test:assembleRelease`, debug-signed) writes `build/ntweaks-ksu.zip` containing `module.prop`, `customize.sh`, `system/product/overlay/NTweaksTest/NTweaksTest.apk`. Prefs (app-local, not remote): switch "Test overlay (tall QS tiles)" runs `cmd overlay enable|disable --user 0 dev.ntweaks.overlay.test`. Button "Fabricate: QS corner radius 8dp" runs `cmd overlay fabricate --target com.android.systemui --name ntweaks_qs_corner_radius com.android.systemui:dimen/qs_corner_radius 0x05 <8dp complex>` and then enables the result.

- [ ] **Step 1:** Run `./gradlew packageKsuModule`. Expected: `build/ntweaks-ksu.zip`, and `unzip -l` shows the APK at the path above.
- [ ] **Step 2:** Install: `adb push build/ntweaks-ksu.zip /data/local/tmp/` then `/data/adb/ksud module install /data/local/tmp/ntweaks-ksu.zip`, then reboot. Verify `cmd overlay list | grep ntweaks` shows `[ ] dev.ntweaks.overlay.test` (Hybrid Mount risk check). If it's absent, stop and report. That's the spec's open risk, and the fallback needs a decision.
- [ ] **Step 3:** Toggle on in the app. `cmd overlay lookup com.android.systemui com.android.systemui:dimen/qs_tile_height` → `96.0dp`. Toggle off → `72.0dp`.
- [ ] **Step 4:** Tap Fabricate. `cmd overlay lookup … dimen/qs_corner_radius` → `8.0dp`. Record the fabricated overlay's ID from `cmd overlay list`. Reboot and check it again. If it doesn't persist, add a `BOOT_COMPLETED` receiver that reapplies it, and note this in the research doc.
- [ ] **Step 5:** Commit `feat: KSU overlay module, overlay toggle, fabricated overlay`.

---

# Phase 1 — Clock faces

### Task 5: Clock environment resolution in both processes

**Files:** Create `hook/clock/ClockEnv.kt`. Modify `ModuleMain.kt`, `Keys.kt`.

**Interfaces:**
- Produces:
  ```kotlin
  class ClockEnv(val provider: Class<*>, val baseView: Class<*>, val classLoader: ClassLoader)
  object ClockEnvLocator {
      fun systemUi(cl: ClassLoader): ClockEnv      // provider = com.nothing.systemui.shared.clocks.NTClockProvider
      fun wallpaper(module: XposedModule, cl: ClassLoader, onReady: (ClockEnv) -> Unit) // Log.d("NTClockProvider","init") → caller class from stack
  }
  ```
  `baseView` is `Class.forName("com.nothing.systemui.shared.clocks.view.GeneralClockView", false, cl).superclass`.
  Feature IDs: `clock_list`, `clock_create`, `clock_draw`, `clock_depth`. In the Wallpaper process the whole set is wrapped by `clock_wallpaper`.
- [ ] **Step 1:** Implement. The wallpaper locator intercepts `android.util.Log.d(String, String)`. When `args[0] == "NTClockProvider" && args[1] == "init"`, it takes the first stack frame whose method is `<init>`, loads that class, unhooks itself (`HookHandle.unhook()`), and calls `onReady` synchronously, which installs the clock hooks before the constructor returns.
- [ ] **Step 2:** Temporary log in `onReady`: `"clock env ${provider.name} base=${baseView.name}"`. Install, force-stop `com.nothing.wallpaper`, and open the picker (`am start -a nothing.intent.action.SET_WALLPAPER -n com.nothing.wallpaper/.picker.lockscreen.ui.LockScreenPreviewActivity`). The log shows `d6.e` and `…view.D`. The SystemUI log shows `NTClockProvider` and `NTClockView`.
- [ ] **Step 3:** Commit `feat: locate clock classes in SystemUI and Nothing Wallpaper`.

### Task 6: Pure clock logic — colour resolution, face list merge, dot count

**Files:** Create `clock/ColorResolver.kt`, `clock/FaceList.kt`, `clock/DotSeconds.kt` and the three test files.

**Interfaces:**
- Produces:
  ```kotlin
  data class ColorPrefs(val mode: String, val color: Int, val alpha: Int, val aod: String)
  object ColorResolver {
      fun resolve(p: ColorPrefs, nothingColor: Int, regionDark: Boolean, dozing: Boolean, monetDark: Int, monetLight: Int): Int
      fun recolor(p: ColorPrefs, original: Int, regionDark: Boolean, dozing: Boolean, monetDark: Int, monetLight: Int): Int // only rewrites 0xFFFFFFFF / 0xFF000000
      fun parseHex(s: String): Int?   // "#RRGGBB" or "#AARRGGBB", case-insensitive, null if malformed
  }
  object FaceList {
      val EXTRA = listOf("NDOT","LONDON_UG","NTWEAKS_NTYPE_CLASSIC","QUICKLOOK","NTWEAKS_DOT_SECONDS","NTWEAKS_DEPTH","NSEGMENTS","OLD_QUICKLOOK")
      val LAYOUT_FOR = mapOf("NDOT" to "clock_ndot","LONDON_UG" to "clock_london_ug","NTWEAKS_NTYPE_CLASSIC" to "clock_ntype","QUICKLOOK" to "clock_quick_look","NSEGMENTS" to "clock_nsegments","OLD_QUICKLOOK" to "clock_old_quick_look")
      val CUSTOM = setOf("NTWEAKS_DOT_SECONDS","NTWEAKS_DEPTH")
      fun missing(existing: List<String>): List<String>   // EXTRA minus existing, order kept
  }
  object DotSeconds {
      fun litCount(second: Int): Int                     // second 0..59 → 1..60
      fun timeText(hour: Int, minute: Int, is24: Boolean): String  // "08:35", "8:35"
  }
  ```
- [ ] **Step 1: Failing tests** (spec values):
  ```kotlin
  val custom = ColorPrefs("custom", 0xFFFF0000.toInt(), 60, "white")
  @Test fun defaultKeepsNothing() = assertEquals(WHITE, ColorResolver.resolve(ColorPrefs("default", 0, 100, "white"), WHITE, true, false, M_D, M_L))
  @Test fun customWithAlpha() = assertEquals(0x99FF0000.toInt(), ColorResolver.resolve(custom, WHITE, true, false, M_D, M_L))
  @Test fun aodWhiteOverridesCustom() = assertEquals(0x99FFFFFF.toInt(), ColorResolver.resolve(custom, WHITE, true, true, M_D, M_L))
  @Test fun aodFollow() = assertEquals(0x99FF0000.toInt(), ColorResolver.resolve(custom.copy(aod = "follow"), WHITE, true, true, M_D, M_L))
  @Test fun monetByRegion() { /* dark region → M_D, light → M_L, alpha 100 → opaque */ }
  @Test fun nonMonochromeUntouched() = assertEquals(0xFF808080.toInt(), ColorResolver.recolor(custom, 0xFF808080.toInt(), true, false, M_D, M_L))
  @Test fun parseHex() { assertEquals(0xFFFF0000.toInt(), ColorResolver.parseHex("#ff0000")); assertNull(ColorResolver.parseHex("#ff00")); assertNull(ColorResolver.parseHex("red")) }
  @Test fun missingFaces() = assertEquals(listOf("LONDON_UG","NTWEAKS_NTYPE_CLASSIC","QUICKLOOK","NTWEAKS_DOT_SECONDS","NTWEAKS_DEPTH","NSEGMENTS"), FaceList.missing(listOf("DEFAULT","NDOT","OLD_QUICKLOOK")))
  @Test fun litCount() { assertEquals(1, DotSeconds.litCount(0)); assertEquals(60, DotSeconds.litCount(59)) }
  @Test fun timeText() { assertEquals("08:35", DotSeconds.timeText(8,35,true)); assertEquals("8:35", DotSeconds.timeText(20,35,false)); assertEquals("12:05", DotSeconds.timeText(0,5,false)) }
  ```
  Alpha rule: the final alpha is `round(255 * alpha / 100)` and replaces the colour's own alpha (60 → `0x99`).
- [ ] **Step 2:** Run the tests and watch them fail. **Step 3:** Implement. **Step 4:** Run the tests and watch them pass.
- [ ] **Step 5:** Commit `feat: pure clock colour, face list and dot logic`.

### Task 7: Face list hook — unlocked and new IDs appear in the picker

**Files:** Create `hook/clock/FaceListHook.kt`. Modify `ModuleMain.kt`.

**Interfaces:**
- Consumes: `ClockEnv`, `FaceList.missing`.
- Produces: `object FaceListHook { fun install(m: XposedModule, env: ClockEnv) }`, plus a reflection helper reused by Task 8: `fun stringField(o: Any): String?` (value of the first declared `String` field) and `fun newLike(template: Any, id: String): Any`. `newLike` calls the declared constructor whose parameter types equal the template's non-static declared field types in order, passing the template's field values with field 0 replaced by `id`.
- [ ] **Step 1:** Intercept `provider.getClocks()`. After `proceed()`, take the result list, compute `missing(list.map(::stringField))`, and append `newLike(list[0], id)` for each. Return a new `ArrayList`.
- [ ] **Step 2:** Install, killall SystemUI, force-stop the Wallpaper app, and open the picker. Swipe through the Clock Style list: 15 entries. Snapshots of the new entries render as NType for now.
- [ ] **Step 3:** Check SystemUI's registry also knows the IDs: `settings put secure lock_screen_custom_clock_face '{"clockId":"NDOT","metadata":{"appliedTimestamp":1},"axes":[]}'`. The lock screen doesn't fall back with a "did not register" log (`logcat -d | grep -i ClockRegistry`). Restore afterwards: `{"clockId":"DEFAULT","metadata":{"appliedTimestamp":1787045216687},"axes":[]}`.
- [ ] **Step 4:** Commit `feat: list unlocked and NTweaks faces in both providers`.
- [ ] **Step 5 (Review Focus 5):** Temporarily change the locator tag to `"NTClockProviderX"`. The picker shows Nothing's 9 faces, the lock screen still works, and Feature status lists `clock_wallpaper`. Revert.

### Task 8: Face creation — layout swap and view tagging

**Files:** Create `hook/clock/FaceCreateHook.kt`.

**Interfaces:**
- Consumes: `ClockEnv`, `FaceList.LAYOUT_FOR`, `FaceList.CUSTOM`, `stringField`.
- Produces: `object FaceCreateHook { val faceOf: java.util.WeakHashMap<android.view.View, String>; val liveViews: MutableSet<android.view.View> /* Collections.newSetFromMap(WeakHashMap()) */; fun install(m: XposedModule, env: ClockEnv) }`. `faceOf` holds only `CUSTOM` IDs. `liveViews` holds every base clock view constructed.
- [ ] **Step 1:** Intercept `provider.createClock(settings)`. Set a `ThreadLocal<String?> pending = stringField(settings)` if it's in `EXTRA`, then `try { proceed() } finally { pending.remove() }`.
- [ ] **Step 2:** Intercept `LayoutInflater.inflate(int, ViewGroup, boolean)`. When `pending` is in `LAYOUT_FOR` and `resources.getResourceEntryName(args[0]) == "clock_ntype_16b"`, proceed with `args[0]` replaced by `getIdentifier(LAYOUT_FOR[id], "layout", context.packageName)`. A zero identifier means proceed unchanged.
- [ ] **Step 3:** Intercept every declared constructor of `env.baseView`. After `proceed()`, add `thisObject` to `liveViews`, and if `pending` is in `CUSTOM`, record `faceOf[thisObject] = pending`.
- [ ] **Step 4:** Verify in the picker that the NDot, London UG, NType classic and Quick Look snapshots look different from NType 16B. Set each through `settings put` (as in Task 7, step 3): the lock screen and AOD (`input keyevent KEYCODE_SLEEP`, screenshot after 3 s) show that face. Restore `DEFAULT`.
- [ ] **Step 5:** Commit `feat: route unlocked faces to their layouts, tag NTweaks face views`.

### Task 9: Draw hook, recolour, and both renderers

**Files:** Create `hook/clock/FaceDrawHook.kt`, `render/DotSecondsRenderer.kt`, `render/DepthRenderer.kt`.

**Interfaces:**
- Consumes: `FaceCreateHook.faceOf`, `ColorResolver`, `DotSeconds`, `Keys` colour prefs, remote prefs.
- Produces:
  ```kotlin
  class FaceState(val now: java.util.Calendar, val is24: Boolean, val dozing: Boolean, val regionDark: Boolean)
  interface FaceRenderer { fun draw(canvas: android.graphics.Canvas, w: Int, h: Int, s: FaceState, color: Int) }
  class DotSecondsRenderer(typeface: android.graphics.Typeface) : FaceRenderer  // Typeface.createFromFile("/system/fonts/Ndot-57.otf")
  class DepthRenderer(weight: Int) : FaceRenderer  // Typeface.Builder("/system/fonts/RobotoFlex-Regular.ttf").setFontVariationSettings("'wdth' 25, 'wght' $weight, 'opsz' 144")
  object FaceDrawHook { fun install(m: XposedModule, env: ClockEnv, prefs: SharedPreferences) }
  ```
- [ ] **Step 1:** Base-view state, read by reflection on `env.baseView` declared fields: `dozing` = the boolean field written by `onDozeChanged`, `regionDark` = the `Boolean` field written by `onThemeChanged`. Pick the fields by type plus the field set inside those methods. Verify the choice once with a Frida or `log` dump of field values while toggling AOD, and record the field names in the research doc.
- [ ] **Step 2:** Intercept `env.baseView.onDraw(Canvas)`:
  - If tagged, build `FaceState` and call the renderer (cached per face ID, recreated when `depth_weight` changes) inside `runCatching`. On failure, log once and `proceed()`. Don't proceed after a successful custom draw.
  - For Dot Seconds, when `!dozing`, `postInvalidateDelayed(1000 - now % 1000)`.
  - If not tagged, set a `ThreadLocal<Boolean> drawingFace` around `proceed()`.
- [ ] **Step 3:** Intercept `Paint.setColorFilter(ColorFilter)` and `Paint.setColor(int)`. Only when `drawingFace` is set: for a `PorterDuffColorFilter`, read its colour (`getColor()` hidden API, so reflect on field `mColor`) and replace the filter or int with `ColorResolver.recolor(...)`. Monet colours come from `context.getColor(android.R.color.system_accent1_200)` and `system_accent1_600`.
- [ ] **Step 4:** Intercept `env.baseView.onMeasure(int, int)`. For Depth-tagged views, after `proceed()`, call `setMeasuredDimension(measuredWidth, (measuredHeight * 1.8f).toInt())` (a protected method, so reflect).
- [ ] **Step 5:** A prefs listener on colour keys or `depth_weight` posts `invalidate()` to each view in `FaceCreateHook.liveViews`.
- [ ] **Step 6:** Verify on the phone, with prefs set through the app once Task 11 exists, or with a temporary debug write before that:
  - Spec check 3: Dot Seconds lights one more dot per second on the lock screen (two screenshots 2 s apart) and hides the dots on AOD.
  - Spec check 5: custom red at 60% shows on NType 16B, NDot 16B, Dot Seconds and Depth. Monet follows a wallpaper change. AOD stays white by default.
  - Spec check 6: a colour change shows within 1 s.
  - Graphic's grey accents stay grey (Review Focus 3). Set the system to 12-hour and confirm Dot Seconds and Depth show `h:mm` (Review Focus 4).
  - Record in the research doc any Nothing face that doesn't recolour.
- [ ] **Step 7:** Commit `feat: NTweaks face renderers and recolour for all faces`.

### Task 10: Depth overlap bypass

**Files:** Create `hook/clock/DepthOverlapHook.kt`.

**Interfaces:**
- Consumes: the wallpaper `ClockEnv` classloader, and the current face (`Settings.Secure lock_screen_custom_clock_face` JSON → `clockId`, read with `org.json.JSONObject`). The picker's in-session selection may differ from the saved one, so also track the most recent `createClock` ID that `ClockHostView` requested. Pick whichever matches; verify with Frida if unclear.
- Produces: `object DepthOverlapHook { fun install(m: XposedModule, cl: ClassLoader) }`.
- [ ] **Step 1:** Find the method on `com.nothing.wallpaper.utils.BitmapOpaqueUtil` (resolve the package from the class name ending `BitmapOpaqueUtil` in the wallpaper classloader; confirm the full name from the jadx output) that returns its nested `OpaquePercentage` enum. Intercept it: when the result's `name == "EXCEEDED"` and the current face is `NTWEAKS_DEPTH`, return the `SATISFIED` constant.
- [ ] **Step 2:** Verify spec check 4. Set a lock wallpaper with a clear subject. In the picker choose Depth, enable the depth effect toggle, and press Done. `settings get secure depth_effect_state` → `1`. A lock screen screenshot shows the subject covering the lower digits.
- [ ] **Step 3:** Commit `feat: allow depth effect with the Depth face`.

### Task 11: Clock settings UI and face list

**Files:** Create `ui/ColorDialog.kt`, `res/layout/dialog_color.xml`, `ui/FaceListFragment.kt`, `res/xml/prefs_clock.xml`. Modify `SettingsFragment.kt`.

**Interfaces:**
- Consumes: `RemotePrefsStore`, `ColorResolver.parseHex`, `Root.run`, `Keys`, `FaceList.EXTRA`.
- Produces:
  - `prefs_clock.xml`: `ListPreference clock_color_mode` (Default / Custom / Monet), a "Colour" preference opening `ColorDialog` (enabled only in custom mode, summary shows hex), `SeekBarPreference clock_alpha` 0–100, `ListPreference clock_color_aod` (Stay white / Follow colour), `SeekBarPreference depth_weight` 100–900 step 50, and "Choose clock face" → `FaceListFragment`.
  - `ColorDialog`: hue/saturation/value `SeekBar`s, a hex `EditText` (validated with `parseHex`; invalid input shows an error and keeps the old value), and a preview swatch. OK writes `clock_color`.
  - `FaceListFragment`: a list of Nothing's 9 visible IDs (`DEFAULT`, `NDOT_16b`, `GRAPHIC`, `GENERAL`, `LONDON_UG_16b`, `SPACE_AGE`, `POLYLINE`, `OLD_QUICKLOOK`, `NSEGMENTS`) plus `FaceList.EXTRA`, with readable names. Tapping one runs `settings put secure lock_screen_custom_clock_face '{"clockId":"<id>","metadata":{"appliedTimestamp":<now>},"axes":[]}'`.
- [ ] **Step 1:** Implement. Verify on device: every control changes the lock screen live, `#zz0000` is rejected, and Set → Dot Seconds switches the lock screen face.
- [ ] **Step 2:** Commit `feat: clock colour settings and face chooser`.

### Task 12: End-to-end acceptance

- [ ] **Step 1:** Run all JVM tests: `./gradlew :app:testDebugUnitTest`. All pass.
- [ ] **Step 2:** Re-run spec checks 1–6 from the clock faces spec on a fresh boot, with screenshots saved to the scratchpad.
- [ ] **Step 3:** Remove `debug_bogus` from release builds (keep it on debug only). Build release: `./gradlew :app:assembleRelease packageKsuModule`.
- [ ] **Step 4 (spec check 7 / Review Focus 2):** With Dot Seconds selected, disable the module in Vector and `killall com.android.systemui`. The lock screen shows NType 16B, not a blank area. Re-enable the module.
- [ ] **Step 5:** Update `docs/research/2026-10-27-nos-clock-faces.md` with the recolour results and dev loop notes. Commit `chore: phase 0+1 acceptance`.
