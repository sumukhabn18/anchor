# Anchor v35 — World Journey & Sound Studio

This is the full editable successor to the user-supplied `Anchor_v34_World_FULL_SOURCE.zip`. It retains the existing Android application ID `com.anchor.focus`, upgrades the internal version code to 35 and keeps the original release signing configuration. No keystore or passwords are included. The debug application retains its separate `.studio18` package ID.

## Changes in this release

- World settings → **Preview any district (visual only)**: inspect stages 0–12 of the chosen realm without making purchases. The main upgrade button becomes Exit District Preview, and decoration changes are disallowed during the preview. Selecting a different realm exits the manual preview. Locked previews do not modify the ledger.
- World settings → **Campaign journal & focus forecast**: read actual wallet balance, earned/invested Essence, completed districts, and estimated remaining eligible focus at 1/2/3 hours per day. Costs, credit rate (10 Essence/minute), stage sequence and persisted ledger are unchanged. Full campaign before credits costs 522,288 Essence (~870.48 focus hours).
- World: daylight/moonlight and reduced-motion preferences persist; the native fallback uses the same displayed district as Filament. Successful renderer retries clear previous diagnostic errors. Runtime GLB stage filtering drops animation channels for unreachable nodes so locked objects do not have live animation targets.
- New asset-backed animations: Sakura has three moving stream-highlight groups and a district-2 waterfall sheen; Lotus City gets a rotating pool ornament at district 5; Skyglass Metropolis gets an observation-deck beacon at district 10; Infinity Castle receives a rotating crown at district 12. These are procedural geometry accents, not fluid simulations or photorealistic new cities. All 12 v34 environments remain, with the other 8 GLBs unchanged. The new Python generation tools take v34 master assets as input. Prebuilt GLBs are already packaged and no Blender/NumPy is needed to build the Android app.
- Sound Studio: 15/30/45/60/90/120-minute timer, countdown, five-second fade logic, one-tap white noise, saved slider mix when playback stops, audio focus requests, pause/duck/resume behavior, release of muted channels, normalized aggregate gain, media wake mode while playing. The original eight generated OGG loops are retained; these are synthetic textures, not field recordings. Changing sliders does not restart the sleep timer. The World ambience is suppressed when entering/refreshing World while Sound Studio is active.
- Build pipeline: existing wrapper is included. V35 source checks and JVM assertions run from BUILD_ANCHOR.ps1. Java syntax auditing now also rejects duplicate declared method signatures (including onResume). The ordinary Gradle build still remains the authoritative compile check.

## Windows installation / build

Extract into a **new directory**, e.g. `C:\Projects\Anchor35`, so the resulting `Anchor\app\build.gradle` is under that directory. Do not overwrite the v34 source. Open PowerShell in the extracted Anchor folder:

```powershell
Set-Location 'C:\Projects\Anchor35\Anchor'
powershell -NoProfile -ExecutionPolicy Bypass -File '.\BUILD_ANCHOR.ps1'
```

The build helper detects an available JDK path, uses the current Android SDK, runs source checks and signs with the original release key. Enter passwords only at the private prompts. If available, use `-PreviousReleaseApk 'C:\path\to\your\old\Anchor.apk'` to check the previous signed artifact's certificate. The optional path must point to the actual old release APK, not a debug APK. The bundled signing workflow also checks the previously configured release certificate fingerprint. The final APK is `dist\Anchor.apk` only **after** a successful build/signature check.

## Validation performed here

- 72 Java sources parsed successfully with duplicate method detection; deliberate duplicate-onResume fixture rejected.
- 25 XML files parsed; existing manifest/resource checks and 20 v32 and 18 alarm source contracts passed.
- 13 targeted v35 source checks and 4 additional animated-asset stage checks passed.
- All 12 GLB masters pass stage gating checks across 13 geometry states and eight decoration gates; each has a distinct final-stage geometry signature and embedded image data.
- 3,639 new JVM assertions for preview calculations, campaign forecasting, audio gain and timer fading passed.
- Legacy Focus, Mindful Pause, Pomodoro, alarm, timer, economy, procedural world, material, and saved-ledger tests passed (15 JVM test programs total including the new one).

**Not verified here:** Android SDK/Gradle compilation, R8, APK signing, actual device graphics, visual quality of the animation/materials, FPS/thermal behavior, actual Sound Studio audio focus, fade timing with the screen locked, or UPI transactions. This is a source release candidate, not a signed APK or a declaration of phone readiness. The original v34 preview image is retained as historical v34 geometry evidence, not a v35 phone screenshot. Android device tests are required before distribution.

## Device checklist

1. Back up normal user data and retain the original signed APK. Prefer a separate debug installation for first graphics tests.
2. Preview Sakura at 0, 2, 5, 12; inspect stream and waterfall; switch day/night and reduced motion. Reopen World and check preferences persist.
3. Preview Lotus at 4 and 5, Skyglass at 9 and 10, Infinity at 11 and 12; confirm landmark animation is absent before its stage. Exit the preview; verify balance and purchased levels have not changed.
4. Complete a real eligible focus session, purchase an affordable district, reopen, confirm wallet and structures persist. Check locked realms still cannot be purchased. Verify camera and graphics fallback.
5. Open Sound Studio, select white noise; set a 15-minute timer; change sliders and verify countdown does not reset. Check background playback and fade/stop, muted channels, stop retaining the mix, audio focus on calls/other media, and low listening volume.
6. Test existing alarms (including the lock-screen challenge), Focus widget, Mindful Pause, Pomodoro, app blocking and UPI. The existing overlay-based blocker remains best effort, and UPI compatibility cannot be guaranteed by source tests.
