# Anchor — Focus & Notes Quality Update (Internal build 43)

Base: full Anchor 42 source. **Same application ID `com.anchor.focus`**, same signing workflow, 13 worlds and construction ledger. Internal versionCode = 43, versionName = 43.0.0. User-facing app label stays **Anchor**.

## What changed

1. **Home navigation:** The small ANCHOR wordmark in the primary Tasks, Focus, Alarms and Settings screens has become a larger touch target labeled `‹ ◉ ANCHOR · Home`. The Worlds header, Pro screen, Themes screen, Wake Alarms screen and new Notes screen also provide a Home return action. It does not erase state.
2. **Notes:** Tasks now offers `Open Notes · multiline notebook`. Create/edit/search/delete multiple independent notes, write as many lines as needed, automatic local save on backgrounding or back navigation. The existing per-task Details box now starts at 5 lines, is multiline and preserves its original TaskStore persistence. Notes are private SharedPreferences under `anchor_notebook_v1`; no cloud notes/sync is claimed.
3. **Mindful Pause polish:** Animated hourglass has a progress ring, moving orbit/dust, improved glass appearance, and a hardware-accelerated Canvas. Redraw scheduling reduced. The distraction overlay now attempts to handle the Back key itself; an OEM-compatible touch shield fallback is available. A Focus warning remains visible on Home for 12 seconds. **This is best-effort monitoring, not an unbypassable OS lock.** Users can still use system controls and emergency services. The 15/20/30 second Mindful Pause deliberately permits app use after the countdown; use an active Focus session to block chosen distracting apps.
4. **Themes:** A live preview is available before applying a theme. The chooser explains each theme and renders just one preview instead of launching eleven simultaneous animations. Some theme visual effects have been made more vivid, without changing saved choices until Apply is tapped. Reduced-motion and power-saver behavior remains in force.
5. **Payments:** The existing optional Play Billing / Firebase / Cloud Run source is unchanged. Local APK remains entirely usable without account or Pro purchase. **Anchor Pro payments are NOT active** until the owner configures real Google Play and Cloud credentials and tests the commercial AAB. See `docs/COMMERCIAL_SETUP.md`.

## Important constraints

- No new Android permissions or Accessibility service. Known UPI apps, system screens and phone dialers stay exempt from the optional Focus overlay. Android OEM restrictions can still make usage-monitoring/overlays unreliable. Test on actual phones and verify GPay/PhonePe before sharing.
- No changes to original signing identity, persistent campaign data, world geometry or GLB assets. Keep the existing app installed; uninstalling can erase data.
- All thirteen worlds remain in the same order and no locked-world spoilers were added.
- Offline source and contract checks cannot substitute for an Android SDK build and physical testing.

## Build signed APK on Windows

1. Extract this ZIP to a new folder, e.g. `C:\Projects\Anchor43` (which contains `Anchor\`).
2. Open PowerShell in `C:\Projects\Anchor43\Anchor` and run `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1`.
3. Enter **original** release keystore and private-key passwords (never share them). Keep original signing certificate. The resulting signed APK should be at `dist\Anchor.apk` if the build completes.
4. Install OVER the older Anchor app. Test 20-second Mindful Pause, selected Focus blocking while foreground/background, opening protected GPay/PhonePe, every Home link, multi-line notes after phone restart, themes and alarms.

## Play Store (later)

Set up Google Play Console and merchant profile, Firebase project, deploy the backend in `backend/`, create a non-consumable product `anchor_pro_lifetime`, configure public values in `commerce.local.ps1`, and build with `BUILD_PLAY_BUNDLE.ps1`. Test Google Play purchases/refunds/restores using an internal testing track. Never put keystore passwords, backend service account keys or entitlement signing private keys into APK/source ZIP.
