# LockStar Unlock Animations and Fingerprint Unlock Effects (One UI 9.0 → 8.5 → 8.0, Jul 2025 – Oct 2026)

Source quality: most coverage is short news posts relaying tipster X and Threads posts (Ice Universe / @UniverseIce, SHREE / The1UX, Tarun Vats, S M A Sithick, umangkanani_). APKMirror, the SammyFans AMP pages and the Samsung Community pages returned HTTP 403, so the changelogs below come from SamMobile, SammyFans, SammyGuru and the X/Threads posts. I could not see any GIFs, video frames or screenshots. Every visual description is the article author's wording, and anything beyond that is labelled as inference. Each detail is tagged with the version it comes from, in square brackets, e.g. **[9.0.00.5 / One UI 9]**, **[8.5.00.8]**, **[8.5.00.10]**, **[7.0.01.5 / One UI 8.0]**.

Version timeline:

| LockStar version | Date | One UI | Unlock-effect changes |
|---|---|---|---|
| 7.0.01.5 | leaked or slow-rolled 23–24 Jul 2025 | 8.0 (Android 16) | Fingerprint unlock effects added (4–5) |
| 8.5.00.8 | 14 Jan 2026 | 8.5 (Android 16 QPR2); 8.0 part fixes "a fingerprint effect issue" | "Unlock Animation" section added (6 named in early reports; 11 in hands-on galleries) |
| 8.5.00.10 | ~14–24 Feb 2026 | 8.5 | "Swirl" type added; edit-screen status bar visibility improved |
| 9.0.00.5 | ~2 Jul 2026 | 9.0 (Android 17) | Official One UI 9 support; unlock animations on the Flip cover screen |
| later 9.0.x | Aug–Oct 2026 | 9.0 | Nothing found |

## One UI 9 (LockStar 9.0.00.5, July 2026): new or changed unlock animations and fingerprint effects

### Takeaway
**[9.0.00.5 / One UI 9]** The One UI 9 release of LockStar contains only two changes: official One UI 9.0 compatibility and unlock-animation support on the Galaxy Z Flip cover screen. No reliable source reports new animation types, new options or new fingerprint effects in One UI 9. The animation catalogue and editor appear to be carried over unchanged from 8.5.00.10. I found no LockStar unlock-effect news for Aug–Oct 2026.

### Cited Findings
- **[9.0.00.5] Changelog** (Threads, 10 Jul 2026): "Official release for One UI 9.0" and "Support for unlock animation on Flip cover screen" — [Threads @umangkanani_](https://www.threads.com/@umangkanani_/post/DanFm1sAiUb/lock-star-v-update-is-now-officially-available-in-the-good-lock-app-whats-new/)
- **[9.0.00.5] SamMobile** (updated 2 Jul 2026) gives version 9.0.00.5 and two changes: One UI 9.0 compatibility and "Flip cover screen unlock animation support". It reports no other unlock-animation or fingerprint-effect changes. Before this update, LockStar showed as greyed out in Good Lock's Plugins list on One UI 9 — [SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/)
- **[9.0.00.5] What the cover-screen change means.** Unlock animations "were introduced in the One UI 8.5 update". Before 9.0.00.5 they ran only on the Flip's main folding display, not on the external cover screen. SammyGuru (3 Jul 2026) gives no detail on types or options — [SammyGuru](https://sammyguru.com/lockstar-navstar-samsung-one-ui-9-support/)
- **[9.0.00.5] Devices and OS.**
  - One UI 9.0 is based on Android 17. At release, only the Galaxy S26 series had it.
  - Stable One UI 9 was expected that month on the Galaxy Z Fold 8, Z Fold 8 Ultra and Z Flip 8 — [SamMobile](https://www.sammobile.com/news/good-locks-lockstar-now-compatible-one-ui-9-0/)
  - NPowerUser names the "upcoming Galaxy Z Flip 8 and older premium clamshell models" — [NPowerUser](https://nokiapoweruser.com/?p=122792)
- **[9.0.00.5] Single-source claim, low confidence.** NPowerUser (4 Jul 2026) lists cover-screen animations with these descriptions:
  - "Swirl: Sweeps the lock screen inwards upon a successful biometric scan"
  - "Wave & Ripple: Radiates a liquid-like effect out from the fingerprint sensor"
  - "Curtain & Mosaic: Provides unique geometric and sliding transitions"

  The same article does not give the version number, and it puts LockStar under a "Still Incompatible" heading while saying it is supported — [NPowerUser](https://nokiapoweruser.com/?p=122792). "Curtain" appears in no other source. An AndroidSage-adjacent search snippet from January also mentioned "curtain", but it was not verified.
- **[One UI 9 era] Module guide.** SammyGuru's guide (7 Sep 2026) still lists "unlock animations" and "the fingerprint effect" as LockStar settings, with no new detail. It says every Good Lock module supports One UI 9 as of September 2026 — [SammyGuru guide](https://sammyguru.com/samsung-good-lock/)
- **[One UI 9] Earlier changelog mix-up.** A search-result summary says APKMirror's 9.0.00.5 page repeats older 8.5-era changelog items. I could not open it (403) — [APKMirror](https://www.apkmirror.com/?p=14640898)
- **No later updates found.** Searches for LockStar unlock-animation news in Aug–Oct 2026 found nothing. Android Police's hands-on "5 Good Lock customizations to try before One UI 9" covers the 8.5 feature set: Swirl, Warp, Mosaic, Glitch and Wipe — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)

### Inferences
- **For implementation, One UI 9 equals 8.5.00.10 plus a second display target.** The type list (Slide … Glitch, Swirl), the options and the editor described in the 8.5 section below should be treated as current for One UI 9.
- **What the Flip support implies.** The animation engine now also runs on the small cover display, so it must handle a different, smaller viewport and the cover-screen keyguard.
- **NPowerUser's two claims should not be treated as fact.** The "Swirl sweeps inward" description fits Android Police's "rotation around the center" for 8.5. The "radiates from the fingerprint sensor" origin for Wave and Ripple is uncorroborated. It reads like a paraphrase or AI-written summary.
- **Origin point is unconfirmed.** If the fingerprint-sensor origin is accurate, Ripple and Wave are centred on the sensor for fingerprint unlocks. That would match 8.5 sources saying "from the unlock point", but no source confirms it.

### Gaps
- No verbatim official 9.0.00.5 "What's new" text beyond the two bullets reposted on Threads. APKMirror was blocked.
- Not established which cover-screen animation types or options are offered. Possibly all types, possibly a subset.
- No source says whether the cover screen animation has its own settings or reuses the main-screen choice.
- No source covers any One UI 9 change to fingerprint effects, such as new effects, the Galaxy S26 sensor, or ultrasonic vs optical.
- Not established whether One UI 9 changed the trigger rules (face unlock, AOD).

## Fingerprint unlock effects [7.0.01.5 / One UI 8.0, July 2025 onward; no One UI 9 changes found]

### Takeaway
LockStar 7.0.01.5 (leaked or slow-rolled around 23–24 July 2025, aimed at One UI 8 / Android 16) added 4–5 fingerprint-unlock effects that play around the under-display fingerprint sensor. The sources disagree on the count, and nobody published official names. The effects run only on One UI 8: sideloading onto One UI 7 installs the app but the effects do not appear. I found no source describing their customisation options or preview UI.

### Cited Findings
- **Version and date.** LockStar 7.0.01.5 was shared by tipster @UniverseIce. The Galaxy Store version at the time was 7.0.00.14. SamMobile updated its article on 24 Jul 2025 — [SamMobile](https://www.sammobile.com/news/samsung-offers-way-to-customize-fingerprint-unlock-animation/). Android Authority (25 Jul 2025) describes "Version 7.0.01.5 of the module targeted at One UI 8" — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/)
- **Original tweet.** PhoneArt / Ice Universe on X, 24 Jul 2025: "LockStar of Good Lock of One UI 8 has added four fingerprint unlocking effects" — [X @UniverseIce](https://x.com/UniverseIce/status/1948257467156103620); quoted by [Dataconomy](https://dataconomy.com/2025/07/25/samsungs-one-ui-8-gets-fresh-lock-screen-tricks/)
- **Count is disputed.**
  - Four: [SamMobile](https://www.sammobile.com/news/samsung-offers-way-to-customize-fingerprint-unlock-animation/), [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/), the Ice Universe tweet.
  - Five: [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/).
  - SammyFans says its fifth effect "looks almost the same as One UI's native fingerprint unlock animation", so it may be the stock effect listed as one of the choices. That would explain the 4-vs-5 difference.
- **Names are unofficial.** SammyFans: "The names of effects are editorial terms, not named by Samsung or LockStar" — [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/)
- **Trigger and origin.** The effects "glow up on the lock screen when you tap your thumb/finger on the fingerprint sensor" — [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/). Android Authority's water-drop effect "ripples out from the fingerprint sensor" — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/)
- **SammyFans descriptions** (verbatim) — [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/):
  1. **Ripple:** "An elegant circular animation that runs clockwise."
  2. **Emoji:** "displays a pop-up of two emojis – Ghost and Star."
  3. **Subtle water:** "a water spreading animation around the fingerprint area (lacks smoothness)."
  4. **Sprinkle:** "sprinkling particles in a clockwise-moving transformation."
  5. **Native:** "looks almost the same as One UI's native fingerprint unlock animation."
- **Android Authority descriptions** — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/):
  1. A water drop whose ripples spread out from the sensor.
  2. A ghost emoji with stars bursting out of it.
  3. A "more minimalistic effect" of circles around the scanner.
  4. A starburst that "explodes upon unlocking."
- **SamMobile descriptions** — [SamMobile](https://www.sammobile.com/news/samsung-offers-way-to-customize-fingerprint-unlock-animation/):
  1. Sparkles as you unlock.
  2. A "cartoon-like water ripple effect".
  3. "multiple circles around the scanner".
  4. Ghost and dizzy emojis.
- **Dataconomy's list:** "a water drop ripple, a ghost emoji that bursts into stars, and a starburst explosion that triggers upon unlocking" — [Dataconomy](https://dataconomy.com/2025/07/25/samsungs-one-ui-8-gets-fresh-lock-screen-tricks/)
- **One UI 7 does not work.** "users report these animations don't work on phones running One UI 7" — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/). SammyFans: the new version "can be installed on non-One UI 8 phones too, but misses the newly added perks", and Auto Blocker blocks the sideload — [SammyFans](https://www.sammyfans.com/2025/07/24/download-one-ui-8-lockstar-with-5-new-fingerprint-animations-gallery/)
- **Devices.** Galaxy S25 series testers on the One UI 8 beta — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/)
- **Later bug fix.** The January 2026 LockStar 8.5.00.8 changelog has a One UI 8.0 section that includes a fix for a fingerprint effects issue. No detail is given — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)
- **Video and visual references** (not viewed): the YouTube video "One UI 8 NEW FingerPrint Animations - SAMSUNG is on fire!" — [YouTube](https://www.youtube.com/watch?v=rv6m88g3NTE); the SHREE (The1UX/X) gallery credited by SammyFans.

### Inferences
- Cross-matching the outlets gives a likely set of distinct effects:
  - (a) a radial ring or water-drop ripple centred on the sensor (SamMobile's "cartoon-like", SammyFans' "Subtle water");
  - (b) particles or sparkles sweeping clockwise around the sensor (SamMobile's "sparkles", SammyFans' "Sprinkle");
  - (c) concentric or orbiting circles around the sensor, possibly drawn clockwise (AA's "minimalistic circles", SammyFans' "Ripple … runs clockwise");
  - (d) an emoji pop (ghost plus star or "dizzy" glyphs) that bursts into stars;
  - (e) the stock One UI effect.
- AA's "starburst explosion upon unlocking" may be the end state of (b) or (d), not a separate effect. Matching it is guesswork.
- All effects are anchored at the sensor's on-screen position and are short, roughly the length of the scan and unlock. That is inferred from "glow up … when you tap", not measured.
- For a re-implementation on a Nothing Phone (2), which has an under-display optical sensor: draw an overlay centred on the sensor rect, with a radial ripple, rotating particles, ring outlines, emoji sprites and a stock fallback. The timing and colours are guesses.

### Gaps
- No official effect names.
- No colour, size or speed options documented. No source says whether the effects follow the theme or accent colour.
- No description of the picker or preview UI.
- No frame timing data.
- Not established whether the effect plays on a failed scan or only on success. The starburst "upon unlocking" suggests at least part of it is tied to success.
- No source confirms the stable One UI 8 release date or version (8.0.x) for the effects. APKMirror changelogs for 7.0.01.x / 8.0.x were blocked (403).

## Screen unlock animations [8.5.00.8, Jan 2026; Swirl in 8.5.00.10, Feb 2026; carried into One UI 9]

### Takeaway
LockStar 8.5.00.8 (reported 14 Jan 2026) added an "Unlock Animation" section that replaces the stock lock-to-home transition. The official changelog line is just "Added new 'Unlock Animation' effects". Early reports name six types: Slide, Expand, Spread, Wave, Warp and Ripple. SammyFans' hands-on gallery and SammyGuru name five more: Mosaic, Fade, Wiper, Paint and Glitch. LockStar 8.5.00.10 (mid/late Feb 2026) added Swirl, a rotation around the screen centre. All of it is limited to One UI 8.5 (Android 16 QPR2).

### Cited Findings
- **8.5.00.8 changelog** (via X):
  - "1. Newly supported on One UI 8.5 – Added new 'Unlock Animation' effects – [Full Screen AOD models] Added support for manual AOD brightness adjustment."
  - "2. Supported on One UI 8.0 or higher …" — [X @smasithick](https://x.com/smasithick/status/2011358738947694603)
  - SamMobile says the One UI 8.0 part also includes "Add text", a fingerprint-effect fix and widget corner rounding — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/)
- **Dates.** Android Authority, 14 Jan 2026 — [Android Authority](https://www.androidauthority.com/samsung-lockstar-custom-unlock-animations-3632333/). Beebom, 14 Jan 2026 — [Beebom](https://gadgets.beebom.com/news/samsung-one-ui-8-5-lockstar-update-brings-unlock-animations-aod-brightness-controls). AndroidSage, 16 Jan 2026 — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)
- **The six-type list:** Slide, Expand, Spread, Wave, Warp, Ripple — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/), [Android Authority](https://www.androidauthority.com/samsung-lockstar-custom-unlock-animations-3632333/). Beebom misspells Ripple as "Ripped".
- **The extended list.**
  - SammyFans' hands-on gallery lists 11: Slide, Expand, Spread, Wave, Warp, Ripple, Mosaic, Fade, Wiper, Paint, Glitch — [SammyFans gallery](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/).
  - SammyGuru lists the same 11 — [SammyGuru](https://sammyguru.com/one-ui-8-5-updates-lockstar-with-unlock-animations-and-aod-controls/).
  - AndroidSage lists 10, with "Paint & Glitch" counted as one — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update).
  - Android Police (later hands-on) confirms Swirl, Warp, Mosaic, Glitch and "Wipe" exist — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/).
- **Swirl in 8.5.00.10.** The One UI 8.5 changelog reads:
  - "Adjusted manual brightness range for Full screen AOD"
  - "Added 'Swirl' type to Unlock animation"
  - "Improved status bar visibility in Unlock animation edit screen"

  The One UI 8.0 part reads: "Adjusted AOD brightness for 'Add text' items"; "Fixed missing manual brightness option on non-Full screen AOD devices". Source: [SamMobile, updated 17 Feb 2026](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/). SammyFans reported the same changelog on 14 Feb and again on 24 Feb 2026 — [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/). US users saw 8.5.00.10 around 23–24 Feb 2026 (search-result summary of a Samsung Community thread that I could not open; single-source).
- **Per-type visuals and options:**

| Type | Visual description (sources) | Options reported |
|---|---|---|
| Slide | "classic movement effect" — [SammyFans](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/); "a modernized classic slide" — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update) | Direction: up / down / left / right (both sources) |
| Expand | "Scales outward from the unlock point" — SammyFans; "growing reveal that looks organic and smooth" — AndroidSage | Animation time — SammyFans; interpolator — AndroidSage |
| Spread | "radiates outward from the touch point" — AndroidSage | Shape: Circle, Flower, Heart; "a plethora of different colors" — SammyFans; shape and colour — AndroidSage |
| Wave | "flowing motion across the screen, almost like ripples of energy" — SammyFans; "fluid, water-like ripple" — AndroidSage | Bounce settings and interpolator — AndroidSage only |
| Warp | "Bends and distorts the screen briefly during unlock" — SammyFans; "space-bending, sci-fi", "most dramatic" — AndroidSage | AndroidSage says intensity is Flexible / Medium / Elastic. This probably confuses it with the Bouncer interpolator's elasticity setting (see Inferences). |
| Ripple | "Reacts outward from the unlock point, similar to water movement" — SammyFans; "high-intensity, attention-grabbing" — AndroidSage | Android Authority: adjust "the ripple's distortion" and speed — [Android Authority](https://www.androidauthority.com/samsung-lockstar-custom-unlock-animations-3632333/) |
| Mosaic | "Breaks the screen into fragments before resolving" — SammyFans; "dissolves the screen into a pixelated pattern" — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/) | Intensity: Weak to Strong — SammyFans |
| Fade | "minimal and smooth" — SammyFans | None listed |
| Wiper / Wipe | "Sweeps across the display with color emphasis" — SammyFans | Colour — SammyFans |
| Paint | "Layers brushed onto the screen" — SammyFans | Paint stages (4 levels); colour — SammyFans |
| Glitch | "Digital distortion", "cyberpunk vibe" — SammyFans; "fills the screen with horizontal lines like a faulty screen" — Android Police | Noise size — SammyFans and Android Police |
| Swirl (8.5.00.10) | "a quick swirl animation effect" that leads to home — [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/); "a dizzying rotation effect around the center" — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/) | Direction (presumably CW/CCW) — Android Police |

- **Global options:**
  - Animation time / duration and interpolator — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/), [Beebom](https://gadgets.beebom.com/news/samsung-one-ui-8-5-lockstar-update-brings-unlock-animations-aod-brightness-controls)
  - Interpolator choices: Ease in, Ease out, Linear, Bouncer, Custom — [SammyFans gallery](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-unlock-animation-effects/). AndroidSage lists only Ease In, Linear, Bouncer and Custom — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)
  - Ease in "makes the later part more dramatic" and Ease out "makes the beginning more dramatic". Bouncer "splits the animation time into four to eight parts" with decreasing bounce, and you can set the strength and how springy the final parts are — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)
  - Bouncer has weak-to-strong intensity plus flexible / medium / elastic character. Custom means user-defined curves — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)
  - Speed ranges from "extremely quick (almost instant)" to "deliberately slow (several seconds)". No numbers are given — AndroidSage.
  - "even the default animation is not left untouched", which may mean the stock transition is also customisable — SammyFans gallery (unclear wording).
  - SammyGuru: you can "adjust the direction, shape, color, intensity, size, and more" — [SammyGuru](https://sammyguru.com/one-ui-8-5-updates-lockstar-with-unlock-animations-and-aod-controls/)
- **Edit screen and flow.**
  - Steps: LockStar, tap the LockStar pill at the bottom, Unlock Animation, toggle it on, pick a type, adjust settings, Back, Done — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)
  - "Go to Unlock Animation to preview and apply new effects" — [SammyFans](https://www.sammyfans.com/2026/01/14/samsung-one-ui-8-5-lockstar-update-rolling-out/)
  - In 8.5.00.10, Samsung "Improved status bar visibility in Unlock animation edit screen". The original problem is not described — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/)
- **Triggers.** Unlocking "with biometrics or PIN launches the transition" — [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/)
- **Accessibility gate.** The "Reduced animations" accessibility setting must be off or nothing plays — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)
- **[8.5.00.8] "Hundreds" of animations.** Digital Trends (14 Jan 2026) says there are "hundreds of animations to choose from", but gives no breakdown and no names. Samsung's notes don't "confirm an exact count" — [Digital Trends](https://www.digitaltrends.com/phones/your-galaxy-lock-screen-just-got-hundreds-of-samsung-unlock-animations/). The SammyFans page title says "100+", which is not explained in the article. Inference: these counts are type × option combinations, not separate types.
- **Known bug.** A Samsung Community thread titled "LockStar Unlock Animation Turning Off" reported the animation toggle switching itself off after 8.5.00.10. Others did not see it (search summary only; page was 403) — [Samsung Community](https://us.community.samsung.com/t5/Questions/LockStar-Unlock-Animation-Turning-Off/m-p/3492068)

### Inferences
- **The two lists come from the build, not from different versions.** The 6-type list came from the first tipster screenshots. The 11-type list (plus Swirl, 12 in total) comes from hands-on galleries of the same 8.5.00.8 build. The 6-only articles were probably not exhaustive. The type picker likely scrolls.
- **Warp's Flexible / Medium / Elastic is probably the Bouncer setting.** AndroidSage gives the same three words for both Warp intensity and the Bouncer interpolator's "flexible, medium, or elastic characteristics", so it likely conflated the two. Treat Warp's option set as unknown.
- **Proposed re-implementation model, extrapolated from names and short descriptions:**
  - The lock-screen layer is snapshotted and animated away to reveal the launcher.
  - Slide translates the snapshot off-screen.
  - Expand and Spread grow a reveal mask from the touch or unlock point. Spread's mask is a circle, flower or heart, with a coloured fill or edge.
  - Wave and Ripple apply a radial or travelling sinusoidal displacement.
  - Warp applies a lens or bulge displacement.
  - Mosaic pixelates or tiles, controlled by tile intensity.
  - Fade is an alpha ramp.
  - Wiper is a linear wipe mask with a coloured leading edge.
  - Paint uses brush-stroke masks in N stages.
  - Glitch uses horizontal slice offsets or noise with RGB split, controlled by noise size.
  - Swirl applies a rotational twist distortion around the centre, controlled by direction.
  - Every type shares a duration slider and an interpolator (ease-in / ease-out / linear / bounce with N = 4–8 decaying bounces / custom bezier).
- **Most effects need GPU work.** Wave, Ripple, Warp, Glitch, Swirl and Mosaic all look like per-pixel distortions (fragment shader or RuntimeShader on Android 13+, like the AGSL lens already in this project). Slide, Fade, Expand, Spread and Wiper can be built from view transforms or clip masks.

### Gaps
- No numeric duration range, default type or default duration, colour palette, or Spread shape count beyond Circle / Flower / Heart.
- No Custom interpolator editor UI described (bezier handles or not).
- No origin point stated for Wave or Warp.
- Not confirmed whether "unlock point" means the swipe touch point, the fingerprint sensor, or the screen centre. AndroidSage says the touch point for Spread.
- No frame-by-frame description of any type. The visuals above come only from short phrases. Expand, Fade, Wave and Warp are described in a single phrase each, so their exact look is inferred mostly from the name.
- No verbatim APKMirror "What's new" text (403). No YouTube transcripts read.

## Device requirements and limitations [8.0 / 8.5; see One UI 9 section for 9.0.00.5 Flip cover screen]

### Takeaway
- Unlock animations are One UI 8.5 only. That was the Galaxy S25 series on the 8.5 beta in Jan–Feb 2026, with stable 8.5 arriving around the S26 launch.
- Fingerprint effects need One UI 8.0 or later. They do nothing on One UI 7.
- Unlock animations play for biometric and PIN unlocks, per one source. Face unlock and AOD behaviour are undocumented.

### Cited Findings
- "unlock animations are currently limited to devices running One UI 8.5" — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/); "exclusive to One UI 8.5" — [Beebom](https://gadgets.beebom.com/news/samsung-one-ui-8-5-lockstar-update-brings-unlock-animations-aod-brightness-controls); live for One UI 8.5 beta testers such as the Galaxy S25 series — [Android Authority](https://www.androidauthority.com/samsung-lockstar-custom-unlock-animations-3632333/)
- The 8.5.00.10 changelog places Swirl under "One UI 8.5 (Android 16 QPR2)" — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-brings-changes-for-one-ui-8-0-one-ui-8-5/). One UI 8.5 was on the S25 series via beta, with stable expected after the S26 sale — [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/). Beebom expected stable 8.5 around the S26 launch (reportedly 25 Feb 2026) — [Beebom](https://gadgets.beebom.com/news/samsung-one-ui-8-5-lockstar-update-brings-unlock-animations-aod-brightness-controls)
- LockStar 8.5.x "supports One UI 8.5 (Android 16) or earlier" as an app, but the new features are gated per OS version. It requires Good Lock 2025 — [AndroidSage](https://www.androidsage.com/2026/01/16/download-samsung-lockstar-8-5-update)
- The fingerprint effects don't work on One UI 7 — [Android Authority](https://www.androidauthority.com/samsung-good-lock-lockstar-one-ui-8-3580942/), [Dataconomy](https://dataconomy.com/2025/07/25/samsungs-one-ui-8-gets-fresh-lock-screen-tricks/)
- Unlock triggers are "biometrics or PIN" — [SammyFans](https://www.sammyfans.com/2026/02/24/one-ui-8-5-lockstar-gains-a-new-unlock-animation/)
- "Reduced animations" must be off — [Android Police](https://www.androidpolice.com/good-lock-customizations-to-try/)
- The same updates' manual AOD brightness feature applies only to Full-screen-AOD models such as the S24 and S25 — [SamMobile](https://www.sammobile.com/news/new-lockstar-update-screen-unlock-animation-effects-one-ui-8-5/). This is a separate feature and says nothing about unlock animations from AOD.

### Inferences
- The OS gating, plus the new edit screen needing a status-bar fix, suggests the animations rely on SystemUI / keyguard hooks added in One UI 8.5 (Android 16 QPR2), not on anything inside LockStar alone. LockStar likely only supplies parameters.
- On Nothing OS, the equivalent hook point would be the keyguard-dismiss / unlock remote animation path in SystemUI.

### Gaps
- No source says whether the animation plays when unlocking straight from AOD (screen off), from face unlock with bypass, or on swipe-only (no security) lock.
- No foldable / cover-screen behaviour documented.
- No list of eligible models beyond "One UI 8.5", with the S25 series as the beta example.
