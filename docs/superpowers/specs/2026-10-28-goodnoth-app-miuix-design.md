# GoodNoth app in Miuix, KernelSU style

Date: 2026-10-28.

## Goal

Rebuild the GoodNoth app (`dev.ntweaks`, `dev.ntweaks.ui`) in the style of the KernelSU manager: Jetpack Compose with
Miuix, a floating liquid-glass bottom bar, and a clear arrangement of pages. Everything the app does today keeps
working. The hook code that runs in SystemUI and Nothing's wallpaper app is not changed.

Settings for the clock face, lock screen widgets and bottom shortcuts stay in Nothing's lock screen editor. Every
other GoodNoth setting lives in this app, and future features (notification styles, media player, status bar, Quick
Settings) add their settings to the pages defined here as they are built.

## What the user decided

- Look: KernelSU's Miuix design, with its floating glass bottom bar. Copying that look is the user's explicit request.
- Tabs: **Home / Lock screen / System / Settings**.
- KernelSU's floating bar and liquid-glass helpers are copied in. Because that code is GPL-3.0, GoodNoth is released
  under **GPL-3.0**, with credit to KernelSU.
- Appearance options in Settings: dark / light / follow system, accent colour (Monet or a picked colour), floating bar
  on/off, glass on/off.
- No animated background (dropped by the user).
- Approach A: a full Compose rewrite structured like KernelSU's manager.
- The antislop rules apply strictly, in "during" mode (see `DESIGN.md` and "Antislop" below).

## Pages

| Tab | Contents |
|---|---|
| Home | Status card: whether the hooks are active, framework name and API version (from `XposedService`), whether root is granted. Rows: Restart SystemUI, Feature status. |
| Lock screen | One card that opens Nothing's lock screen editor (`com.nothing.wallpaper/.picker.lockscreen.ui.LockScreenPreviewActivity`). Nothing else until real lock screen settings exist. |
| System | Status bar: clock format. Quick Settings: split-shade columns. Developer: test overlay switch. |
| Settings | Appearance: theme mode, accent, floating bar, glass. About. |

Pages opened on top of the tabs: **Feature status** (replaces today's dialog) and **About** (version, GPL-3.0,
credits for KernelSU and Miuix). Back closes them.

The clock format editor is a Miuix dialog with the same validation as today (`ClockPattern.isValid`); an invalid
pattern shows an error under the field and is not saved.

Carried over unchanged in behaviour: status bar clock format, Quick Settings columns (`cmd overlay fabricate` and
`Fabricated.apply`), test overlay switch, Restart SystemUI, Feature status, and the one-time clock settings reset on
first launch (`resetClock`).

## Look and feel

Design read: a settings app for one rooted phone, used in short visits to change options, in KernelSU's Miuix style.
Dials: ENERGY 1 / RHYTHM 2 / MOTION 2.

| Decision | Reason |
|---|---|
| Glass (blur, lens, highlight) only on the floating bar | Content scrolls under the bar; the glass keeps it readable over any page. One glass element keeps it an accent (R-10). |
| Every other surface is a solid Miuix surface | Lists are for scanning; frosted cards would flatten them. |
| One accent colour, used for the selected tab, switches that are on, and each page's main action | The accent marks what is active or what to do next; anywhere else it stops meaning that (R-29, one deliberate accent). |
| No gradients, glows or decorative shadows | Nothing on these pages needs extra emphasis beyond the accent (R-01, R-12, R-13). |
| The Home status card is the one large, coloured card: accent when working, red when the module is not active | It is the one thing to check on Home; it is the focal point of the tab. |
| The Lock screen card is the focal point of its tab | It is the only action on that tab and it opens the editor where those settings live. |
| System and Settings are plain Miuix lists | Those pages are for scanning rows, not for one decision. |
| Miuix icons, one per meaning (lock, refresh, info, palette) | Icons name the row's subject; rows without a fitting icon have none (R-04). |
| Motion: pager swipe between tabs, the bar's lens following the finger, pages sliding in and out | Each one shows where the user is going; nothing moves on its own (R-19). |
| Light and dark themes both supported | The user picks; follow system is the default (R-21). |

Copy rules: no em dashes, no generic CTAs ("Get started", "Learn more"), no buzzwords. Labels say what happens, for
example "Open Nothing's lock screen editor", "Restart SystemUI".

Today's strings are rewritten under these rules. The string with an em dash
(`not_active`) and the generic "Customise" button go.

## States

| Where | Loading | Problem | Normal |
|---|---|---|---|
| Home status card | "Checking the module…" until `App` reports the service | "Module not active: enable GoodNoth in Vector, scope SystemUI and Nothing Wallpaper, then reboot" | "Working", framework name and API version |
| Root actions (restart, columns, test overlay) | Row shows progress while the command runs | "su failed (code): output" with what to do: grant root to GoodNoth in KernelSU | Short confirmation |
| Feature status page | "Reading hook status…" | Lists each package and the hooks that failed on this build | "All hooks loaded on this build" |
| Settings that need the module (clock format) | Disabled with the same message as Home when the service is missing | Validation error under the field | Current value or "Stock" |

## Structure

All under `app/src/main/java/dev/ntweaks/ui`:

- `MainActivity`: `ComponentActivity` with `setContent`. Keeps the `App.addServiceListener` / `removeServiceListener`
  wiring.
- `theme/`: `AppTheme` (wraps `MiuixTheme`; resolves theme mode and accent) and `Appearance` (the four appearance
  settings in the app's own local `SharedPreferences`, separate from the remote module preferences SystemUI reads).
- `screen/`: `HomeScreen`, `LockScreenScreen`, `SystemScreen`, `SettingsScreen`, `FeatureStatusScreen`, `AboutScreen`.
  Screens draw state and call actions; they do not run commands.
- `component/`: KernelSU's `FloatingBottomBar` and the `liquid/` and `miuix/animation/` helpers it needs, with their
  GPL headers kept; a docked bar for when the floating bar is off.
- `Actions`: restart SystemUI, apply Quick Settings columns, set the test overlay, save the clock format, read feature
  status, one-time clock reset. Same commands and behaviour as today's `MainActivity`; root runs off the main thread.
- `FontImport` stays as it is.
- `M3.kt` and `res/layout/activity_main.xml` are deleted.

Navigation: a `HorizontalPager` for the four tabs, kept in sync with the bar. Pages on top are a small list held in
state, with `BackHandler`. No navigation library.

## Build

- Kotlin Compose compiler plugin, Compose BOM 2026.09.00, `activity-compose`, Miuix 0.9.4 (`miuix-ui`, `miuix-icons`,
  `miuix-preference`, `miuix-blur`), as KernelSU's manager uses them.
- Material is the base and Miuix sits on top of it (owner's decision). Material Components, the Material3 window
  theme (`Theme.NTweaks`) and `DynamicColors` in `App.kt` stay; `clock/Ink.kt` (hook code) also uses Material's
  colour utilities (`Hct`, `TonalPalette`). Everything drawn on screen is Miuix.
- `LICENSE` (GPL-3.0) at the repo root.
- The app icon is not changed. Any new icon or logo is asked for first (R-23).

## Antislop

Mode: during, chosen by the user for this session. Direction is in `DESIGN.md`, written from the user's answers only.
Every visual decision carries a written reason (table above, R-31). Before delivery the full Delivery Gate runs and
its PASS/FAIL report goes to the user; a FAIL is fixed first.

Accessibility: text meets WCAG AA in both themes, including text on the glass bar over light and dark content (R-25,
R-34). Every control is reachable with a keyboard or D-pad, has a visible focus outline, and dialogs close with
Back/Escape (R-32). No control is shown unless it works (R-26).

## Testing

- Unit tests (existing suite, 0 failures): `Appearance` defaults and saved values; theme resolution (mode to dark or
  light; Monet or picked accent); feature status text (all loaded vs. failed list); existing `ClockPattern` tests.
- Build `assembleDebug`. After installing, restart SystemUI once and confirm in logcat that the clock hooks load
  ("place lock").
- On the phone, in light and dark: the four tabs by tap and swipe; floating bar on/off; glass on/off; Monet and picked
  accent; clock format dialog with valid and invalid input; Quick Settings columns; Restart SystemUI; Feature status;
  About; the editor card; Back from every page. Each result recorded.
- "Module not active" and "root denied" are checked by reading the code, not triggered: triggering them would change
  the user's Vector or KernelSU setup. The report says so.
- Contrast: colours sampled from screenshots of both themes, checked with antislop's contrast checker.
- Keyboard: drive the app with `adb shell input keyevent` (Tab, arrows, Enter, Back) and screenshot the focus outline.
- The module preferences and `goodnoth_clock` are snapshotted before testing and compared after; test changes are
  undone.

## Out of scope

Lock screen arrangement, notification styles, media player, status bar and Quick Settings features beyond what the
app has today, and the stacked clock. Each gets its own spec.
