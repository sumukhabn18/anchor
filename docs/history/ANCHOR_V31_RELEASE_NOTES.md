# Anchor v31 — Focus redirect, honest analytics, Filament JNI repair

## What changed

- **Focus:** When a selected distracting app is detected during an active Focus session, Anchor immediately attempts to return to Android Home. Previously the attempt was delayed by five seconds. During any delay, the selected app is hidden by an opaque, touch-blocking shield with a compact message near the bottom. The guard now polls Usage Access more frequently during an active Focus session.
- **Android limitations:** Usage Access detects an app only *after* it appears as foreground, and Android may restrict background Home launches. On restricted devices the shield remains until the user swipes Home. This is a best-effort interruption, not a guaranteed pre-launch block. An ordinary unprivileged APK cannot enforce the user's requested perfect behavior while retaining unrestricted payments.
- **UPI:** The Accessibility service remains absent, and GPay/PhonePe/Paytm/BHIM and system packages remain excluded from blocking. The app displays no overlay intentionally over them. Some payment providers may reject any app with active overlay capability, and payment compatibility is not guaranteed.
- **Analytics:** Removed the misleading zero-valued Reels / Shorts-count graph. With Accessibility disabled, precise Reels/Shorts view counts are unavailable. The replacement animated chart shows estimated *minutes spent in Instagram and YouTube apps*, based on Android Usage Access. This includes other content besides short videos and is labelled accordingly. Focus minutes count completed sessions only.
- **Graphics:** Explicitly loads `filament-utils-jni` before creating the Filament camera Manipulator, addressing the specific `UnsatisfiedLinkError` shown in the phone diagnostics. The original staged GLB world models, camera controls and native fallback remain.
- **Other features:** Same Android `applicationId` (`com.anchor.focus`), version code 31, existing signing config and TaskStore / alarms / Focus history / realm campaign unchanged.

## Building on Windows

1. Keep the v31 source ZIP together with `Anchor_Build_v31_FromDesktop.ps1`, or extract the ZIP yourself.
2. For the automatic helper, from the directory containing the ZIP run:

   `powershell -NoProfile -ExecutionPolicy Bypass -File .\Anchor_Build_v31_FromDesktop.ps1`

3. If already extracted, enter `C:\Projects\Anchor31\Anchor` and run:

   `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR_v31.ps1`

4. The signing script prompts locally for your original *store* and *key* passwords; do **not** upload your keystore or share your passwords. If signing fails with `Given final block not properly padded`, double-check the private-key password.
5. A successful verified release is at `C:\Projects\Anchor31\Anchor\dist\Anchor.apk`.

## Testing on the actual phone

1. Preserve your existing installed Anchor. Install v31 as a signed update using the *same keystore and alias*; never uninstall before backing up your progress.
2. Grant Usage Access and, if comfortable, Display over other apps. Keep Anchor Accessibility **off**.
3. Start Focus from the app; open Instagram. Verify it is covered and a Home redirect is *attempted immediately*. If your phone blocks the redirect, verify the shield is unclickable and Home gesture works.
4. Start and resume Focus using the widget; repeat the Instagram test. Check that pausing the widget stops blocking.
5. Test Google Pay / your preferred UPI app with Focus active. If payments are blocked, disable Anchor's overlay permission and restart before retrying. Do not attempt to bypass payment security warnings.
6. Open Focus weekly analytics. The former Reels / Shorts counter should now say **not available**; the new graph should say **Instagram + YouTube minutes**.
7. Open World -> Graphics diagnostics. Verify whether Filament now starts without `Manipulator.nCreateBuilder` errors. If not, collect `adb logcat -d -s AnchorRealm3D:* AndroidRuntime:E` and address that device-specific error before distributing.
8. Verify a wake alarm and its next-ring countdown banner still work.

## Verification scope

Passed: 57 Java source parse checks, 13 targeted v31 checks, 34 payment exemption assertions, 1,597 wake-challenge assertions, 10 timer assertions, 20 core-rule assertions, 20 world geometry tests, the 12-world asset manifest check, and legacy source contracts. These are **not** a full Gradle APK compilation or device test. The Android SDK and original signing key are not available in this environment.
