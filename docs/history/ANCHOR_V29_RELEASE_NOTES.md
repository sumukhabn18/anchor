# Anchor v29 — Focus shield and World renderer repair

## Changed
- Keeps the v28 Focus app selection, limits, UPI package exceptions, and Usage Access + overlay design. No Accessibility service.
- Blocked apps now show a **small centered card** for five seconds. A translucent, full-window touch shield makes the blocked app unusable behind the card. After five seconds Anchor tries to return Home. If Android restricts the background Home launch, the shield remains until the user manually uses the Home gesture. Emergency pause remains in the Focus notification.
- The twelve realms retain the same staged GLBs and 12-stage progression. The Filament viewer waits for a real view size, requests the OpenGL ES backend, validates successful glTF asset creation, and normalizes camera framing. The native renderer remains visible until model readiness is confirmed. Optional lighting effects are allowed to fail independently instead of aborting all graphics.
- A renderer problem is logged with tag `AnchorRealm3D`, while the native renderer remains available; normal users no longer see the old `3D engine could not start` toast.
- Android versionCode **29**, versionName **29.0.0**; same `applicationId` and **same signing key required** for updating an existing installation.

## Important limitations
- Without Accessibility, instant tamper-resistant blocking cannot be guaranteed on every Android device. The Usage Access / overlay guard has polling and may briefly display a distracting app before the shield appears. Android can prevent background Home navigation; manual Home swipe remains possible.
- A fullscreen touch shield (although mostly transparent) is necessary to prevent interaction behind a small card. Overlay can still affect a payment app until removed, so **UPI compatibility is not guaranteed**. Keep Anchor Accessibility disabled and revoke overlay permission if payments are blocked.
- Filament startup cannot be confirmed without actual phone logs. This revision fixes identifiable readiness, initialization-order and camera problems; hardware/driver/native crashes may still occur.

## Test on phone
1. Preserve existing installed Anchor and signing key. Install signed v29 as an update, never uninstall first.
2. Grant Usage Access and Display-over-other-apps only if comfortable. Enable blocking for Instagram, Focus for 15 min, open Instagram; compact 5-sec card appears and Instagram remains untouchable. At 5 seconds it should return Home where Android permits.
3. Ensure GPay, PhonePe and BHIM can complete a payment before and during Focus. If blocked, disable Anchor's overlay and restart the payment app; don't attempt to override their safeguards.
4. Open Sakura Sanctuary, ensure it loads via Filament rather than the native low-poly fallback. If not, collect `adb logcat -d -s AnchorRealm3D:* AndroidRuntime:E` and the phone model. Do not share passwords.
5. Test wake-up challenges, widgets, tasks and saved progress.

## Build
On your PC, extract this zip, run `BUILD_ANCHOR_SIGNED_UPDATE.ps1` from inside `Anchor/` with your original existing release keystore. APK is expected under `dist/Anchor.apk` **only on a successful signed build**. No signed APK is included.
