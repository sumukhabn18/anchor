# Anchor 47.0.0 — transformation report

10 December 2026 · `com.anchor.focus` · versionCode 48 · Android 15 emulator (x86_64) for device checks

This release is a **partial** transformation. It establishes a new design system and Home, repairs several reliability defects, adds the Anchor Plus subscription end to end in code, and improves the World renderer. Much of the brief is still open and is listed plainly in section G. Nothing here is published, deployed or signed.

Screenshots referenced below are real captures from the emulator in [`docs/v47-screens`](v47-screens).

---

## A. Build status

| Item | Status |
| --- | --- |
| Debug APK (`com.anchor.focus.studio18`, side-by-side) | **PASSED** builds and runs on emulator |
| Release build with R8 shrinking/obfuscation | **PASSED** through `minifyReleaseWithR8`; packaging stops at signing as expected |
| Signed release APK / AAB | **NOT PRODUCED** — needs your keystore passwords (`BUILD_ANCHOR.ps1` / `BUILD_PLAY_BUNDLE.ps1`) |
| Application ID and signing configuration | Unchanged |
| Project validators (`tools/verify_anchor_v32…v46`, world assets) | **PASSED** (brittle exact-version checks updated to "versionCode never decreases"; see section B) |
| JVM regression suites (economy, migration, alarms, Focus guard, timelines, entitlement crypto) | **PASSED** all |
| Backend unit tests (`node --test`) | **PASSED** 25/25, including 6 new subscription tests |

Build note: OneDrive locks Gradle's `build/` folder. Build from a local mirror (the previous release did the same).

---

## B. Engineering report

### What was broken, and what changed

| Area | Problem found | Fix |
| --- | --- | --- |
| Task data | One damaged JSON record made `TaskStore.all()` return an empty list; the next save then overwrote everything | Damaged records are skipped individually; the first damaged copy is kept under `tasks_recovery_copy` before any overwrite |
| Alarms | Android 14+ denies exact-alarm access by default on new installs; alarms were saved but **never scheduled** | Without exact access an inexact window alarm (≤10 min late) is still set; the Alarms screen keeps asking for exact access |
| Home navigation | The breadcrumb said "Home" on every screen; Home had no navigation bar | Real breadcrumb (Today / Tasks / Focus / World / Time / Settings); navigation bar on every tab |
| Quick capture | (new feature) Rebuilding the page moved keyboard focus to a task's check ring, so a second Enter **completed a task** | One persistent field survives re-renders; verified three consecutive entries |
| Focus task picker | White text on white in light mode (platform spinner default) | Palette-aware spinner adapter for all three spinners |
| Timer widget | Exported receiver accepted start/pause broadcasts from **any app** | Actions moved to the non-exported `TimerWidgetActions` |
| World loading | 17 MB GLB read + glTF filtering on the UI thread on every decoration toggle, purchase or lighting change (ANR risk) | Read/filter on a background executor; only GPU upload on the UI thread; raw bytes cached per realm; stale loads discarded |
| World camera | Every reload reset the user's orbit | Same-realm reloads keep the camera (`transformToUnitCube`), new realms start at home |
| World battery | Rendered every vsync forever, even for a still scene | Render-on-demand: stops when nothing animates or moves; touch, loads and the post-touch drift wake it. (Sakura has an authored animation, so it still renders continuously while visible — measured `animations=1`) |
| World rotation | Rotation destroyed the Filament engine and reloaded the model | `configChanges` on `LivingWorldActivity` |
| World text | Hard-coded "REALM 01 / 08", "/12", "/10" | Driven by `RealmCatalog` constants |
| Plus theme after lapse | A Plus theme chosen while subscribed kept showing after Plus ended | Falls back to the default backdrop; saved choice returns on renewal (entitlement check cached for 60 s instead of per frame) |
| Vocabulary retry | A remembered "daily allowance used" blocked even manual Retry until UTC midnight | A user Retry/lookup may re-ask the server once per 10 minutes. The server rejects before any paid call, so this costs nothing |
| Vocabulary copy | Error told end users "the service owner needs to update the provider key" | User-facing wording; entry stays saved, offline dictionary still works |
| Plus page | Content drawn under the status bar (Android 15 edge-to-edge) | Window insets applied |

### Removed
- Hard-coded per-screen colour constants in `MainActivity` (now palette roles).
- Gradient/glow widget backgrounds (replaced by flat Tidewater surfaces).
- The always-running night animation behind the default Home (now a static backdrop; animation only behind a chosen scene theme).

### Not removed (audit found them dead or duplicated; left for a focused cleanup)
legacy island code in `LivingWorldView` and `IslandMesh.make()`, `WorldCatalog`/`WorldGameStore` economy kept for backup compatibility, unused `MainActivity` helpers (`shortVideoMini`, `dashboardInsights`, `chooseTree()`).

### Audit defects — fixed in the follow-up pass (47.0.0, versionCode 48)
1. **Focus guard crash risk — fixed.** `FocusGuardService` now calls `startForeground()` (type `specialUse` on Android 14+) before any stop path, and stops cleanly with `stopForeground` + `stopSelf`. A refused foreground start is caught and logged. *Verified by code review and build; the revoke-Usage-Access race was not reproduced on the emulator (shell cannot start the non-exported service).*
2. **Notifications permission — fixed.** New `NotificationAccess`: no prompt at launch; a short explanation appears when you first save a timed task or start Focus, then Android's dialog. A refusal is remembered and never re-prompted automatically; Settings → Notifications shows "Off" and a tap asks again or opens system settings. Pomodoro break reminders no longer try to post without permission. *Verified on the emulator (explain → system dialog → deny → status "Off").*
3. **Alarm vibration — fixed.** `WakeAlarmService` vibrates with `USAGE_ALARM` (VibrationAttributes on Android 13+, AudioAttributes before), so Do Not Disturb treats it like the alarm sound. *Code-verified; not tested with DND on a phone.*
4. **Main-thread work — partly fixed.** Reminder rescheduling moved off the UI thread at launch and runs via `goAsync()` on boot; reminders are also rescheduled after clock or time-zone changes (new). The date formatter is no longer created 370 times per task. `TimerStore` writes use `apply()`. *Still open:* `MediaPlayer.prepare()` in the alarm service and a few `commit()` calls kept deliberately where the result is checked (world purchases, notes save).
5. **Corrupt data overwrite — fixed** in notes, alarms, world progress and world decorations. New `DataGuard` keeps the first unreadable copy as `<key>_recovery_copy` before any save can replace it. *Verified:* 4 new JVM checks (damaged ledger preserved, copy survives a later save, real empty state not flagged) and an emulator test (damaged notebook → open Notes → save a note → original still stored as the recovery copy).
6. **Widgets — fixed.** The compact task widget now says "to do today" (it counts today's tasks; the large widget counts all open tasks). On a repeating alarm the widget button is now **Skip next**, which skips one ring and keeps the schedule (new `skipUntil` field; editing or toggling an alarm clears it). Task widget list now reports stable IDs. *Widget visuals remain UNVERIFIED (no widget placement on the emulator).*
7. **Undo delete — fixed** for reminders: restoring a task reschedules its reminder. *Still open:* backups omit Notes, Vocabulary, Pomodoro, theme and sound settings.

Validator note: `verify_anchor_v43.py` and `verify_anchor_v44.py` still had exact "versionCode 47" and old header-text checks, so the earlier "all validators pass" was wrong for those two. Both now check intent (version ≥ 47, breadcrumb present); all 13 pass.

### Security and privacy
- No secrets added to the APK or repository. The vocabulary build still ships only **public** Firebase settings (`vocabulary-public.properties`).
- Plus entitlement remains server-signed (RSA-SHA256) and verified on device; there is no editable Pro boolean. Subscription proofs now expire no later than 3 days after the paid period (and never later than 7 days).
- Purchase acknowledgement happens only on the server after verification.
- R8 obfuscation is enabled for release. It slows casual copying but does **not** prevent reverse engineering.

---

## C. Design report

### Identity: "Tidewater"
`AnchorDesign.java` is now the single source of colour, type, spacing, radius and motion.
- **Day:** warm paper `#F4EFE6`, deep-ink text `#14232B`, sea-glass action `#1F6F66`, brass accent `#9A6418`.
- **Night (default):** Anchor's original dark green look, restored at the user's request: teal-black `#0A1014`, softly lit panels `#152027`, text `#EAF6EF`, mint `#9BEFBC`, gold `#F8CE88`. It is the default even when the phone is in light mode; Settings → Appearance still offers Light and Match system. Widgets use the same colours in system dark mode (`docs/v47-screens/today-dark-green.png`).
- One action colour, one warm accent used sparingly (overlines, Plus tags), one alert colour. Roles, not hues, are referenced in code.
- **Type:** serif display (Noto Serif) for titles and key numbers, so screens are recognisable without a logo; system sans for everything functional.
- **Shape and space:** 4 dp grid, three radii (12/18/26), hairline borders instead of glows.
- **Backdrop:** a static gradient with three faint contour lines (a tide chart). It is drawn once per size and has no animation loop.
- **Appearance setting:** Settings → Appearance (Match system / Light / Dark). Choosing an animated scene theme implies night colours.

Screens: [Today light](v47-screens/after_today_light.png) · [Today dark](v47-screens/after_today_dark.png) · [Tasks/Focus/Time/Settings in light](v47-screens/after_tabs_light.png) · before: [old Home](v47-screens/before_home.png).

### Navigation
- Five persistent destinations: **Today · Tasks · Focus · World · Time**. "Alarms" became "Time" because alarms, timer and stopwatch belong together.
- Today replaces the four-tile launchpad. It shows:
  - the date and a line of encouragement;
  - an honest summary ("3 tasks open · 25 min focused");
  - **quick capture** (Enter adds a task for today);
  - the next three open tasks with one-tap completion;
  - Focus and Next-alarm cards;
  - compact doors to the rest of the app, plus a Notes & Vocabulary Lab entry.

### Motion
- New: the completion ring fills and draws a check (~320 ms). It respects reduced motion (instant), gives a confirm haptic and blocks double taps.
- New: the World camera drifts slowly for 14 s after you let go, eased in and out, then stops.
- Existing entrance and touch motion (`AnchorMotion`) was kept.
- **Not done:** a system-wide motion pass, shared-element/tab transitions, and frame-timing measurement. No FPS claims are made.

### World
- Atmospheric fog in each realm's sky colour gives the scene depth ([after](v47-screens/after_world_fog.png) vs [before](v47-screens/before_world.png)).
- Lighting follows the local clock: the sun moves east to west, golden hour lowers and warms it, and night switches to the baked moonlight variant. The World settings menu offers Follow local time / Daylight / Moonlight; the old "evening" preference is migrated.
- **Honest limitation:** the realm models themselves are unchanged. Early districts are sparse and low-poly, and realms differ mainly by geometry silhouettes and sky colour. Making environments feel genuinely realistic and distinct needs new art assets (modelling or licensed packs). Renderer code cannot provide that. There is still no Atlas/map screen; realm selection is a list dialog.

### Sound Studio (rebuilt)
- **Engine:** white, pink and brown noise are now generated live by `NoiseEngine` (xorshift white noise, Paul Kellet pink filter, leaky-integrator brown) instead of 24-second looped files: no repetition and no loop-seam click. Left and right ears are independent (stereo correlation < 0.02). Levels glide over ~40 ms, so sliders never "zip". Each colour is calibrated to the measured loudness of the old files (RMS 0.044, measured with MATLAB), so existing saved mixes keep their volume.
- Rain, ocean, river, fan and fire still use the bundled original loops, mixed alongside.
- **Service:** 2.5 s eased fade-in on play and resume; Pause/Resume and Stop in the notification; the notification names the scene. The noise stream and its wake lock are closed on pause, so a paused mix costs no battery.
- **Screen:** Tidewater light/dark design; a now-playing card (Play/Pause, sleep timer that fades out, Stop); six scenes (Masking and Deep work free; Reading, Rain, Sleep, Ocean are Plus, as before) plus **My mix**; separate Noise and Ambience sections where every sound says what it is good for; tap a sound's name to switch it on or off; sliders change the sound live while dragging. All controls are at least 48 dp with spoken labels.
- **Removed:** the unreachable `SoundscapeActivity`, `SoundscapeService`, `SoundscapeSynth` and its test.
- **Verified on the emulator:** both themes (`docs/v47-screens/sound-studio-light.png`, `sound-studio-dark.png`); Android reports a 32 kHz stereo noise stream plus a MediaPlayer stream when rain is added; pause closes the stream and releases the wake lock; the timer counts down; notification Pause and Stop work. **Not verified:** how it sounds (the emulator has no speaker for me to judge), and a full timer run to the fade-out.
- Also fixed while testing: on this screen and the Plus page, scrolled content slid under the status bar.

### Widgets
- Day/night widget palette (`values/widget_colors.xml`, `values-night/widget_colors.xml`) replaces about 70 ad-hoc colours, using flat surfaces and hairline strokes. Row colours in code use the same roles.
- **UNVERIFIED visually:** I could not place widgets through the emulator launcher via automation. Check them on a phone before release.
- **Not done:** responsive `RemoteViews` size mapping (API 31+), new Word-of-the-day / World-progress widgets, preview images for API < 31.

### Anchor Plus page
- Serif headline and a clear Free vs Plus table. It states that export/restore stays free, always.
- Auto-renewal disclosure uses Play's own price string; nothing hard-codes ₹30.
- Restore and Manage subscription buttons, an obvious **Not now**, and privacy and Play-terms links. No countdowns and no pop-ups. ([dark](v47-screens/after_plus_dark.png))

---

## D. Vocabulary Lab verification

| Test | Result |
| --- | --- |
| Endpoint health | **PASSED** `GET /health` → 200 |
| Unauthenticated define | **PASSED** `POST /v1/define` → 401 |
| Live authenticated AI request (fresh phrase "main character energy in a changelog 2026", from the app on emulator) | **FAILED, blocked externally.** The app obtained a Firebase anonymous token and reached the deployed service. The service returned `provider_credentials`, meaning OpenAI rejected the key in Secret Manager. The app showed an honest error, kept the entry and offered Retry. No fake definition appeared. ([capture](v47-screens/vocab_live_ai_result.png)) |
| Offline dictionary / cached lookups / persistence / 600-entry import | Not re-run this release; the code paths are unchanged apart from the retry recheck. Previous signed-build results are in `dist/VOCABULARY_VERIFICATION.md` |
| "Daily AI allowance reached" | **Explained.** The client shows it only after the server returns HTTP 429 `daily_limit` / `global_daily_limit`. It then remembers the pause until 00:00 UTC. The older production revision's limit was 10 attempts per account per day, so a few failing Retries during the outage could exhaust it. The client now re-checks with the server on a user Retry (at most every 10 minutes), so a stale pause clears. |
| Quota semantics (unchanged, documented) | Offline, cached and free-dictionary lookups never touch the AI allowance. The server reserves before calling the provider and **refunds** definitive pre-generation failures (bad key, no access, provider quota, provider busy). Timeouts are not refunded, because they may already have been billed. Per-minute (12) and per-day (10 default, 600 shared cap) limits remain. Spend limits were not changed. |

**Exact blocker:** create a working OpenAI API key with billing enabled, add it as a **new version** of Secret Manager secret `anchor-openai-key`, then deploy a new `anchor-vocabulary` revision that references that version. Optionally pre-check with `backend/check-provider.mjs` (one real metered request). After that, repeat the acceptance test: a new phrase, then force-stop, reopen, and confirm it persists.

---

## E. Subscription readiness (Anchor Plus, `anchor_plus_monthly`)

| Item | Status |
| --- | --- |
| Client: Play Billing 8 SUBS query, base-plan offer, purchase flow with obfuscated account ID | Implemented, compiles; **UNTESTED** (no Play-installed build or license tester) |
| Client: restore (SUBS + legacy INAPP), pending state, cancel message, Manage-subscription deep link | Implemented; **UNTESTED** on Play |
| Backend: `purchases.subscriptionsv2.get` verification, state mapping, server acknowledgement, linked-token supersede, RTDN `subscriptionNotification` + voided subs | Implemented; **unit-tested** (state mapping, expiry, account/product binding, proof capping, RTDN decoding) |
| States | ACTIVE, IN_GRACE_PERIOD → Plus · CANCELED → Plus until expiry · ON_HOLD, PAUSED, EXPIRED, PENDING → not Plus |
| Existing lifetime Pro buyers | Keep Plus (lifetime proof still accepted) |
| Backend deployed | **NO** (no deployment made) |
| Sandbox purchase, cancel, restore, renewal, grace, hold, refund | **NOT TESTED** — requires Play Console product and license testers |

Feature allocation: Plus gates scene themes, extra Sound Studio presets and the personal Today line. It does **not** include an AI-definition allowance yet: the vocabulary service authenticates anonymously, so it cannot see Plus status. Adding that safely needs the Plus account token passed to `/v1/define` and a per-tier limit on the server.

At the published gpt-4.1-mini rates, about US$0.00055 per lookup, 100 Plus lookups/month cost about $0.06. That is well inside ₹30 after Google's fee, provided the server keeps hard caps.

### Play Console setup (you)
1. Create subscription **`anchor_plus_monthly`** with one auto-renewing monthly base plan priced at ₹30 (India). Keep Play's default grace period and account hold.
2. Enable Real-time developer notifications to the existing RTDN Pub/Sub topic. Subscription events now route through the same private `rtdn` service.
3. Add license testers, upload an internal-testing build made with `BUILD_PLAY_BUNDLE.ps1` (commerce enabled), and run: purchase, then restore on a second device, then cancel (Plus remains until expiry), then let the test renewal lapse, then refund/revoke.
4. Deploy the updated backend (`core.mjs`, `server.mjs`) to the commerce API service and the RTDN service. The service account needs Android Publisher API access (already used for the lifetime product).

---

## F. Release checklist (in order)

1. **Rotate the OpenAI key** (section D). Without it, no live AI definitions.
2. Deploy the updated backend, then run the subscription sandbox tests in section E. Do not ship Plus until a test purchase verifies.
3. Build signed with your keystore: `.\BUILD_ANCHOR.ps1` (sideload) or `.\BUILD_PLAY_BUNDLE.ps1` (Play). Install over the current app to confirm data survives the upgrade. The schema and prefs keys are unchanged, but a signed upgrade test was **not** run this time.
4. On a real phone, check: widgets in light and dark, an alarm firing with and without exact-alarm access, Focus blocking, and the World on a mid-range GPU.
5. Update the Play listing and Data safety form for subscriptions. Confirm privacy-policy text mentions subscription processing.
6. Trademark search for "Anchor" in your markets before commercial branding.

---

## G. Definition of Done — honest status

| # | Requirement | Status |
| --- | --- | --- |
| 1 | Major features work | PARTIAL — Today/Tasks/quick capture verified; alarms improved, not device-tested |
| 2 | Data survives upgrade | UNVERIFIED (no schema changes; signed upgrade not run) |
| 3 | Intuitive navigation | PASSED on emulator for Today and tabs |
| 4 | Consistent, distinctive design | PARTIAL — system and Home done; other screens recoloured, not redesigned |
| 5 | Distinct, interactive worlds | NOT DONE — renderer improved, assets unchanged, no Atlas |
| 6 | Smooth animations on tested hardware | UNVERIFIED (no frame-timing measurements) |
| 7 | Attractive, functional widgets | PARTIAL / UNVERIFIED visually |
| 8 | Vocabulary offline/cached/live AI | Offline and cached unchanged; live AI BLOCKED by provider key |
| 9 | Understandable, recoverable errors | PASSED for vocabulary paths tested |
| 10 | Premium securely enforced | Implemented and unit-tested; UNVERIFIED end to end |
| 11 | Billing tested with supported flows | NOT TESTED |
| 12 | App builds | PASSED (debug; release up to signing) |
| 13 | Automated tests pass | PASSED (validators, JVM suites, backend 25/25) |
| 14 | No concealed blockers | This document |
| 15 | Limitations documented | This document |

### Recommended next work, in priority order
1. Remaining reliability items: alarm `MediaPlayer.prepareAsync`, and include Notes, Vocabulary and settings in backups.
2. Listen to Sound Studio on a real phone with headphones and adjust scene levels by ear.
3. World art direction: a smaller set of 3–4 realms rebuilt with distinct silhouettes and materials, and an Atlas screen.
4. Responsive widgets plus Word-of-the-day and World-progress widgets.
5. Plus AI allowance (server-side per-tier limits).
