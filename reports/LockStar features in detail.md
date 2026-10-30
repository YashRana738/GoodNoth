# LockStar ships 8.5's toolkit inside One UI 9

LockStar 9.0.00.5, the current build for One UI 9 (July 2026), adds exactly two things: official One UI 9.0 support and unlock animations on the Galaxy Z Flip cover screen. Every other feature is carried over from the 8.5.00.x builds of early 2026 ([SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/), [Threads changelog repost](https://www.threads.com/@umangkanani_/post/DanFm1sAiUb/lock-star-v-update-is-now-officially-available-in-the-good-lock-app-whats-new/)). So a One UI 9 spec of LockStar is really a One UI 7 / 8.0 / 8.5 spec. Since One UI 7, LockStar has not been a separate lock screen engine. It is a **"LockStar" pill added to Samsung's stock lock screen editor**, and it adds items and settings that the stock editor lacks:

| Group | What LockStar adds | Since |
|---|---|---|
| Free-placed items | Third-party widgets, stickers, custom text, a favourite-apps launcher | One UI 7 (text: 8.0) |
| Lock screen chrome | Help text styling, lock icon styling, a lock-screen-only timeout | One UI 7 |
| Editing | Z-order ("Reorder") for overlapping items | One UI 7 |
| Separate AOD page | A reduced item set and a manual brightness ceiling | One UI 7 (brightness: 8.5) |
| Fingerprint effects | Effects drawn around the sensor | One UI 8.0 |
| Unlock animations | Twelve full-screen unlock transition types | One UI 8.5 |

The clock itself is **not** a LockStar feature on any current version. Samsung's stock clock sheet and the separate ClockFace module own it, and the "clock off" toggle and all notification styling were removed in One UI 7. That makes GoodNoth's existing work (custom clock, per-mode box, notifications that follow the clock, a separate AOD clock, corner shortcuts, hiding Nothing's widget area) **at or beyond LockStar's level for everything clock-related**. Almost every LockStar-exclusive feature is still missing from GoodNoth. Two caveats apply throughout. First, no source shows the editor on One UI 9 in detail, so carrying the 7/8.x behaviour over is an inference from a changelog that lists nothing else. Second, most visual detail comes from news write-ups rather than screenshots, so exact sizes, colours, defaults and timings are largely undocumented.

## One UI 9 inherited a two-year-old editor and an eight-month-old motion system

The version line follows One UI. There is no "8.0.x" build: 7.0.01.x served One UI 8.0, and 8.5.00.x covered both 8.0 and 8.5. Every feature is gated by OS version, not by app version: a new APK sideloaded onto an older One UI installs but hides features that OS doesn't support ([SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/), [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)).

| Build | Date | Target | What changed |
|---|---|---|---|
| 7.0.00.14 | ~13 Mar 2025 | One UI 7 | Moves into the stock editor; adds widgets, favourite apps, stickers, help text, timeout, lock icon, Reorder, AOD tab. Notification styling and clock-off removed ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/), [9to5Google](https://9to5google.com/2025/03/24/samsung-is-removing-its-most-advanced-lock-screen-customization-in-one-ui-7/)) |
| 7.0.01.5 | ~23 Jul 2025 | One UI 8.0 | Fingerprint unlock effects ([Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/)) |
| 7.0.01.9 / .10 | Aug 2025 | One UI 8.0 | Fixes for Flip 6 clock, Fold 7 cover AOD, widget errors, "responsive clock", "Extend Unlock" icon ([APKMirror 7.0.01.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/)) |
| 8.5.00.8 | 14 Jan 2026 | 8.0 + 8.5 | 8.5: unlock animations, manual AOD brightness (full-screen-AOD models). 8.0: Text item, widget corner rounding, fingerprint-effect fix ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)) |
| 8.5.00.10 | ~17 Feb 2026 | 8.0 + 8.5 | Swirl animation; brightness range adjusted; AOD brightness for text items; manual brightness on non-full-screen AOD ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)) |
| 8.5.00.17 | ~5 Mar 2026 | 8.0+ | Clock-settings, Smart Switch/GTS migration and brightness fixes ([SammyGuru](https://sammyguru.com/samsung-pushes-new-lockstar-update-with-key-bug-fixes/)) |
| 9.0.00.5 | 2–8 Jul 2026 | One UI 9 (Android 17) | One UI 9 support; unlock animation on Flip cover screen ([SammyGuru](https://sammyguru.com/lockstar-navstar-samsung-one-ui-9-support/)) |

The stock One UI 9 changelog's only lock screen item is a redesigned default clock that "adapts to match your wallpaper". It has no AOD or Now Bar item ([Android Authority](https://www.androidauthority.com/galaxy-s26-one-ui-9-stable-us-rollout-changelog-3715904/), [Android Police](https://www.androidpolice.com/with-the-release-of-the-one-ui-9-changelog-samsung-details-everything-coming-to-phones/)). The best One UI 9-era confirmation of LockStar's feature list is a Galaxy Z Fold 8 settings guide, seen only as a search snippet. It lists the lock screen page as app widgets, favourite apps, stickers, text and help text, plus settings for lock screen timeout, lock icon and unlock animation. The AOD page holds app widgets, stickers, text and AOD brightness ([Croma Unboxed](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity)). That is exactly the 8.5 set. Two "features" exist only as names in bug-fix lines and have no documented behaviour, so they are not worth specifying: **"Responsive clock"** and **"Extend Unlock"** ([APKMirror 7.0.01.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/)). Neither is "Dynamic Lock Screen Layout", which only one unsourced SEO page claims for One UI 9 ([AhmedTechHacks](https://www.ahmedtechhacks.com/2026/06/one-ui-9-lock-screen-widgets.html)).

## The editor is one live canvas with drag, trash and layers

### Entry and chrome [One UI 7; entry path re-confirmed on One UI 9]

Two paths open Samsung's stock editor: long-press the lock screen, or go to Settings > Wallpapers and style and tap the lock screen preview. "Done" at the top right saves ([Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/), [SammyFans](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)). The bottom of the editor keeps the stock tools (clock styles, the shortcut changer) and adds **a single "LockStar" button**. That button opens a list: App widgets, Favourite apps, Stickers, Help text, Lock screen timeout, Lock icon, Reorder items. From 8.0 the list also has Add text, and from 8.5 Unlock animation ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/), [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). One UI 9 users are still told to long-press the lock screen to edit the clock style ([US Community, snippet](https://us.community.samsung.com/t5/Galaxy-S25/Lock-screen-clock-after-One-UI-9-update/m-p/3684380)). The old tabbed editor (Position / Wallpaper / Clock / Items, later Status / Wallpaper / Clock / Items plus Location) and its named, saveable "styles" are **pre-One UI 7 only**. No source shows a style or template list after the integration ([SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/), [Nerdschalk](https://nerdschalk.com/samsung-good-lock-tips/)). Wallpaper choice likewise moved to the stock Wallpapers and style flow.

A save trap matters for anyone copying this flow. Android Police's 8.5 walkthrough warns that changes are lost unless you return to the LockStar start screen and tap Done ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). In other words, LockStar keeps a draft that commits only on the editor's Done.

### Manipulation [One UI 7]

To move an element, **tap and hold, then drag it**. LockStar "remov[es] most restrictions the system editor had" ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). These can be moved: the clock, third-party widgets, stickers, help text and, from 8.0, text items. These cannot: the lock icon, the two non-expanding corner shortcuts and the Now Bar. To delete, drag the element to the bottom until a trash icon appears and hover until **"the pill turns red"**, then release. Elements may overlap and stack. **Reorder items** brings a stacked element to the front or sends it to the back, and SammyGuru notes it "should have been called Layers" (same source). The stock clock is resized by dragging its white selection border ([Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)). Widgets can be resized after you tap them. In 2023-era LockStar that resize worked "only within a small range", and widgets could not span the full display width ([Android Police 2023](https://www.androidpolice.com/good-lock-widgets-aod/)).

Several things are **not documented anywhere**: grid snapping, centre guides, haptic snap feedback, a minimum clearance between items, and any limit beyond the status-bar strip. The pre-7 editor reserved a "restricted area at the top of the screen for the status bar" ([SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/)). So the spec is free 2D placement, with a status-bar exclusion at the top and a bottom zone effectively reserved by the fixed shortcuts and fingerprint area. Snapping is a design choice left to the implementer.

### Notifications are anchored to the clock, not free [One UI 7 onward]

Before One UI 7, LockStar could move the notification ribbon and set notification transparency, size, colour and type. One UI 7 dropped all of this, and a Samsung moderator said "Customizing notification items is no longer supported in One Ui 7.0 LockStar" ([9to5Google](https://9to5google.com/2025/03/24/samsung-is-removing-its-most-advanced-lock-screen-customization-in-one-ui-7/), [SammyFans](https://www.sammyfans.com/2025/03/22/samsungs-one-ui-7-ditches-lock-screen-notification-customization-in-lockstar-app/)). Notification presentation is now purely stock, in two styles. **Icons** (the default) puts them in the lock screen status bar. **Cards** puts a primary card below the clock with the rest as icons underneath ([SamMobile](https://www.sammobile.com/news/where-did-my-lock-screen-notifications-go-in-one-ui-7)). Cards depend on the clock's position: users report that moving the clock to the bottom collapses cards into icons, whereas in One UI 6 the clock and notification positions were independent ([US Community bug report, snippet](https://us.community.samsung.com/t5/Discussions/BUG-Clock-bottom-position-on-Lock-Screen-cause-notifications-are/m-p/3194848)). The same release removed the **clock-off** option ([SammyFans](https://www.sammyfans.com/2025/05/10/samsungs-one-ui-7-removes-lock-screen-clock-off-feature/)). None of the 8.0, 8.5 or 9.0 changelogs restores either.

## Six item types fill the lock screen page

### Third-party app widgets [One UI 7; corner rounding One UI 8.0; listed on One UI 9]

Stock One UI 7+ allows only "one or two" small widgets in a fixed row under the clock, and the full-size FaceWidgets carousel of One UI 6 is gone ([Samsung support](https://www.samsung.com/ae/support/mobile-devices/how-to-add-widgets-on-the-lock-screen-and-aod-in-one-ui-7-or-later/)). LockStar's **App widgets** accepts "any app widget", including KWGT ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). The flow is: tap LockStar at the bottom of the editor, choose App widgets, pick a widget, tap Done. After that the widget behaves like any canvas item: drag to place, tap to resize or change transparency (per XDA/MakeUseOf guides, seen only as search summaries), overlap, Reorder, and drag to trash. LockStar 8.5.00.8 added a widget **corner rounding** option for One UI 8.0+, but the changelog survives only as an image, and no source shows whether it is a slider or a toggle, or whether it is per widget or global ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)).

Most of the documented trouble is about update reliability. One UI 7 users reported widget contents updating "extremely slowly", stopping after a day of uptime, and not reloading after a restart until LockStar was opened ([EU Community review, snippet](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454)). A moderator acknowledged that widget settings were lost on reboot ([SammyFans](https://www.sammyfans.com/2025/07/16/samsung-confirms-lockstar-widget-bug-fix-for-galaxy-devices/)). As late as September 2026, on a Z Fold 8 running One UI 9, a Music Player widget could vanish and then refuse to be re-added with "already applied" ([SammyFans](https://www.sammyfans.com/2026/09/02/samsung-confirms-fix-for-lockstar-widget-disappearing-issue/)). This pattern fits an `AppWidgetHost` whose listening lapses when its host process dies. A Nothing OS re-implementation should host widgets in SystemUI, call `startListening()` from a component that survives reboot, and re-bind on boot and user unlock. That is an inference from the failure pattern, not something Samsung has documented.

### Stickers [One UI 7]

Stickers are image items from Galaxy Store sticker packs or the Gallery, available on both the lock screen and the AOD. A Good Lock moderator described them as having **resize, rotate and transparency** controls ([SammyGuru](https://sammyguru.com/samsung-confirms-lockstar-widget-overlap-issue-on-one-ui-7-fix-incoming/)). Their best-known use is as a home-made depth effect: users place a cut-out of the wallpaper's subject as a sticker layered above the clock ([SammyGuru depth guide](https://sammyguru.com/how-to-get-depth-wallpaper-on-your-samsung-galaxy-device/)). They share the canvas model (drag, Reorder, trash). The exact sticker sources in 7/8 builds (Samsung packs, AR emoji, arbitrary images) are not confirmed. A One UI 7 bug made LockStar widgets, specifically the sticker widget, leak into Quick Settings and the notification panel (same SammyGuru source). That suggests stickers are internally hosted as a kind of widget.

### Custom text ("Add text") [One UI 8.0+, LockStar 8.5.00.8; listed on One UI 9]

The changelog line is simply "Added 'Text' feature", described as placing "custom text on the lock screen" ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)). Text is added separately on each page: Add Text on the lock screen page, or Always On Display > Add Text, then Done ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). The only follow-up was "Adjusted AOD brightness for 'Add text' items" in 8.5.00.10 ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)). That implies text renders at its own luminance and initially clashed with the dimmed AOD. **No source documents its font choices, colour picker, size range, alignment, multi-line support or shadow.** These need a hands-on check before anyone treats them as a spec.

### Favourite apps [One UI 7]

**Favourite apps** is an expandable launcher that pops out **up to six extra apps**, on top of the two stock corner shortcuts. An alignment setting controls which way the pop-out opens ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). It is absent from the "not movable" list, and a user review praises "freely movable favourite apps" ([EU Community review, snippet](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454)). So it is a placeable canvas item, unlike the fixed corners. Icon size and background shape are undocumented.

### Help text [One UI 7]

The help text is the hint string between the Now Bar and the fingerprint sensor. It can be **disabled, made more or less transparent, or recoloured**, and it is movable ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). The opacity range and colour palette are undocumented. It only styles Samsung's own messages: there is no custom wording and no extra charging detail. LockStar's custom text is the separate free-placed "Add text" item. A community report says the "Super fast charging" message ignores the help text's position and is cut off by the Now Bar ([Samsung Community](https://us.community.samsung.com/t5/Discussions/LockStar-Update/td-p/2708875)).

### Lock icon [One UI 7]

The padlock shown at the top of the screen offers **five styles, a custom image, and colour options**. It cannot be moved ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). No source describes the five glyphs.

### Lock screen timeout [One UI 7]

**Lock screen timeout** is a screen-off delay that applies only while the keyguard is showing. Its option list grows with the system maximum ("more options appear if the system's maximum value is higher") ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). User threads report values from default/15 s/30 s up to about 2 minutes, capped by the display timeout. Some users saw it revert to 5 s after reboot ([EU Community](https://eu.community.samsung.com/t5/samsung-lounge/how-to-change-the-lockscreen-timeout/m-p/12483064), [US Community](https://us.community.samsung.com/t5/Galaxy-S23/Lock-screen-timeout/td-p/3602428); user reports, seen as snippets). A faithful copy would be an option list filtered to values no longer than the system screen-off timeout, with a "default" entry that defers to the system.

### What stays stock: clock and corner shortcuts [One UI 7; clock redesign One UI 9]

The stock clock sheet has two tabs. **"Font and colour"** has 9 fonts, a thickness slider, and a colour row that starts with a wallpaper-matched swatch and ends with a full spectrum picker. **"Style"** has 10 styles, including analog and 2 animated. There are also "Show weather information" and "Show date above clock" toggles ([Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)). One UI 9 redesigned the default clock to adapt to the wallpaper ([Android Authority](https://www.androidauthority.com/galaxy-s26-one-ui-9-stable-us-rollout-changelog-3715904/)), and users who dislike it are pointed to the ClockFace module to build their own ([US Community, snippet](https://us.community.samsung.com/t5/Galaxy-S25/Lock-screen-clock-after-One-UI-9-update/m-p/3684380)). LockStar still touches the clock render path: outdated builds broke stock Adaptive Clock on One UI 8 until 7.0.1.10 ([Samsung US support](https://www.samsung.com/us/support/troubleshoot/TSG10007610/)). No numeric clock scale range is published. Corner shortcuts are remapped by tapping one and picking a replacement. Defaults are Phone and Camera, and the torch is assignable alongside apps ([Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)). A full list of assignable actions was not found.

## The AOD page trades items for a brightness ceiling

### Page split and sync [One UI 7; split re-confirmed on One UI 9]

The editor has two pages, Lock screen and Always On Display. Switching to the AOD page shows "fewer options", only Widgets and Stickers in One UI 7 ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)). Text (8.0) and brightness (8.5) were added later. On One UI 9 the AOD page holds app widgets, stickers, text and brightness. Favourite apps, help text, lock icon, timeout and unlock animation are lock-screen-only ([Croma Unboxed, snippet](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity)). The two pages are **not independent**: at the One UI 7 launch, "deleting stuff on AOD deletes them on the lock screen too", and SammyGuru suspected a work in progress (same SammyGuru source). No later source says whether this changed. The AOD page can also change or remove the AOD clock and theme images through LockStar > Edit > AOD ([SammyFans](https://www.sammyfans.com/2025/04/26/heres-how-to-change-or-remove-aod-in-one-ui-7-using-good-lock/)). The behaviour fits a single item list with per-page visibility. A cleaner design keeps two lists with an optional "copy from lock screen" action.

### Manual AOD brightness [One UI 8.5 full-screen AOD; 8.0 non-full-screen from 8.5.00.10; listed on One UI 9]

The control is **LockStar > Always On Display > "AOD Auto Brightness"**: turn the auto toggle off to reveal a slider, then tap Done ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). Its semantics are a ceiling rather than a free range. Per Ice Universe, auto mode is the brightest level, and the manual slider only goes lower, aimed at people dazzled at night ([X @UniverseIce](https://x.com/UniverseIce/status/2011341813886697632)). It first shipped only for "Full Screen AOD models" (wallpaper-on-AOD devices such as the S24 and newer) ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)). Then 8.5.00.10 "Adjusted manual brightness range for Full screen AOD" and "Fixed missing manual brightness option on non-Full screen AOD devices" ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)). The numeric range and step count are not published.

LockStar-specific burn-in measures are not documented: no source mentions pixel shift for widgets or text, monochrome rendering of widgets on the AOD, or a rule that disables widgets with image clocks. A re-implementation should still apply periodic pixel shift and the brightness cap to every overlay item. That comes from general AOD practice, not from Samsung documentation.

## Fingerprint effects and twelve unlock animations replace stock motion

### Fingerprint unlock effects [One UI 8.0+, LockStar 7.0.01.5; no One UI 9 change found]

Fingerprint unlock effects "glow up on the lock screen when you tap your thumb/finger on the fingerprint sensor", centred on the under-display sensor ([SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/)). Outlets count four or five effects, and **Samsung has published no official names**. SammyFans says its labels are editorial. The likely reconciliation is four new effects plus the stock effect listed as a choice. Matching the descriptions across outlets gives five effects:

| Effect | How outlets describe it |
|---|---|
| Water drop | Ripples outward from the sensor ("cartoon-like water ripple" or "subtle water") |
| Particle sparkle | Sparkles sweeping clockwise around the sensor |
| Circles | Minimal concentric or orbiting circles around the scanner, described as running clockwise |
| Emoji pop | Ghost plus star/dizzy emoji that bursts into stars |
| Stock | The native effect |

Sources: [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/), [SamMobile](https://www.sammobile.com/news/samsung-offers-way-to-customize-fingerprint-unlock-animation/), [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/). Android Authority's "starburst that explodes upon unlocking" is probably the end state of the sparkle or emoji effect rather than a sixth effect. The effects do nothing on One UI 7 even when sideloaded. Colour, size and speed options, the picker UI, frame timing, and behaviour on a failed scan are all undocumented. The Nothing Phone (2) also has an under-display optical sensor, so the same anchor (the sensor rect) applies directly.

### Unlock animations [One UI 8.5, LockStar 8.5.00.8; Swirl in 8.5.00.10; Flip cover screen in 9.0.00.5]

**Unlock animations** replace the stock lock-to-home transition. The flow is: LockStar pill > Unlock Animation > toggle on > pick a type > adjust > Back > Done. A dedicated edit screen previews the effect, and its status bar visibility was improved in 8.5.00.10 ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/), [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)). Unlocking "with biometrics or PIN" triggers it ([SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/)), and the accessibility setting **"Reduced animations" must be off** or nothing plays ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). Early reports named six types. Hands-on galleries of the same 8.5.00.8 build show eleven, and Swirl makes twelve ([SammyFans gallery](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/), [SammyGuru](https://sammyguru.com/one-ui-8-5-updates-lockstar-with-unlock-animations-and-aod-controls/)). Digital Trends' "hundreds of animations" counts type-and-option combinations, not types ([Digital Trends](https://www.digitaltrends.com/phones/your-galaxy-lock-screen-just-got-hundreds-of-samsung-unlock-animations/)).

| Type | Look (as reported) | Per-type options | Likely technique |
|---|---|---|---|
| Slide | "Classic movement", a modernised slide | Direction: up/down/left/right | View translation |
| Expand | "Scales outward from the unlock point" | (duration/interpolator only) | Growing reveal mask |
| Spread | "Radiates outward from the touch point" | Shape: Circle, Flower, Heart; colour | Shaped reveal mask with coloured fill |
| Wave | "Flowing motion across the screen", water-like | Bounce, interpolator (one source) | Travelling sine displacement (shader) |
| Warp | "Bends and distorts the screen briefly" | Unknown (Flexible/Medium/Elastic is probably a mix-up with Bouncer) | Lens/bulge displacement (shader) |
| Ripple | "Reacts outward from the unlock point, similar to water" | Distortion amount, speed | Radial sine displacement (shader) |
| Mosaic | Breaks into fragments or pixelates before resolving | Intensity: Weak to Strong | Tile/pixelate (shader) |
| Fade | "Minimal and smooth" | None | Alpha ramp |
| Wiper / Wipe | "Sweeps across the display with colour emphasis" | Colour | Linear wipe mask, coloured edge |
| Paint | "Layers brushed onto the screen" | Paint stages (4 levels); colour | Brush-stroke masks in N stages |
| Glitch | Horizontal lines "like a faulty screen" | Noise size | Slice offsets, noise, RGB split (shader) |
| Swirl (8.5.00.10) | "A dizzying rotation effect around the center" | Direction | Twist distortion (shader) |

Sources: [SammyFans gallery](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/), [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update), [Android Authority](https://www.androidauthority.com/samsung-lockstar-custom-unlock-animations-3632333/), [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/). The technique column is my inference.

Every type shares two global controls, **animation time** and **interpolator**. The interpolator choices are **Ease in, Ease out, Linear, Bouncer and Custom** ([SammyFans gallery](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/)). Android Police explains that Ease in "makes the later part more dramatic" and Ease out the beginning. Bouncer "splits the animation time into four to eight parts" of decreasing bounce, with adjustable strength and springiness of the final parts ([Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)). Speed runs from "almost instant" to "several seconds", with no numbers ([AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)). Several things are not given: the default type and duration, the Custom curve editor's UI, and the meaning of "unlock point" (touch point, sensor or centre). AndroidSage says touch point for Spread.

The only One UI 9 change is that the engine now also runs on the Flip's cover display ([SammyGuru](https://sammyguru.com/lockstar-navstar-samsung-one-ui-9-support/)). No source says whether the cover screen has its own setting or a subset of types. NPowerUser's descriptions of One UI 9 cover-screen types ("Wave & Ripple" from the fingerprint sensor, a "Curtain" type) appear nowhere else and should not be relied on ([NPowerUser](https://nokiapoweruser.com/?p=122792)). One open bug report says the toggle switched itself off after 8.5.00.10 ([US Community](https://us.community.samsung.com/t5/Questions/LockStar-Unlock-Animation-Turning-Off/m-p/3492068), snippet). Because the feature is OS-gated, LockStar most likely supplies parameters to a keyguard-dismiss animation hook in One UI 8.5's SystemUI. On Nothing OS the matching hook point is the keyguard exit / unlock remote animation in SystemUI. Six of the twelve types need per-pixel distortion, the same kind of AGSL `RuntimeShader` work GoodNoth already does for its glass lens.

## What the screens actually look like [One UI 7 / 8.5 screenshots and recordings]

Gathered from real device screenshots and screen recordings after the main research, to fill the visual gaps.

**Editor sheet.** A dark rounded "LockStar" sheet with an ⊗ close button and an icon list. Lock page rows are: App Widgets, Favorite apps, Stickers, Add Text, Help Text, Lock screen timeout, Lock Icon, Unlock Animation. A bottom row "⇄ Always On Display" switches to the AOD page. The AOD page lists App Widgets, Stickers, Add Text and AOD Auto Brightness, plus "⇄ Lock screen" to switch back. The AOD preview is black with a dimmed clock.

**Canvas.** The clock and its widget row drag as one rounded-rect selection. A selected item shows corner-bracket handles. Widgets resize horizontally in whole cells. A vertical centre guide line appears while dragging, and a bin pill shows at the bottom during a drag. The lock icon sits top centre with its own selection box. The help text placeholder at the bottom reads "The various helpful messages will be shown. This can be overlapped by other items."

**Widget sheet.** A Transparency slider and a "Widget Setting" gear.

**Stickers.** Picked from the Samsung keyboard sticker panel. Placed with bracket corners and a rotate-handle dot, and they snap to the centre guide. The sheet has "Add Sticker", a thumbnail and a Transparency slider.

**Favourite apps.** A "Show Favorite Apps" toggle, then pick up to 6 apps and tap Apply. The tray expands either horizontally or vertically.

**AOD Auto Brightness.** A bottom card with a toggle. Turning auto off enables a manual slider.

**Fingerprint effects (One UI 8).** A "Fingerprint" bottom sheet in the stock editor, showing a horizontal carousel of square tiles; the selected tile gets a blue outline. There are five tiles: stock ring, ghost emoji pop, wavy white outline ring, particle dust cloud, and concentric bold rings.

**Unlock Animation screen (8.5).** An On/Off card, then a phone preview card, then "Animation Type" chips: Slide, Expand, Spread, Wave, Warp, Ripple, Mosaic, Fade, Wiper, Paint, Glitch, Swirl. Per-type options:

| Type | Options |
|---|---|
| Slide | Direction: Down / Up / Left / Right |
| Spread | Shape: Circle / Flower / Heart; Color (6 swatches: black, white, orange, yellow, light green, green) |
| Mosaic | Intensity, 6 steps Weak..Strong |
| Wiper | Color |
| Paint | Paint Stages (4 steps), Color |
| Glitch | Noise Size, 3 steps Weak..Strong |
| Swirl | Direction: Clockwise / Counter-clockwise; the whole screen twists into a spiral around the centre |
| All | "Animation Time" slider; "Interpolator" dropdown (Default S-curve, Bouncer with decaying bounces, Custom with a draggable control point) and a live curve graph |

**Still unseen:** the Add Text editor (fonts and colours), the 5 Lock Icon styles, the Favourite apps tray's expanded look, the Lock screen timeout picker, and the widget corner-rounding control.

**GoodNoth deviation: no bottom LockStar pill.** The Phone (2) under-display fingerprint sensor sits too low to leave room for one. The entry point goes into Nothing's own editor sheet instead.

## GoodNoth leads on the clock and lacks the item canvas

Architecturally, GoodNoth already sits where LockStar moved in One UI 7: it hooks Nothing's own lock screen editor (`hook/stock/StockEditor.kt`, `CustomSections.kt`, `ClockSheet.kt`) rather than shipping a separate editor. It also has a working drag-and-resize gesture layer for the clock (`BoxGestures.kt`, per-mode layouts in `ClockBox.kt`, with rubber-band bounds and a staged draft). That is the same pattern LockStar uses for every item, and it is the obvious base for a general item canvas.

| LockStar feature (version) | GoodNoth today | Assessment |
|---|---|---|
| Clock style, font, colour, weight (stock sheet, One UI 7; ClockFace for custom) | Custom clock: fonts, colours, liquid glass, digit animations, depth/subject warp | **GoodNoth ahead.** LockStar adds no clock controls; depth on Samsung is a sticker hack |
| Clock free drag and border resize (stock, One UI 7) | Size/position box in Small/Static/Dynamic modes, per-mode layout | **Parity or better** (per-mode layouts, warp-aware bounds) |
| Notifications anchored to clock; Cards collapse with a bottom clock (One UI 7) | Notifications follow the clock | **GoodNoth ahead.** Avoids Samsung's bottom-clock regression |
| Notification styling, clock off (removed in One UI 7) | Not present | No action; LockStar itself dropped both |
| Separate AOD clock settings (AOD app 8.7.99.11, One UI 6.1 era; change/remove AOD clock, One UI 7) | Separate AOD clock size, weight, transition | **GoodNoth ahead** on current versions |
| Date above clock toggle (stock, One UI 7) | Date format | **GoodNoth ahead.** No LockStar date-format control exists |
| Corner shortcut remap incl. torch (stock, One UI 7) | Corner shortcut remapping | **Parity** |
| Item visibility (pre-7 Items tab); stock widget row | Hide Nothing's widget area | Parity in spirit; LockStar 7+ removes items via trash instead |
| Free placement of non-clock items, trash pill, Reorder/layers (One UI 7) | None | **Gap.** Foundation for the next four rows |
| Third-party widgets anywhere, corner rounding (7; rounding 8.0) | None on lock screen or AOD | **Gap.** Needs SystemUI-side AppWidgetHost and reboot-safe listening |
| Stickers: resize, rotate, alpha (One UI 7) | None | **Gap.** Simple image item once the canvas exists; overlaps with depth use |
| Custom text on lock screen and AOD (8.0) | Custom idle line in the bottom text (lock screen and AOD) | **Partial.** No free-placed text item; spec unknown beyond placement and AOD luminance |
| Favourite apps tray, up to 6, alignment (One UI 7) | None | **Gap.** Movable item that expands a fan of icons |
| Help text hide/opacity/colour/move (One UI 7) | Stock, custom idle text or a detailed charging line; font, weight, size, caps, colour picker, opacity, reset (lock screen and AOD) | **GoodNoth ahead**, except hiding it and moving it |
| Lock icon: 5 styles, custom image, colour (One UI 7) | None | **Gap.** Small, self-contained hook |
| Lock screen timeout (One UI 7) | None | **Gap.** Small; keyguard-only screen-off delay, capped at the system value |
| Manual AOD brightness as a ceiling (8.5 / 8.0) | None | **Gap.** Clamp doze brightness; must dim overlays too |
| Fingerprint unlock effects (8.0) | None | **Gap.** Overlay anchored to the Phone (2) sensor rect |
| Unlock animations, 12 types, duration + interpolator (8.5; Flip cover 9.0) | None | **Gap.** Keyguard-exit hook plus AGSL shaders; respect Reduced animations |

## Conclusion

LockStar's One UI 7–9 feature set splits into three engineering tiers. The tiers are my own grouping of the features above; the build order and the AOD rules are my recommendation. **Cheap, self-contained hooks**: help text styling, lock icon styling, lock screen timeout, AOD brightness ceiling. **One shared item canvas** that serves widgets, stickers, text and the favourite-apps tray, using the same drag, trash, z-order and per-page (lock / AOD) lists. **Motion**: fingerprint effects and unlock animations. The canvas tier is where the real cost lies, and GoodNoth's clock box gestures and draft staging already solve the hardest editor UX for one item. Generalising them rather than writing a parallel system is the efficient path. Samsung's history marks the two traps to avoid. Widget hosting must survive reboots and long uptimes, and LockStar was still failing at this in September 2026. AOD and lock screen item lists should be independent, unlike Samsung's delete-everywhere coupling.

**Status, 29 October 2026:** GoodNoth's version of help text is built, named bottom text (see the table). The lock screen timeout was dropped because Nothing's Settings already has one. Next in order: lock icon, AOD brightness, the item canvas, then fingerprint effects and unlock animations.

Because 9.0.00.5 froze the 8.5 feature set, a GoodNoth implementation of everything above is a complete match for the newest LockStar. The documented spec ends at names, option lists and one-line visual descriptions, though. Before committing to pixel-level parity for text styling, the corner-rounding control, unlock animation defaults and the fingerprint effect timings, someone needs to capture screen recordings from a One UI 8.5/9 device. In GoodNoth's own area, the clock, there is nothing left to copy: LockStar delegates the clock to stock One UI and ClockFace, and GoodNoth's clock goes further than both.
