# Anchor v30 — Focus continuity, alarm confirmation, world recovery

This version uses the v29 Android foundation, which contains the twelve textured GLB realms and the UPI-aware Focus blocker, not the older v25-only Infinity Castle demo. Same `com.anchor.focus` application ID, new version code 30. **It is a source candidate; signed APK installation and real-device testing remain necessary.**

## Corrected behavior

- **Focus widgets:** pressing Start from a home-screen widget now starts the foreground blocking service when Usage Access and Display Over Other Apps are granted; widget Pause stops the guard and Resume restarts it. A Focus timer without these permissions is not advertised as an active blocker.
- **Leaving Anchor:** the blocking service runs independently of the Anchor activity and has a persistent notification. Selected apps display a five-second compact warning over a touch-blocking shield, followed by a best-effort Home redirection. If Android denies the Home launch, users must swipe Home; the underlying blocked app remains covered while the service is alive.
- **UPI and calls:** known payment apps (Google Pay India, PhonePe, Paytm, BHIM), selected banks, dialer and Android security pages are not blocked. **WhatsApp is not considered a payment app** and can be selected for blocking. No Accessibility service is declared.
- **Alarm:** creating, editing or enabling an alarm shows a five-second in-app banner with the calculated time remaining until it rings, plus an explicit scheduling failure notice if a required permission is absent.
- **World:** all twelve previous GLB environments, saved stages, wallet and decorations are preserved. Renderer initialization attempts OpenGL and the platform default backend, adds filmic tone mapping and restrained bloom, and provides a user-triggered retry in World → Settings. Error messages are available in Graphics diagnostics. The native procedural renderer remains a fallback if the phone cannot initialize Filament.

## Important Android limitations

**An ordinary Android app cannot guarantee unbreakable app blocking AND unrestricted UPI payment compatibility.** Without an Accessibility service, Usage Access + a foreground service + an overlay are best-effort. Some Android versions/OEMs kill background processes. Force-stopping the app, disabling the overlay, or revoking permissions ends enforcement. Background activity launch restrictions may prevent the automatic Home redirect. GPay can block payments while it detects another app drawing over the screen, and may require the overlay permission to be revoked on some devices. The service is intentionally never drawn over known payment apps, but this is not a Google Pay guarantee. Never bypass GPay security checks; if payments are restricted, disable Anchor's Display Over Other Apps permission and restart as directed by Google Pay.

Likewise, cinematic photorealistic worlds from reference paintings require original professional 3D assets, materials, lighting and GPU testing. This release improves the pipeline and light treatment without claiming AAA graphical quality.

## Build on Windows

1. Extract the single v30 ZIP to a **new** directory such as `C:\Projects\Anchor30` (the `Anchor` project directory is inside it).
2. Open PowerShell and run:

   ```powershell
   Set-Location 'C:\Projects\Anchor30\Anchor'
   powershell -NoProfile -ExecutionPolicy Bypass -File '.\BUILD_ANCHOR_v30.ps1'
   ```
3. Enter the existing keystore password and private key password at the hidden prompts. Use your **original** signing identity (alias `anchor-release`); do not create a new keystore. Verify the expected signing fingerprint in the signing script.
4. The signed APK, **only after a successful build**, is at `dist\Anchor.apk`.

## Mandatory phone acceptance tests

- Confirm the old Anchor APK is updated in-place. **Do not uninstall** because local data may be lost.
- Allow Usage Access + Display over other apps and verify the Focus guard notification. With Instagram selected, start Focus in Anchor, swipe Anchor away from Recents, launch Instagram. Check the notice and touch shield. Repeat by starting a session from the **home-screen Focus widget**. Repeat after a few minutes and after a screen lock/unlock cycle.
- Confirm WhatsApp is selectable. Do not mark actual payment apps for blocking.
- Open GPay and another UPI app during an active Focus session. Confirm payment functionality. If either payment app blocks transactions, disable Anchor's overlay permission and use timer-only Focus or Android Digital Wellbeing; no code-level exemption can override the payment provider's policy.
- Add and enable an alarm; verify the remaining-hours banner appears for around five seconds. Set an alarm several minutes ahead, test locked screen → challenge → solving correctly → dismissal.
- Open Sakura Sanctuary, choose World → Settings → **Retry high-detail 3D renderer** if needed; then inspect **Graphics diagnostics**. For a persistent failure connect an Android phone by USB with debugging enabled and capture `adb logcat -d -s AnchorRealm3D:* AndroidRuntime:E`.
- Verify existing tasks, alarms, world Essence and stages, focus history and widgets survive the signed update.

## Offline verification performed

- 57 Java files parsed successfully; Android XML and manifest parsed; 12 staged GLB files validated by the existing asset checks.
- 34 Focus guard policy assertions; 1,597 alarm question assertions; 756 realm economy assertions; 636 realm geometry assertions; 360 material assertions; 23 saved-progression assertions; additional v30 code-contract checks.
- **Android Gradle compilation, signed APK generation, GPU rendering, app-blocker persistence and GPay payment compatibility were not executed or verified here.**
