# LockStar: lock screen layout editor and item customisation (One UI 9 first, fallback 8.5 / 8.0 / 7)

**Scope note (One UI 9 first).** Current LockStar is **9.0.00.5**, released around 2026-07-02. Its whole changelog is "compatible with One UI 9.0" plus "Flip cover screen unlock animation support". SammyGuru: "For other devices, this update doesn't appear to introduce any new features" ([SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/), [SammyGuru 2026-07-03](https://sammyguru.com/lockstar-navstar-samsung-one-ui-9-support/), [Threads repost of changelog](https://www.threads.com/@umangkanani_/post/DanFm1sAiUb/lock-star-v-update-is-now-officially-available-in-the-good-lock-app-whats-new/)). Before 9.0.00.5, LockStar was greyed out / non-working on the One UI 9 beta (same sources). The stable One UI 9 changelog (Android Authority, 2026-09-28) has **no line about the lock screen editor, lock screen notifications or AOD**. Its only lock screen line is a redesigned default clock, "cleaner and more modern", that "adapts to match your wallpaper" ([Android Authority](https://www.androidauthority.com/galaxy-s26-one-ui-9-stable-us-rollout-changelog-3715904/)).

**So no source describes a One UI 9 change to LockStar's layout editor or items.** Every editor detail below comes from One UI 7 / 8.x sources, labelled by version. Assume it carries over to One UI 9, because 9.0.00.5 is a compatibility release, but this is **unverified on One UI 9**. Extra One UI 9 points:
- **[One UI 9]** Users still open the editor by long-pressing (lock screen, or home screen > Wallpaper and style > lock screen). Clock style, colour and font are edited there. Users bothered by a new leading zero on the hour were told to pick another stock style, or to build their own in the **ClockFace** Good Lock module — search snippet of [US Community "Lock screen clock after One UI 9 update"](https://us.community.samsung.com/t5/Galaxy-S25/Lock-screen-clock-after-One-UI-9-update/m-p/3684380) (snippet only, user reports). This confirms ClockFace custom clocks still feed the stock clock picker on One UI 9.
- **[One UI 9]** SammyGuru's module guide (2026-09-07) captions a screenshot "The LockStar module in Good Lock on One UI 9, editing the lock screen layout and clock". It lists control over "clock, widgets, notification style, shortcut buttons, unlock animations, and the fingerprint effect" ([SammyGuru](https://sammyguru.com/samsung-good-lock/)). This is a generic description. "Notification style" contradicts the One UI 7 removal (§4) and is likely boilerplate, so low confidence.
- **[One UI 9, low-quality source]** AhmedTechHacks (2026-06) claims a "Dynamic Lock Screen Layout" that moves the clock and widgets away from faces and objects in the wallpaper. No settings or mechanism are given, and the source is unsourced SEO content, so treat it as unverified ([AhmedTechHacks](https://www.ahmedtechhacks.com/2026/06/one-ui-9-lock-screen-widgets.html)).
- **[One UI 9, leaked internal build]** The lock screen media player was redesigned: title and artist overlaid on the album art, a waveform progress bar, and a "This Phone" output chip ([SamMobile](https://www.sammobile.com/news/one-ui-9-lock-screen-media-player-widget/), search snippet only).

Research date: 2026-10-29. ~24 tool calls. Several primary sources (eu.community.samsung.com review thread, WhistleOut, r2 community, Samsung UAE support) returned 403/DNS errors, so some claims rest on search-engine snippets of those pages. These are marked "(snippet only)".

Version timeline found:
- LockStar **7.0.00.14**: first One UI 7 build. Integrated into the stock lock screen editor; release reported 2025-03-13 ([SammyFans](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)).
- LockStar **7.0.1.10**: fixes Adaptive (Stretch) Clock on Android 16 / One UI 8. Samsung says 7.0.00.14 breaks it there ([Samsung US support](https://www.samsung.com/us/support/troubleshoot/TSG10007610/)).
- LockStar **7.0.01.5**: APKMirror lists One UI 8 support and a Flip 6 clock display/edit fix (search snippet of [APKMirror](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-5-release/), not fetched).
- One UI 8.0 cycle: fingerprint-unlock effects ([SammyFans 2025-07-22](https://www.sammyfans.com/2025/07/22/one-ui-8-lockstar-will-enhance-lock-screen-personalization-with-new-fingerprint-features/), search result only) and "Add text" items.
- One UI 8.5 Good Lock, announced 2026-01-21: unlock animations, custom text on lock screen and AOD, manual AOD brightness ([SammyFans](https://www.sammyfans.com/2026/01/21/one-ui-8-5-good-lock-is-official/)).
- LockStar **8.5.00.10** (page updated 2026-02-17): adds the "Swirl" unlock animation, adjusts the Full-screen AOD brightness range, improves status-bar visibility on the unlock-animation edit screen. One UI 8.0 side: AOD brightness adjusted for "Add text" items ([SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)).

---

## 1. Entering the editor and what the editor UI looks like (sources: One UI 7; One UI 9 entry path confirmed by users)

### Takeaway
Since One UI 7 there is no separate LockStar editor. You long-press the lock screen (or go to Settings > Wallpapers and style) to open Samsung's stock lock screen editor. LockStar adds a single **"LockStar" button** at the bottom of that editor, which opens a list of extra options. Elements are edited directly on a live preview: tap to select, hold and drag to move, drag a selection border to resize, and drag to a bottom trash target to delete. The old tabbed "Position / Wallpaper / Clock / Items" editor existed only up to One UI 6.

### Cited Findings
- 7.0.00.14 integrates LockStar settings "with the preloaded lock screen editor", so you edit lock screen settings "within the same interface". It can be opened "quickly by long-pressing on the lock screen". The article says the UI is "fresh" and "easier to use" — [SammyFans 2025-03-13](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)
- The editor keeps the stock options (clock styles, shortcut changer) and adds "a new button, labelled as LockStar". Older versions were reached only through the Good Lock app, which "remains an option" — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/) (article dated ~2025-03-14)
- Options behind the LockStar button (One UI 7):
  - **App widgets**: third-party widgets.
  - **Favourite apps**: an expandable shortcut that pops out up to 6 extra apps, with alignment options for the pop-out.
  - **Stickers**: from Gallery or sticker packs in Galaxy Store.
  - **Help text**: the text between the Now Bar and the fingerprint sensor. It can be disabled, and its opacity and colour changed.
  - **Lock screen timeout**.
  - **Lock icon**: 5 styles, a custom image, colour options. It shows at the top of the screen.
  - **Reorder items**: brings stacked widgets to the front or sends them to the back. The author says it "should have been called Layers".

  Source: [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- Steps to add a widget: "Tap and hold on the lock screen to edit it, tap LockStar at the bottom, and choose App Widgets". Once a widget is added, tapping it lets you resize it or change its transparency — search summary of [XDA](https://www.xda-developers.com/customize-lock-screen-samsung-device/) / [MakeUseOf](https://www.makeuseof.com/use-lock-screen-widgets-samsung-phone/) (snippet only; menu wording unverified)
- The stock One UI 7 editor can also be opened from Settings > Wallpapers and style > tap the lock screen preview. "Done" at the top right saves — [Beebom 2025-01-23](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- AOD has its own tab or mode in the same editor, with fewer options (only Widgets and Stickers). Deleting an item on AOD also deletes it from the lock screen — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Older (One UI 4.1, 2022):** the editor was titled "Edit Lock Screen Layout" and had four tabs: "Status, Wallpaper, Clock, and Items", plus a "Location" tab for moving elements — [SammyFans 2022-03-10](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/)
- **Older (2020, One UI 2/3):** the tabs were Position, Wallpaper, Clock, Items — [SammyFans 2020-11-17](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/)

### Inferences
- To replicate the One UI 7+ model: one editor overlaid on the real lock screen, with a bottom toolbar holding the stock buttons and an extra "LockStar" entry. That entry opens a sheet of add-ons. Adding one places it on the canvas, where you manipulate it directly. There are no separate tabs per category any more.
- Layering (z-order) between overlapping items is a first-class concept, exposed only as front/back reordering.

### Gaps
- No source describes the exact look of the selection box: handle count, colour, or whether the box has corner handles versus a full border. Beebom only says "white borders" (see §2).
- No exact list of the bottom toolbar buttons on One UI 8/8.5. No source showed it changing after One UI 7.

---

## 2. Which elements can be moved and resized; free placement or snapping; limits (sources: One UI 7; no One UI 8/9 source)

### Takeaway
On One UI 7+ the clock, third-party widgets, stickers, help text, and (from 8.0) text items move freely by hold-and-drag. Widgets can overlap and stack. You resize the clock by dragging its border, and widgets after tapping them. Movement is restricted for the lock icon, the fixed corner shortcuts, and the Now Bar. No source describes a grid, snapping, or alignment guides. Before One UI 7, LockStar also let you move the notification ribbon. Its only documented restriction was a reserved strip at the top for the status bar.

### Cited Findings
- **Movable on One UI 7:** clock, third-party widgets, stickers, help text. **Not movable:** lock icon, non-expanding shortcuts, Now Bar. Gesture: "tap and hold" an element, then drag it. Multiple widgets can be stacked. Delete: drag the element to the bottom until a trash icon appears, hover until the pill "turns red", then release — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Stock One UI 7 clock:** hold and drag it anywhere (free placement; no presets mentioned). Resize it with "the white borders around the clock" — [Beebom 2025-01-23](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- The clock is resized by "dragging one of the four corners" — search snippet attributed to [Samsung US widgets support](https://www.samsung.com/us/support/answer/ANS10000945/) / third-party guides (snippet only; the search summary itself said the official page did not confirm this)
- **Widget resize:** possible, but "only within a small range" (2023, One UI 5.1-era LockStar). Large 4x3 and 4x4 widgets render with clipped edges, and widgets "can't occupy the entire left-to-right edge of the display" — [Android Police 2023-08-04](https://www.androidpolice.com/good-lock-widgets-aod/) (older)
- On the One UI 7 beta, LockStar widgets could be resized but a music-player widget could not. A moderator asked for a Samsung Members error report — search snippet of [Samsung US Community "LockStar widget resizing"](https://us.community.samsung.com/t5/Discussions/LockStar-widget-resizing/m-p/3275014/highlight/true) (snippet only, single user)
- Stock One UI 7 "+ Add Widgets" (not LockStar): up to four small widget tiles in a row, removed with a "−" icon at the top right — [Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- **Older (One UI 4.1):** "The Location tab allows you to move around the lock screen elements": clock, notification ribbon, Face Widgets. "There is a restricted area at the top of the screen for the status bar", and otherwise you can "move the objects anywhere you want" — [SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/)
- **Older (2020):** an "Auto Layout" feature analysed the wallpaper and placed the FaceWidget and notifications automatically. It could misplace them with changing wallpapers — [SammyFans 2020](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/)
- **Older (Nerdschalk guide, undated):** items were moved between positions with left/right arrow buttons rather than dragging — [Nerdschalk](https://nerdschalk.com/samsung-good-lock-tips/)
- **Regression in One UI 7 stock:** with notification Cards on, putting the clock at the bottom turns cards into small icons. In One UI 6, "clock and notification positions were independent". Cards work with the clock at the top or middle. Samsung said it would escalate — search snippet of [US Community bug report](https://us.community.samsung.com/t5/Discussions/BUG-Clock-bottom-position-on-Lock-Screen-cause-notifications-are/m-p/3194848) (snippet only)
- An early One UI 7 user review complained that notification icons lost their colour and "couldn't be dragged anywhere" — search snippet of [EU Community "Lockstar on One UI 7.0 – Full Review"](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454) (snippet only, 403 on fetch, single user)

### Inferences
- On One UI 7+, the notification area is no longer a free-moving LockStar item. Its position follows from the clock position and the stock notification style (see §4).
- For a re-implementation: free 2D drag with a status-bar exclusion zone at the top. The bottom affordance zone (shortcuts and fingerprint area) is also effectively reserved, because the lock icon, corner shortcuts and Now Bar are fixed. Add a drag-to-delete target at the bottom and z-order for overlaps. Snapping is not documented, so it would be your own design choice.

### Gaps
- No source on grid snapping, centre guides, or haptic snap feedback.
- No source on a minimum distance between the clock and other items, or on hard bounds beyond the status-bar zone.
- Whether date, music controller, and status-bar items are movable on One UI 7/8 is undocumented. The date is part of the stock clock ("Show date above clock" toggle, per Beebom), so it presumably moves with the clock.
- Whether positions are stored per orientation or per device posture (Flip/Fold cover) is unknown. WhistleOut (403) reportedly mentions portrait and landscape layouts (snippet only).

---

## 3. Item toggles: what can be shown or hidden (sources: One UI 7, 8.0, 8.5)

### Takeaway
On One UI 7+, show/hide is spread across the stock editor and LockStar. LockStar can disable the help text and add or remove widgets, stickers, text, and the favourite-apps launcher. The old "Items" tab, with toggles for clock, notifications, shortcuts, help text and Face Widgets, is from before One UI 7.

### Cited Findings
- Help text can be disabled, with opacity and colour changes (One UI 7) — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- "Add text" items exist in One UI 8.0 and 8.5 builds, with their own AOD brightness handling — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/). Custom text on the lock screen and AOD is an 8.5 headline feature — [SammyFans 2026-01-21](https://www.sammyfans.com/2026/01/21/one-ui-8-5-good-lock-is-official/)
- Stock clock toggles: "Show weather information", "Show date above clock" (One UI 7) — [Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- **Older:** Items tab: "Face Widgets, Help Text, Shortcuts, and Notifications/Icons Only" — [SammyFans 2020](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/). Also "add or remove clock, notification, and shortcut elements" — [SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/). Nerdschalk calls it "Item Visibility" — [Nerdschalk](https://nerdschalk.com/samsung-good-lock-tips/)

### Inferences
- A minimal equivalent: per-item visibility for clock, date, weather, notifications, shortcuts, help/owner text, and lock icon. Add-on items (widgets, stickers, text) are created or deleted rather than toggled.

### Gaps
- No source confirms whether One UI 7/8 LockStar can hide the clock entirely, or hide corner shortcuts. Stock One UI has a shortcuts on/off setting, but it wasn't verified in this session.

---

## 4. Notifications on the lock screen: icons vs cards, position, relation to the clock (sources: One UI 7; One UI 9 changelog silent)

### Takeaway
LockStar lost its notification customisation in One UI 7, and Samsung confirmed it is unsupported. That covered transparency, size, colour and type. Notification presentation is now purely stock:
- **Icons** (default): small icons in the status-bar area.
- **Cards**: a primary card below the clock, with the other notifications as icons under it.

The card area attaches to the clock, and it breaks when the clock is at the bottom.

### Cited Findings
- Pre-One UI 7, LockStar let you set notification transparency, size, colour and type. With One UI 7 these options do nothing. A community moderator relayed that Samsung "won't be supporting this feature in the current version". Users on One UI 6.1.1 or older keep it — [SammyFans 2025-03-22](https://www.sammyfans.com/2025/03/22/samsungs-one-ui-7-ditches-lock-screen-notification-customization-in-lockstar-app/)
- One UI 7 default is "Icons", shown in the lock screen status bar rather than below the clock. "Cards" puts notifications below the clock, like One UI 6.1. Path: Settings > Notifications > Lock screen notifications > Cards. You can hide card content and choose which apps show content — [SamMobile 2025-04-14](https://www.sammobile.com/news/where-did-my-lock-screen-notifications-go-in-one-ui-7)
- Cards style: "primary notification on the top and the others as icons underneath" — search snippet of [SammyFans 2025-05-25](https://www.sammyfans.com/2025/05/25/one-ui-7-0-simplifies-lock-screen-and-status-bar-notifications-style-management/) (snippet only)
- Clock at the bottom turns cards into icons (see §2) — [US Community](https://us.community.samsung.com/t5/Discussions/BUG-Clock-bottom-position-on-Lock-Screen-cause-notifications-are/m-p/3194848) (snippet only)
- **Older (2020):** the Items tab chose between notification "icons only or full details" — [SammyFans 2020](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/)

### Inferences
- Model the notification stack as anchored to the clock: placed below it, or above it when the clock is low and space runs out. Don't make it an independent draggable item if you want to match One UI 7+.

### Gaps
- No source says whether One UI 8/8.5 LockStar restored any notification styling. None of the 8.0/8.5 changelogs found mention it.

---

## 5. Corner shortcuts: remapping, what can be assigned, look (sources: One UI 7)

### Takeaway
The two bottom-corner shortcuts are remapped in the stock editor: tap a shortcut, then pick a replacement. Defaults are Phone and Camera, and the flashlight (torch) is assignable as well as apps. LockStar adds a "Favourite apps" expandable shortcut that pops out up to 6 apps. The fixed corner shortcuts can't be moved.

### Cited Findings
- Press one of the two bottom shortcuts and choose another app, and it is replaced immediately. Defaults are dialer and camera. Example: torch on the left, Snapchat on the right (One UI 7) — [Beebom](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- The stock "shortcut changer" stays in the editor next to the LockStar button. LockStar's "Favourite apps" is an expanding launcher with up to 6 shortcuts and alignment options for how it expands. Non-expanding shortcuts can't be moved — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Older (One UI 4.1):** up to six apps via "Shortcuts | Multiple settings" — [SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/)

### Inferences
- The "Favourite apps" item is likely a movable widget-like element, since it isn't in the "not movable" list. It opens a fan or list of up to 6 app icons, and its alignment setting controls which direction it expands.

### Gaps
- A full list of assignable actions (Do Not Disturb, QR scanner, sound mode, etc.) for One UI 7/8 corner shortcuts was not found in fetched sources.
- No visual specs (icon size, background circle) were found.

---

## 6. Templates and styles (sources: pre-One UI 7 only)

### Takeaway
Saved "styles" (a list of named layouts, + STYLE to create, SAVE to store, tap one to apply) are documented only for pre-One UI 7 LockStar. No source found here shows a style or template list on One UI 7, 8 or 8.5. The One UI 7 descriptions describe a single live layout edited in place.

### Cited Findings
- **Older:** tap "+" beside "STYLE" to create a style, pick a wallpaper, arrange the items, tap "SAVE", then go back and tap the style to apply it — [Nerdschalk](https://nerdschalk.com/samsung-good-lock-tips/)
- No preset layout templates were described in the One UI 4.1 guide — [SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/)
- One UI 7 LockStar is described entirely as a button inside the native editor, with no style list — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)

### Inferences
- The style list probably did not survive the One UI 7 integration. Stock One UI's per-wallpaper lock screen layouts (which come from the stock editor) would be the nearest equivalent. **Unconfirmed.**

### Gaps
- No explicit source confirms that styles were removed in One UI 7. This is an absence of evidence.

---

## 7. Wallpaper tab (sources: pre-One UI 7; One UI 8 note)

### Takeaway
The Wallpaper tab, where you choose a bundled wallpaper or one from Gallery, belongs to older LockStar. On One UI 7+, wallpaper is handled by the stock editor and Wallpapers and style. No LockStar-specific wallpaper control was found for 7/8/8.5.

### Cited Findings
- **Older:** "Choose your favorite wallpaper from the list or Gallery" — [SammyFans 2022](https://www.sammyfans.com/2022/03/10/samsung-one-ui-4-lockstar-quickstar-app-good-lock/). Built-in or personal photos — [SammyFans 2020](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/)
- On One UI 8, Adaptive Clock (stock) "does not support multi-pack backgrounds" and needs LockStar ≥ 7.0.1.10 — [Samsung US support](https://www.samsung.com/us/support/troubleshoot/TSG10007610/)

### Gaps
- No One UI 7+ source mentions a wallpaper option inside the LockStar button menu.

---

## 8. ClockFace module interplay, stock clock styles, clock size and position (sources: One UI 7, 8, 9)

### Takeaway
[One UI 9] The stock default clock was redesigned to be "cleaner and more modern" and to adapt to the wallpaper ([Android Authority](https://www.androidauthority.com/galaxy-s26-one-ui-9-stable-us-rollout-changelog-3715904/)). The rest of this section comes from One UI 7 sources. On One UI 7+, the clock is edited through the stock clock sheet. Tapping the clock opens two tabs:
- **"Font and colour"**: 9 fonts, a thickness slider, and a colour row that starts with a wallpaper-matched colour and ends with a full spectrum picker.
- **"Style"**: 10 styles, including analog and 2 animated.

The clock is placed by free drag and resized by its border. LockStar itself doesn't add clock controls, but outdated LockStar versions are known to break the stock Adaptive Clock on One UI 8.

### Cited Findings
- Clock sheet details as above, plus the toggles "Show weather information" and "Show date above clock". Hold and drag to place freely, white borders to resize — [Beebom 2025-01-23](https://beebom.com/how-customize-one-ui-lock-screen-samsung-phone/)
- LockStar 7.0.00.14 breaks Adaptive Clock on One UI 8, fixed in 7.0.1.10. The version check is Good Lock > LockStar > details > More options > About — [Samsung US support](https://www.samsung.com/us/support/troubleshoot/TSG10007610/)
- 7.0.01.5 fixed clock display and editing on Flip 6 (search snippet of [APKMirror](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-5-release/))
- **Older (2020):** the Clock tab let you pick a clock face and resize it. Colours and styles came from display settings — [SammyFans 2020](https://www.sammyfans.com/2020/11/17/samsung-good-lock-lockstar/)

### Inferences
- LockStar evidently hooks into, or shares code with, the stock clock rendering path. Otherwise a LockStar version would not break Adaptive Clock.

### Gaps
- **[One UI 9]** Users who dislike the stock styles (for example, the new leading zero) are told to "download Good Lock and the clock face module and create your own clock style". This implies ClockFace styles appear in the stock clock picker. Source: search snippet of [US Community](https://us.community.samsung.com/t5/Galaxy-S25/Lock-screen-clock-after-One-UI-9-update/m-p/3684380) (snippet only). How ClockFace clocks look in the picker, and whether they can be resized like stock clocks, is not documented in any fetched source.
- No numeric clock size range (minimum/maximum scale) was found.

---

## 9. Lock screen timeout (sources: One UI 7)

### Takeaway
LockStar provides a separate "Lock screen timeout": how long the lock screen stays on when idle before turning off. On One UI 7+ it is in the list behind the LockStar button in the editor. Available values depend on the system screen timeout and reach about 2 minutes. Users report it being capped by the display timeout and sometimes reverting.

### Cited Findings
- "Lock screen timeout" is one of the LockStar button options. "More options appear if the system's maximum value is higher" — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- The following come from search snippets of Samsung Community threads (eu/us/r2, fetch returned 403; user reports, not official):
  - Moderators point to LockStar for this setting, with values up to 2 minutes.
  - One user saw only default, 15 s and 30 s.
  - Since One UI 7 it sits "under the LockStar icon at the bottom of the screen when in the edit view".
  - It can't exceed the display timeout.
  - Some users found it reverted to 5 s after a reboot.

  Sources: [EU Community](https://eu.community.samsung.com/t5/samsung-lounge/how-to-change-the-lockscreen-timeout/m-p/12483064), [US Community](https://us.community.samsung.com/t5/Galaxy-S23/Lock-screen-timeout/td-p/3602428)

### Inferences
- Implement it as an option list: Default (system), 15 s, 30 s, 1 min, 2 min…, filtered to values ≤ the system screen-off timeout. It applies only while the keyguard is showing.

### Gaps
- No official Samsung documentation on the exact values or the default for One UI 7/8.
