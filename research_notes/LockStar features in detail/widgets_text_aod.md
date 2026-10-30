# LockStar (Samsung Good Lock): widgets, custom text and AOD on One UI 9, with fallback to 8.5 / 8.0 / 7

Research date: 2026-10-29. Package: `com.samsung.systemui.lockstar`. The AOD app it drives is `com.samsung.android.app.aodservice`.

**Scope note (One UI 9 first):** LockStar **9.0.00.5** is the current build, released 2–10 Jul 2026 (sources disagree on the exact date). Its changelog has only two lines: "Official release for One UI 9.0" and "Support for unlock animation on Flip cover screen" ([Threads repost of changelog](https://www.threads.com/@umangkanani_/post/DanFm1sAiUb/lock-star-v-update-is-now-officially-available-in-the-good-lock-app-whats-new/), [SamMobile, updated 2 Jul 2026](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/), [SammyFans, 3 Jul 2026](https://www.sammyfans.com/2026/07/03/samsung-lockstar-navstar-display-assistant-one-ui-9-0-support/)). Before this update, LockStar was greyed out in Good Lock's Plugins list on One UI 9 ([SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/)). **No source documents any change to widgets, text, AOD sync or AOD brightness in 9.0.00.5.** On One UI 9 these features therefore appear to carry over from 8.5.00.x, with one confirmation of the item list from a Fold 8 guide (see section 1). Each detail below is labelled with the One UI or LockStar version it was sourced from. Inference: the 9.0 release is a port of 8.5.00.10's feature set, since its changelog adds nothing else.

**Stock One UI 9 lock screen/AOD changes (context):** The stable changelog (Android Police, 28 Sep 2026) has one lock screen item: "New Lock screen clock: The default clock on your Lock screen has been redesigned with a cleaner and more modern look … that adapts to match your wallpaper". It has **no Always On Display item and no Now Bar item**, and the only widget item is a Bixby home screen widget ([Android Police](https://www.androidpolice.com/with-the-release-of-the-one-ui-9-changelog-samsung-details-everything-coming-to-phones/)). Beta coverage also mentions a "dynamic glowing wave effect", an adaptive clock font, and a lock screen music player with a colourful waveform animation ([BigGo Finance](https://finance.biggo.com/news/IHzgA54BmHHDnbgydFgZ), search snippet, secondary). SammyGuru's One UI 9 feature list (26 Sep / 13 Oct 2026) reports no lock screen look changes and no AOD changes. It does report: new Health and Reminder widgets on the Flip 8 FlexWindow, an "Optimized Wallpaper" for the Fold 8 cover screen, and a lockout after 13 wrong unlock attempts on devices that launched with One UI 9 ([SammyGuru](https://sammyguru.com/one-ui-9-features/)). On One UI 9, cover-screen wallpapers can be auto-positioned so key parts of the image stay clear of clocks and widgets ([Gadget Hacks](https://samsung.gadgethacks.com/news/one-ui-9-motion-photo-wallpaper-which-phones-support-it/), search snippet). Stock lock screen widgets on One UI 9 appear to remain the small 1–2 widgets under the clock; I found no source describing a change.

Version timeline found (with dates):
- **7.0.00.14**: first One UI 7 build, around 13–16 Mar 2025 ([SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/), [Tech Outlook](https://www.thetechoutlook.com/news/apps/samsungs-lockstar-app-v7-0-00-14-now-supports-the-one-ui-7-custom-skin/), [SammyFans](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/))
- **7.0.01.5**: One UI 8 support plus fingerprint unlock animation; at first not on the Galaxy Store ([SamMobile](https://www.sammobile.com/news/samsung-offers-way-to-customize-fingerprint-unlock-animation/))
- **7.0.01.9**: 15 Aug 2025. Fixes for One UI 8 lock screen widgets and the Fold 7 cover-screen AOD ([SammyFans](https://www.sammyfans.com/2025/08/15/samsung-lockstar-brings-peace-back-to-one-ui-8-lock-screen-and-aod/))
- **7.0.01.10**: "One UI 8 or higher only", fixes lock screen widget errors (search snippet of [APKMirror](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/); the page itself returned 403)
- **8.5.00.8**: 14 Jan 2026. Adds One UI 8.5 unlock animations and full-screen-AOD manual brightness; the One UI 8.0+ part adds Text and widget corner rounding ([SammyFans](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-lockstar-update-rolling-out/), [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/))
- **8.5.00.10**: around Feb 2026 (SamMobile page last updated 17 Feb 2026). Changes the brightness range, adds the Swirl animation, fixes brightness for 'Add text' items on the AOD, and restores the manual brightness option on non-full-screen-AOD devices ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/))
- **9.0.00.5**: 2–10 Jul 2026 (APKMirror reportedly lists 8 Jul). Official One UI 9.0 (Android 17) support and Flip cover-screen unlock animation. Nothing else is listed (see scope note)

## 1. Widgets anywhere: how they are added, sizes, placement, stacking, allowed widgets, updates, corner rounding

### Takeaway
On stock One UI 7+, you can add only one or two small "mini" widgets in a fixed row under the clock. LockStar (One UI 7+) adds a "LockStar" pill to the stock lock screen editor. From there you pick "App widgets", which accepts any third-party app widget, including KWGT. Each widget is placed by free drag anywhere on the lock screen and the AOD, can overlap others, and has its z-order set with a "Reorder" action. Widget updates on the lock screen were unreliable in One UI 7–8, with stale content, widgets lost after a reboot, and widgets that disappear. One UI 8.0+ (LockStar 8.5.00.8, Jan 2026) added a corner-rounding control for lock screen widgets. I found no description of what that control looks like.

### Cited Findings
**One UI 9 (Galaxy Z Fold 8, LockStar 9.0.x)**
- A Fold 8 / One UI 9 settings guide lists the LockStar lock screen items as "app widgets, favourite apps, stickers, text and help text", plus settings for "lock screen timeout, lock icon and unlock animation". The AOD page has "app widgets, stickers and text, as well as adjust the AOD brightness" — [Croma Unboxed](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity) (search snippet only; the page returned 403). This is the only One UI 9-era source confirming the item list, and it matches the 8.5 feature set exactly.
- I found no One UI 9-specific report about widget sizing, update reliability or corner rounding. The Sep 2026 "widget disappears / already applied" bug (below) was reported on a Z Fold 8, which ships with One UI 9, so it probably applies to LockStar 9.0.x — [SammyFans, 2 Sep 2026](https://www.sammyfans.com/2026/09/02/samsung-confirms-fix-for-lockstar-widget-disappearing-issue/)

**Stock baseline (what LockStar extends; One UI 7 wording, no One UI 9 change found)**
- Stock One UI 7.0+ flow: long-press an empty area of the lock screen, tap the "Add widgets" area, "select and add one or two widgets" to show on the lock screen or AOD, then tap Done — [Samsung support (AE)](https://www.samsung.com/ae/support/mobile-devices/how-to-add-widgets-on-the-lock-screen-and-aod-in-one-ui-7-or-later/)
- One UI 7 removed the older full-size widget carousel that opened when you tapped the clock (the FaceWidgets of One UI 6.x and earlier). The lock screen widgets it keeps are "much smaller than regular widgets" — [Android Central](https://www.androidcentral.com/apps-software/samsungs-new-one-ui-7-beta-killed-a-handy-lock-screen-feature) (search snippet)

**LockStar entry point and picker**
- In One UI 7, LockStar settings are built into the preloaded (stock) lock screen editor — [SammyFans, 13 Mar 2025](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)
- Flow: in the lock screen editor, "tap LockStar at the bottom, select App widgets and pick your widgets, then tap Done" — [SammyGuru, via search snippet](https://sammyguru.com/how-to-use-lock-screen-widgets-in-one-ui-7-on-your-galaxy-phone/) (I did not fetch this page)
- Items on the lock screen page: App Widgets, Favorite apps, Stickers, Help Text, Lock screen timeout, Lock Icon. "App Widgets and Stickers will also be available on the AOD display page" — [The Tech Outlook](https://www.thetechoutlook.com/news/apps/samsungs-lockstar-app-v7-0-00-14-now-supports-the-one-ui-7-custom-skin/) (search snippet)
- "Third-party app widgets … let you add any app widget to the lock screen." The author says this helps people who build setups with KWGT — [SammyGuru, 14 Mar 2025](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- A user review of One UI 7 lists these as new: widgets addable "anywhere on the lock screen and AOD", more than 4 lock screen widgets, and freely movable favourite apps — [Samsung Community EU "LockStar on One UI 7.0 – Full Review"](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454). The page returned 403, so this comes from a search snippet and is a single user source.

**Placement, moving, stacking, deleting**
- Move: "tap and hold, then drag it to its new location". LockStar "remov[es] most restrictions the system editor had" — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Can be moved: the clock, third-party widgets, stickers and help text. Cannot be moved: the lock icon, non-expanding shortcuts and the Now Bar — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Delete: drag the element to the bottom until a trash icon appears, "Hover over it until the pill turns red, and then let go" — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Widgets can overlap. "Reorder" moves a stacked widget to the front or back; the author says "Layers" would be a better name — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Stickers can be resized, rotated and made transparent — [SammyGuru (overlap bug article, quoting a Good Lock moderator)](https://sammyguru.com/samsung-confirms-lockstar-widget-overlap-issue-on-one-ui-7-fix-incoming/)

**Update behaviour and bugs**
- User review: widget contents "update extremely slowly" and "stop updating after 1 day of device up time". Widgets do not reload after a restart; you have to open LockStar manually to reload them — [Samsung Community EU review](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454) (search snippet, single user)
- The same review says double-tapping an AOD widget to interact with it was removed in One UI 7 — same source (search snippet; written before the 7.0.00.14 release)
- A Samsung moderator acknowledged that widget settings are not saved after restarting the phone, with a fix promised — [SammyFans, 16 Jul 2025](https://www.sammyfans.com/2025/07/16/samsung-confirms-lockstar-widget-bug-fix-for-galaxy-devices/) (search snippet)
- Overlap bug (One UI 7, Apr 2025): widgets added through LockStar also appeared in Quick Settings and the notification panel. A reboot fixed it only until it came back. The Good Lock moderator named the sticker widget specifically — [SammyGuru, 3 Apr 2025](https://sammyguru.com/samsung-confirms-lockstar-widget-overlap-issue-on-one-ui-7-fix-incoming/)
- Disappearing bug (Sep 2026, S24+ and Z Fold 8): a Music Player widget is added, then vanishes on the lock screen. Adding it again fails with "already applied". Samsung said it would be fixed in a future update — [SammyFans, 2 Sep 2026](https://www.sammyfans.com/2026/09/02/samsung-confirms-fix-for-lockstar-widget-disappearing-issue/)
- Fold 7 cover-screen AOD would not apply widgets or stickers until 7.0.01.9 (15 Aug 2025) fixed it. The same release fixed a "system-wide" lock screen widget issue on One UI 8 and a brightness issue on the cover-screen AOD — [SammyFans](https://www.sammyfans.com/2025/08/15/samsung-lockstar-brings-peace-back-to-one-ui-8-lock-screen-and-aod/)

**Corner rounding (One UI 8.0+)**
- LockStar 8.5.00.8 (Jan 2026), in its "Supported on One UI 8.0 or higher" section, added a "corner rounding" option for lock screen widgets, listed next to a fingerprint-effect fix — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/), [S M A Sithick on X](https://x.com/smasithick/status/2011358738947694603). SamMobile shows the changelog only as an image, so I could not get the exact wording. One search summary called it an "adjustment" listed among the bug fixes.

### Inferences
- How it likely works: the LockStar host binds widgets with an `AppWidgetHost` living in SystemUI or the AOD service. That would explain the stale updates: RemoteViews updates stop once the host is no longer listening after reboot or a long uptime, until the LockStar app process restarts the host. A re-implementation on Nothing OS should call `startListening()` from a component that survives reboot (a SystemUI hook) and re-bind on `BOOT_COMPLETED` and user unlock.
- "Corner rounding" most likely applies a clip radius to the widget host view, using `clipToOutline` with a rounded `ViewOutlineProvider`, set per widget or globally by a slider. This is unconfirmed (see Gaps).
- The model to copy: free x/y position, scale, z-order and opacity for each item, stored separately for each page (lock screen and AOD).

### Gaps
- I found no source for widget size or width limits, a resize handle, or snapping/grid behaviour. My guess is pinch or corner-handle resizing like stickers, but nothing confirms it.
- No source showed how the corner rounding control looks (slider or toggle, range, per widget or global), or that it applies on the AOD.
- I could not confirm whether every provider is allowed or some are filtered (for example widgets with configuration activities, or `widgetCategory=keyguard`). Sources only say "any app widget".
- Reddit and XDA threads did not turn up, and the APKMirror changelog pages returned 403.

## 2. Stickers on the lock screen and AOD

### Takeaway
Stickers are freely placed image elements: Samsung sticker packs, emoji, or your own images. They are available on both the lock screen and the AOD page. You can move, resize, rotate and change the transparency of each one.

### Cited Findings
- The AOD page offers only Widgets and Stickers. The lock screen page has more options — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/), [Tech Outlook](https://www.thetechoutlook.com/news/apps/samsungs-lockstar-app-v7-0-00-14-now-supports-the-one-ui-7-custom-skin/)
- Sticker widget: resize, rotate and transparency options — [SammyGuru (moderator quote)](https://sammyguru.com/samsung-confirms-lockstar-widget-overlap-issue-on-one-ui-7-fix-incoming/)
- Stickers are added from LockStar's Stickers option; size, position and rotation are adjustable. Transparency also appears in One UI 6.1-era posts (older) — [SammyGuru depth-wallpaper guide](https://sammyguru.com/how-to-get-depth-wallpaper-on-your-samsung-galaxy-device/), [Samsung Members](https://r2.community.samsung.com/t5/Tech-Talk/What-Elements-Can-You-Customize-on-the-Lock-Screen/td-p/15768766) (search snippets)
- A known trick: put a cut-out of the wallpaper's subject in as a sticker layered above the clock to fake a depth effect — [SammyGuru depth guide](https://sammyguru.com/how-to-get-depth-wallpaper-on-your-samsung-galaxy-device/) (title and snippet)
- Beebom describes the One UI 8.0 text item as letting users place "personalised messages or stickers directly on the lock screen" — [Beebom](https://gadgets.beebom.com/news/samsung-one-ui-8-5-lockstar-update-brings-unlock-animations-aod-brightness-controls) (search snippet)

### Inferences
- Stickers are probably drawn as plain image views with a transform (translation, scale, rotation, alpha), using the same drag and trash handling as widgets.

### Gaps
- I could not confirm which sticker sources are offered in the One UI 7/8 builds (Samsung packs, AR emoji, gallery images).

## 3. Custom text ("Add text") on the lock screen and AOD (One UI 8.0+)

### Takeaway
LockStar 8.5.00.8 (14 Jan 2026) added a "Text" feature for One UI 8.0 and higher. It lets you place free-form custom text on the lock screen, and separately on the AOD page. To add it: lock screen page, "Add Text"; or tap "Always On Display", then "Add Text"; then tap Done. Release 8.5.00.10 (Feb 2026) changed how bright Add text items are on the AOD. I found no source listing font, colour or size options.

### Cited Findings
- **One UI 9:** "text" is still listed as an item on both the lock screen and AOD pages of LockStar on the Fold 8 — [Croma Unboxed](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity) (search snippet). The Android Police walkthrough below (30 Aug 2026, "before One UI 9") describes the 8.5 flow.
- Changelog for 8.5.00.8 under "Supported on One UI 8.0 or higher": "Added 'Text' feature". SamMobile: "a new text feature that allows you to place custom text on the lock screen" — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/), APKMirror changelog (search snippet)
- Steps: open LockStar, choose "Add Text" (lock screen); for the AOD, tap "Always On Display", then "Add Text"; tap Done (top right) to save. If you leave without going back to the LockStar start screen and tapping Done, changes are lost — [Android Police, 30 Aug 2026](https://www.androidpolice.com/good-lock-customizations-to-try/)
- 8.5.00.10 (One UI 8.0 section): "Adjusted AOD brightness for 'Add text' items" — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)
- A general (not One UI 8-specific) LockStar description says each lock screen element can be tapped to change its font, colour and size — [Beebom guide](https://gadgets.beebom.com/guides/samsung-good-lock-explained) (search snippet; older and generic)

### Inferences
- The AOD brightness fix suggests text items are drawn at their own luminance, probably bright white or user-set colours. These looked too bright or too dim compared with the clock on the AOD. A re-implementation should scale text alpha and luminance together with the AOD brightness value, the same way it does for the clock.
- The text item probably behaves like other LockStar elements: dragged, moved to the trash, resized, and saved separately for the lock screen and the AOD, since you add it from each page separately.

### Gaps
- I found no source documenting font choices, colour picker, size range, alignment, multi-line support, background or shadow. These need a hands-on check or a screenshot or video source.

## 4. AOD sync: how the lock screen and AOD layouts relate since One UI 7

### Takeaway
Since One UI 7, LockStar's editor has two pages or tabs, Lock screen and Always On Display. The AOD page is cut down to Widgets and Stickers (and, from One UI 8.0, Add text and the brightness setting). On release (Mar 2025), items were not fully independent: deleting something on the AOD also deleted it from the lock screen. So the layout is partly synced. Separate AOD clock settings through LockStar go back to AOD app 8.7.99.11 (Mar 2024, One UI 6.1 era, older behaviour).

### Cited Findings
- **One UI 9:** the two-page split (lock screen page and AOD page) is still described for the Fold 8. The AOD page holds app widgets, stickers, text and AOD brightness. Favourite apps, help text, lock icon, timeout and unlock animation are lock screen only — [Croma Unboxed](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity) (search snippet). I found no One UI 9 source on whether deleting an item on one page still deletes it on the other.
- "Lockstar shows separate tabs for AOD (Always on Display) and lock screen customizations." Tapping Always On Display switches to that style "with fewer options available, only Widgets and Stickers" — [SammyGuru, 14 Mar 2025](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- "Deleting stuff on AOD deletes them on the lock screen too". The author wonders why there are separate tabs ("Maybe it's a work in progress") — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/) (single source)
- Stock One UI 7 support wording treats the 1–2 widgets as shown "on the lock screen or AOD" — [Samsung support](https://www.samsung.com/ae/support/mobile-devices/how-to-add-widgets-on-the-lock-screen-and-aod-in-one-ui-7-or-later/)
- AOD app (`com.samsung.android.app.aodservice`) 8.7.99.11, uploaded 30 Mar 2024, targets Android 14. Release note: "Fixed to provide separate AOD clock settings through Goodlock - LockStar" — [APKMirror](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/always-on-display/always-on-display-8-7-99-11-release/) (search snippet). **Flag:** this is a One UI 6.1 version, not a One UI 8 requirement. Current AOD builds are 8.9.65.x / 8.9.66.x.
- The AOD page in One UI 8/8.5 also holds "AOD Auto Brightness" (see section 5) and "Add Text" — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)

### Inferences
- A workable model: one shared list of items with a per-screen visibility or position override. That would explain why deleting on one page removes the item everywhere. A cleaner re-implementation would keep separate lists for the lock screen and the AOD, with an optional "copy from lock screen" action.
- On the AOD page the editor likely previews on a black (or dimmed full-screen wallpaper) background, showing only AOD-capable elements.

### Gaps
- I could not confirm whether the delete-sync behaviour was changed in later builds (7.0.01.x / 8.5.x).
- I could not confirm whether clock position and style can differ between the lock screen and the AOD in One UI 7/8 LockStar (the 2024 note suggests a separate AOD clock existed in 6.1).
- No screenshot-level description of the AOD editor page was found.

## 5. AOD manual brightness (One UI 8.0 / 8.5)

### Takeaway
LockStar 8.5.00.8 (14 Jan 2026) added manual AOD brightness, at first only on One UI 8.5 "Full Screen AOD" models (devices that can show the wallpaper on the AOD, such as the S24 and newer flagships). The control: LockStar, then "Always On Display", then "AOD Auto Brightness". Turn the auto toggle off to get a slider, then tap Done. Auto mode is the brightest level, and the manual slider can only go lower (Ice Universe). Release 8.5.00.10 (around Feb 2026) adjusted the manual range on full-screen AOD and fixed the missing manual option on non-full-screen AOD devices under One UI 8.0.

### Cited Findings
- **One UI 9:** "adjust the AOD brightness" is still listed on LockStar's AOD page (Fold 8) — [Croma Unboxed](https://www.croma.com/unboxed/samsung-fold-8-settings-productivity) (search snippet). The 9.0.00.5 changelog does not change brightness, and the stock One UI 9 changelog has no AOD item — [Android Police](https://www.androidpolice.com/with-the-release-of-the-one-ui-9-changelog-samsung-details-everything-coming-to-phones/). Inference: the 8.5.00.10 behaviour below carries over.
- 8.5.00.8 changelog, One UI 8.5 section: "[Full Screen AOD models] Added support for manual AOD brightness adjustment" — [SammyFans, 14 Jan 2026](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-lockstar-update-rolling-out/), [S M A Sithick on X](https://x.com/smasithick/status/2011358738947694603)
- Limited to devices that support full-screen AOD wallpapers, such as the Galaxy S24 and newer high-end models — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)
- "You can manually adjust the brightness of the AOD, with the automatic mode being the highest, and you can manually set it to a lower brightness" (motivation: being blinded at night) — [Ice Universe on X, ~14 Jan 2026](https://x.com/UniverseIce/status/2011341813886697632) (single leaker source)
- UI: LockStar, then "Always On Display", then "AOD Auto Brightness"; turn the auto toggle off, adjust the slider, tap Done — [Android Police, 30 Aug 2026](https://www.androidpolice.com/good-lock-customizations-to-try/)
- 8.5.00.10: "Adjusted manual brightness range for Full screen AOD" (One UI 8.5) and "Fixed missing manual brightness option on non-Full screen AOD devices" (One UI 8.0) — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)
- SammyFans says manual brightness gives better visibility in strong sunlight, predictable brightness at night, and more control for users worried about burn-in — [SammyFans](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-lockstar-update-rolling-out/) (editorial reasoning)

### Inferences
- The fix in 8.5.00.10 ("non-full-screen AOD missing option") suggests that by then manual brightness was meant to be available on One UI 8.0 too, not only 8.5.
- Implementation on Nothing OS: AOD brightness is normally set by the doze brightness or ambient light sensor mapping. A manual mode would clamp it to a user value no higher than the automatic level (matching Samsung's behaviour where auto is the ceiling), and should also dim the wallpaper layer and the overlay items (text, widgets).

### Gaps
- No numeric range (nits or percent) was found, and no detail on how many slider steps there are.
- The caller asked about "AOD app v8.7.99.11 as a requirement". The only 8.7.99.11 note found is from Mar 2024 and is about separate AOD clock settings, not brightness. I found no AOD app version requirement for manual brightness.

## 6. Full-screen AOD wallpaper interplay, burn-in protection, limitations

### Takeaway
Little LockStar-specific documentation exists. What is confirmed: brightness controls are tied to "Full Screen AOD" models. On the Fold 7 cover screen, widgets and stickers did not work on the AOD until 7.0.01.9. LockStar's AOD page offers fewer element types than the lock screen. I found no source for "widgets disabled with image clocks or a ClockFace custom clock", or for LockStar-specific burn-in measures.

### Cited Findings
- Manual brightness is gated to "Full Screen AOD models" (8.5.00.8) and later extended or fixed for non-full-screen devices (8.5.00.10) — [SammyFans](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-lockstar-update-rolling-out/), [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)
- Fold 7 cover-screen AOD broke and would not apply widgets or stickers; fixed in 7.0.01.9 (15 Aug 2025), together with a cover-screen AOD brightness fix — [SammyFans](https://www.sammyfans.com/2025/08/15/samsung-lockstar-brings-peace-back-to-one-ui-8-lock-screen-and-aod/)
- AOD page elements are limited to Widgets and Stickers (One UI 7) — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Removed in One UI 7: custom lock screen notification styling in LockStar (confirmed by a moderator) — [SammyFans, 22 Mar 2025](https://www.sammyfans.com/2025/03/22/samsungs-one-ui-7-ditches-lock-screen-notification-customization-in-lockstar-app/)
- One UI 8.5 unlock animations need "Reduced animations" turned off in accessibility settings (worth knowing for any lock screen effects) — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)

### Inferences
- A re-implementation should apply standard AOD burn-in protection to all overlay items: a small periodic pixel shift, a brightness cap, and a dim or blurred wallpaper. Samsung's stock full-screen AOD does this for the wallpaper, but I did not find a source saying LockStar does it for widgets or text.

### Gaps
- No source confirmed that widgets are disabled with image clocks, Clock Face or custom clock widgets. Treat this as unverified.
- I found nothing on how full-screen AOD wallpaper dimming interacts with LockStar widgets (whether widgets render in colour or as monochrome on the AOD).
- I found nothing on LockStar's own burn-in measures (pixel shift of widgets or text on the AOD).
- Several key pages (APKMirror changelogs, Samsung Community EU review, WhistleOut LockStar review) returned 403. A browser-based pass or YouTube walkthroughs would be needed for visual specifics such as sizes, the corner-radius control and text styling.
