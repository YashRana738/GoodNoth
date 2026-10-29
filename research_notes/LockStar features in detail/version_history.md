# Samsung Good Lock LockStar: version history (One UI 7 to 9) and feature inventory

Research date: 2026-10-29. APKMirror, SammyFans, the Galaxy Store and Samsung Community all returned HTTP 403 to direct fetches, so the APKMirror "What's new" text below comes from search-engine snippets of those pages and from news articles that quote the changelogs. Only partial verbatim text is available for some builds. Uncertainty is flagged inline.

## Chronological changelog (One UI 7 → 8.0 → 8.5 → 9.0)

### Takeaway
LockStar did not ship for the One UI 7 beta (Dec 2024). The first One UI 7 build is 7.0.00.14 (~13 Mar 2025). It was followed by 7.0.01.x for One UI 8 (Jul–Aug 2025), 8.5.00.x (Jan–Mar 2026; unlock animations and manual AOD brightness on One UI 8.5, the Text item on 8.0+) and 9.0.00.5 (early Jul 2026; One UI 9 support and Flip cover-screen unlock animations). No newer build than 9.0.00.5 turned up as of late Oct 2026.

### Cited Findings

**Before 7.0.00.14: Dec 2024 to Mar 2025, no LockStar on One UI 7**
- LockStar was missing from One UI 7 devices from the first S24 beta (Dec 2024). Good Lock's team confirmed in Feb 2025 that One UI 7 support would be delayed. — [SammyGuru](https://sammyguru.com/lockstar-finally-lands-on-one-ui-7-0-after-months-of-delay/)
- On 1 Jan 2025 SammyFans previewed "major upgrades" to LockStar for One UI 7. These were pre-release claims. — [SammyFans](https://www.sammyfans.com/2025/01/01/one-ui-7-to-bring-major-upgrades-to-home-up-and-lockstar-modules/)
- The premise of "7.0.00.x builds from Dec 2024" is not supported. I found no public 7.0.00.x build before 7.0.00.14. — [SammyGuru](https://sammyguru.com/lockstar-finally-lands-on-one-ui-7-0-after-months-of-delay/)

**7.0.00.14, ~13 Mar 2025, One UI 7.0 (minAPI 33 variant on APKMirror)**
- First One UI 7 build. APKMirror lists 7.0.00.14 but I found no "What's new" text for it. — [APKMirror 7.0.00.14](https://www.apkmirror.com/?p=8660614)
- LockStar settings are integrated into the stock lock screen editor, and long-pressing the lock screen gives quick access to them. — [SammyFans 13 Mar 2025](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/); [SamLover](https://samlover.com/2025/03/13/one-ui-7-lockstar-gets-new-features/)
- Features in this build:
  - a "LockStar" button in the native editor, next to clock styles and the shortcut changer
  - third-party app widgets on the lock screen
  - Favourite apps: an expandable menu of up to 6 extra shortcuts, with alignment options
  - stickers from Gallery or Galaxy Store sticker packs
  - help text (the text between the Now Bar and the fingerprint sensor), which can be hidden or have its opacity or colour changed
  - a lock screen timeout option
  - lock icon: 5 styles, a custom image, and colour options
  - AOD tab with Widgets and Stickers only
  - "Reorder items" (z-order of stacked widgets)
  - long-press drag to move items, and drag to a trash pill to delete
  - Movable items: clock, third-party widgets, stickers and help text. Fixed items: lock icon, non-expanding shortcuts and Now Bar.

  — [SammyGuru 14 Mar 2025](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- The clock, music widget and notifications can be placed freely on the lock screen. — [SammyGuru (via search snippet)](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/). This is single-source and conflicts with the notification-placement removal below; treat it as uncertain.
- REMOVED: lock screen notification customisation (colour and size of alerts). Samsung's moderator said: "Customizing notification items is no longer supported in One Ui 7.0 LockStar." The option still shows in the app but has no effect. — [9to5Google 24 Mar 2025](https://9to5google.com/2025/03/24/samsung-is-removing-its-most-advanced-lock-screen-customization-in-one-ui-7/); [SammyFans 22 Mar 2025](https://www.sammyfans.com/2025/03/22/samsungs-one-ui-7-ditches-lock-screen-notification-customization-in-lockstar-app/)
- REMOVED: the "clock off" option (hide the lock screen clock), confirmed by a Samsung community moderator as no longer supported on One UI 7. — [SammyFans 10 May 2025](https://www.sammyfans.com/2025/05/10/samsungs-one-ui-7-removes-lock-screen-clock-off-feature/)
- The AOD can be edited through LockStar > Edit > AOD to change or remove clocks and theme images. — [SammyFans 26 Apr 2025](https://www.sammyfans.com/2025/04/26/heres-how-to-change-or-remove-aod-in-one-ui-7-using-good-lock/)

**7.0.01.5, ~22–25 Jul 2025, One UI 8.0 (Android 16)**
- Adds new fingerprint unlock animations: a water drop rippling from the sensor, a ghost emoji with stars, minimal circles around the scanner, and a starburst. They reportedly don't work on One UI 7 even when sideloaded. — [Android Authority 25 Jul 2025](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/); [SammyFans 22 Jul 2025](https://www.sammyfans.com/2025/07/22/one-ui-8-lockstar-will-enhance-lock-screen-personalization-with-new-fingerprint-features/embed/)
- APKMirror page: [APKMirror 7.0.01.5](https://www.apkmirror.com/?p=10109647). I could not retrieve the verbatim text.

**7.0.01.9, 14 Aug 2025, One UI 8.0**
- Fixes clock display and editing on the Galaxy Z Flip 6, plus other error fixes. — [APKMirror 7.0.01.9](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-9-release/)
- SammyFans framed it as LockStar "bringing peace back" to the One UI 8 lock screen and AOD. — [SammyFans 15 Aug 2025](https://www.sammyfans.com/2025/08/15/samsung-lockstar-brings-peace-back-to-one-ui-8-lock-screen-and-aod/amp/)

**7.0.01.10, 22 Aug 2025, One UI 8.0 (APK requires Android 16+)**
- Fixes:
  - intermittent errors during package updates
  - notification display on tablets' landscape lock screen
  - a Fold7 cover-screen AOD malfunction
  - lock screen widget errors
  - the "responsive clock not functioning" issue
  - the "icon display error while using the 'Extend Unlock' feature"

  — [APKMirror 7.0.01.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/); [SammyFans 27 Aug 2025](https://www.sammyfans.com/2025/08/27/samsung-lockstar-gets-important-fixes-for-one-ui-8-devices/)
- Caveat: the search summary noted that this APKMirror page mixes older change history into the current notes. The responsive clock and Extend Unlock lines may come from an earlier build.

**8.5.00.8, ~Jan 2026 (SamMobile article 14 Jan 2026), One UI 8.0 and 8.5**
- One UI 8.5:
  - NEW Unlock animation, with effects Slide, Expand, Spread, Wave, Warp and Ripple. Shape, colour, duration and interpolator (curve) can each be customised.
  - NEW Manual AOD brightness, only on devices with full-screen AOD wallpapers (S24 and newer high-end models).

  — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)
- One UI 8.0:
  - NEW "Text" item, which places custom text on the lock screen
  - FIX fingerprint effect issues
  - FIX lock screen widget corner rounding

  — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/); [APKMirror 8.5.00.8](https://www.apkmirror.com/?p=12120263)

**8.5.00.10, ~Feb 2026 (SamMobile updated 17 Feb 2026; SammyFans 24 Feb 2026)**
- One UI 8.5 (Android 16 QPR2), verbatim:
  - "Adjusted manual brightness range for Full screen AOD"
  - "Added 'Swirl' type to Unlock animation"
  - "Improved status bar visibility in Unlock animation edit screen"
- One UI 8.0 (Android 16), verbatim:
  - "Adjusted AOD brightness for 'Add text' items"
  - "Fixed missing manual brightness option on non-Full screen AOD devices"

  — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/); [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/); [APKMirror 8.5.00.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-8-5-00-10-release/)
- Inference from the 8.0 note: manual AOD brightness also exists on One UI 8.0 non-full-screen-AOD devices, so it is not purely an 8.5 feature.

**8.5.00.17, ~5 Mar 2026, One UI 8.0+**
- Fixes errors in the lock screen and AOD clock settings, fixes errors during Smart Switch and GTS (Good Lock backup and transfer) migration, and fixes a manual brightness malfunction on non-full-screen-AOD devices. The notes also state that Text needs One UI 8.0+, while unlock animations and manual AOD brightness need One UI 8.5. — [SammyGuru](https://sammyguru.com/samsung-pushes-new-lockstar-update-with-key-bug-fixes/); [APKMirror 8.5.00.17](https://www.apkmirror.com/?p=12777583)
- Date: APKMirror upload is 5 Mar 2026, per a search snippet. This is single-source.

**9.0.00.5, ~2–8 Jul 2026, One UI 9.0 (Android 17)**
- Changelog (Threads repost of the official notes): "Official release for One UI 9.0" and "Support for unlock animation on Flip cover screen". — [SamMobile (updated 2 Jul 2026)](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/); [SammyFans 3 Jul 2026](https://www.sammyfans.com/2026/07/03/samsung-lockstar-navstar-display-assistant-one-ui-9-0-support/); [Threads](https://www.threads.com/@umangkanani_/post/DanFm1sAiUb/lock-star-v-update-is-now-officially-available-in-the-good-lock-app-whats-new/)
- APKMirror shows the upload as 8 Jul 2026, versionCode 900005000. — [APKMirror 9.0.00.5](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-9-0-00-5-release/)
- Before this build LockStar was listed as unsupported on One UI 9. It brings no new features for non-Flip devices. — [SammyGuru](https://sammyguru.com/lockstar-navstar-samsung-one-ui-9-support/); [NPowerUser](https://nokiapoweruser.com/samsung-good-lock-one-ui-9-lockstar-navstar-flip-update/)

### Inferences
- The version scheme tracks One UI: 7.0.00 for One UI 7, 7.0.01 for One UI 8.0 (the number was not bumped to 8.0), 8.5.00 for One UI 8.5 (also covering 8.0), and 9.0.00 for One UI 9. No build is numbered "8.0.x".
- Verified builds and dates: 7.0.00.14 (Mar 2025), 7.0.01.5 (Jul 2025), 7.0.01.9 (14 Aug 2025), 7.0.01.10 (22 Aug 2025), 8.5.00.8 (Jan 2026), 8.5.00.10 (Feb 2026), 8.5.00.17 (5 Mar 2026), 9.0.00.5 (Jul 2026). Intermediate builds probably exist (for example 7.0.00.x patches between Mar and Jul 2025), but I found none.

### Gaps
- No verbatim APKMirror text for 7.0.00.14 or 7.0.01.5, because APKMirror returns 403 to fetches. I found no release dates for 7.0.00.x patch builds between Mar and Jul 2025, if any exist.
- I found no LockStar build newer than 9.0.00.5 (Jul 2026) as of 29 Oct 2026. A later build may exist but is not indexed.
- The full 8.5.00.8 changelog is an image in SamMobile's article. The items above are SamMobile's paraphrase.

## Feature inventory: which features are in the stock editor and which still need LockStar

### Takeaway
On One UI 7 and later, LockStar is no longer a separate lock screen engine. It plugs into the stock lock screen editor as a "LockStar" entry and adds extra items and settings to it. The stock editor keeps clock styles, shortcuts and Samsung widgets. LockStar supplies the rest: third-party widgets, stickers, favourite-app shortcuts, help text, lock icon styling, timeout, layering, and later fingerprint effects, Text, unlock animations and manual AOD brightness.

### Cited Findings (master list, de-duplicated, One UI 7 / 8 / 8.5 / 9)
- **LockStar entry in the stock editor (7.0+)**: A long press on the lock screen opens the native editor, which has a LockStar button next to clock styles and the shortcut changer. LockStar's options appear in the same canvas, so the user never leaves the stock editor flow. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/); [SammyFans](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)
- **Third-party app widgets (7.0+)**: Adds any app's home-screen widget to the lock screen (and AOD), beyond Samsung's own lock screen widget set. Widgets can be stacked and repositioned freely. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/). 8.5.00.8 fixed widget corner rounding. — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)
- **Free placement, drag and delete (7.0+)**: Long-press and drag moves the clock, widgets, stickers and help text anywhere on the lock screen. Dragging an item to a bottom trash pill until it turns red deletes it. The lock icon, standard shortcuts and Now Bar stay fixed. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Reorder items / layers (7.0+)**: Changes the z-order of overlapping widgets and stickers (bring to front or send to back). SammyGuru notes that "Layers" would describe it better. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Stickers (7.0+)**: Decorative stickers from Galaxy Store sticker packs or Gallery, placed on the lock screen or AOD, then moved, resized and layered like widgets. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Favourite apps (7.0+)**: An expandable shortcut menu of up to 6 extra app shortcuts on top of the two stock corner shortcuts. Alignment settings control which way it expands. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Help text styling (7.0+)**: The hint text between the Now Bar and the fingerprint sensor (for example "Swipe to unlock") can be hidden, made more or less transparent, or recoloured. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Lock screen timeout (7.0+)**: A separate screen-off timeout that applies only while the lock screen is showing. The available choices are capped by the system maximum timeout. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **Lock icon style (7.0+)**: Choose one of five padlock icon styles or a custom image, and set its colour. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/)
- **AOD editing (7.0+)**: A separate AOD tab with a reduced toolset (Widgets and Stickers). It can remove or change the AOD clock and theme images. Deleting an item on AOD also removes it from the lock screen, and the AOD and lock screen clocks are linked. — [SammyGuru](https://sammyguru.com/lockstar-hits-one-ui-7-heres-whats-new/); [SammyFans](https://www.sammyfans.com/2025/04/26/heres-how-to-change-or-remove-aod-in-one-ui-7-using-good-lock/)
- **Fingerprint unlock effects (One UI 8.0+, 7.0.01.5)**: Replaces the stock under-display fingerprint animation with water drop ripple, ghost and stars, minimal circles, or starburst. It does not work on One UI 7. — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/)
- **Responsive clock (8.0, single-source)**: Named only in a 7.0.01.10 fix ("responsive clock was not functioning"). It is probably a clock that resizes or reflows around other items. I found no description. — [APKMirror 7.0.01.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/)
- **Extend Unlock (single-source)**: Named only in a fix ("icon display error while using the 'Extend Unlock' feature"). Its exact behaviour is unconfirmed. The name suggests keeping the device unlocked or extending the unlock state. — [APKMirror 7.0.01.10](https://www.apkmirror.com/apk/samsung-electronics-co-ltd/lockstar/samsung-lockstar-7-0-01-10-release/)
- **Text / "Add text" (One UI 8.0+, 8.5.00.8)**: Places user-written custom text as a movable item on the lock screen and AOD. 8.5.00.10 tuned its brightness on AOD. — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/); [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)
- **Unlock animation (One UI 8.5+, 8.5.00.8)**: A full-screen transition played when the lock screen dismisses. Effects are Slide, Expand, Spread, Wave, Warp, Ripple and Swirl (Swirl added in 8.5.00.10). Shape, colour, duration and interpolator curve are configurable, and an edit screen previews the effect. 9.0.00.5 extends it to the Flip cover screen. — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/); [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/); [SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/)
- **Manual AOD brightness (8.5 full-screen AOD; also 8.0 non-full-screen per 8.5.00.10)**: A slider for a fixed AOD brightness instead of auto. One UI 7's stock AOD dropped its brightness slider, which this replaces. — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/). The stock slider removal is user-reported in a Samsung Community review I saw only as a search snippet: [Samsung Community](https://eu.community.samsung.com/t5/galaxy-s25-series/lockstar-on-one-ui-7-0-full-review/td-p/12118454)
- **Backup and transfer via Smart Switch and GTS**: LockStar settings migrate with Smart Switch and Good Lock's GTS module. 8.5.00.17 fixed errors in this path. — [SammyGuru](https://sammyguru.com/samsung-pushes-new-lockstar-update-with-key-bug-fixes/)
- **Stock One UI 7 lock screen editor (not LockStar)**: Samsung's own support page documents adding widgets to the lock screen and AOD natively on One UI 7+. — [Samsung support](https://ushl.samsung.com/ae/support/mobile-devices/how-to-add-widgets-on-the-lock-screen-and-aod-in-one-ui-7-or-later)

### Removed or absorbed (pre-One UI 7 to One UI 7)
- REMOVED in One UI 7: notification styling (colour and size). — [9to5Google](https://9to5google.com/2025/03/24/samsung-is-removing-its-most-advanced-lock-screen-customization-in-one-ui-7/)
- REMOVED in One UI 7: clock off. — [SammyFans](https://www.sammyfans.com/2025/05/10/samsungs-one-ui-7-removes-lock-screen-clock-off-feature/)
- ABSORBED: LockStar is now an entry inside the stock editor rather than a separate editor launched from Good Lock. — [SammyFans](https://www.sammyfans.com/2025/03/13/one-ui-7-integrates-samsung-lockstar-settings-with-lock-screen-editor/)

### Inferences
- Features that still require LockStar on One UI 7/8/8.5:
  - third-party widgets
  - stickers
  - favourite-app shortcut tray
  - help text styling
  - lock screen timeout
  - lock icon styling
  - layering
  - fingerprint effects
  - Text
  - unlock animations
  - manual AOD brightness
- The stock editor provides clock styles and fonts, two shortcuts and Samsung widgets.
- No sources mention a music controller module, notification styles (removed), battery or charging info, owner info (help text is the nearest equivalent) or gesture settings in LockStar 7.x–9.x. Do not assume these exist.

### Gaps
- I did not find the pre-One UI 7 LockStar feature set (templates and layouts, the lock screen widget carousel, music controller styles, unlock and swipe effects, AOD widget settings), because I could not fetch APKMirror pages for 2.x–6.x. Which of those were removed is confirmed only for notification styling and clock off. Templates and the widget carousel are unverified.
- The exact behaviour of "Extend Unlock" and "Responsive clock" is unknown. Each appears only as a bug-fix line.
- I could not fetch the Galaxy Store listing text. The page returned only its title.
- The interaction between the "free placement of music widget/notifications" claim (single snippet) and the notification-styling removal is unresolved.
