# Signing and sharing Anchor

## What changes for the user

The displayed application name and distribution APK filename are simply **Anchor** and **Anchor.apk**. Android still stores a `versionCode` and internal `versionName` in app metadata; these are mandatory/normal for app updates and are not shown in the launcher title.

This source's release package ID is **`com.anchor.focus`**, internal `versionCode` **21**. Its debug package ID remains **`com.anchor.focus.studio18`** to avoid unintentionally overwriting a previously tested debug variant. A signed release APK cannot automatically update a differently named debug application. Export a JSON backup from the old version before migrating.

## To sign on Windows

1. Extract this ZIP to e.g. `C:\Projects\AnchorFinal\Anchor`. Open **that** folder in VS Code so `settings.gradle` is at the root.
2. Install Android SDK Platform 36 and Build Tools from Android Studio. Use Java 17.
3. Find the **same `.jks` and alias used to sign the APK you already distributed**. The default script checks `%USERPROFILE%\AnchorKeys\anchor-release.jks` and `%USERPROFILE%\AnchorKeys\anchor-upload.jks`.
4. Run in VS Code PowerShell:

```powershell
Set-Location 'C:\Projects\AnchorFinal\Anchor'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
powershell -NoProfile -ExecutionPolicy Bypass -File '.\scripts\test-final-release.ps1'
powershell -NoProfile -ExecutionPolicy Bypass -File '.\BUILD_SIGNED_ANCHOR.ps1'
```

For a different key path:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File '.\BUILD_SIGNED_ANCHOR.ps1' -SigningKey 'C:\YourPrivateFolder\original-anchor.jks' -SigningAlias 'the-original-alias'
```

If you still have the previously signed RELEASE APK, use `-PreviousReleaseApk 'C:\path\OldAnchor.apk'` to verify that its certificate fingerprint matches the new one before distributing. Never supply a previous **debug** APK for this comparison.

Only if this is truly your FIRST EVER signed release, and you have no existing signing key, generate one locally with Android's `keytool`, following `docs/RELEASE_SIGNING.md`. Preserve the new JKS for all future updates. **Never send your JKS/passwords to anyone, including an AI assistant.**

The script creates:

- `dist\Anchor.apk` — signed, R8-minified APK for distribution
- `dist\SHA256SUMS.txt` — checksum for your download page
- `dist\VERIFIED_BUILD.txt` — public certificate digest and APK checksum

It deliberately refuses to create a random new keystore automatically.

## App-opening PIN removed

Anchor opens directly with no access PIN or lock-screen gate. Updating a device from the PIN-enabled release clears only the obsolete local PIN verification data. The **Focus** app blocking feature is still optional and unchanged; app opening and Focus blocking are unrelated.

The Android wake-up challenge still uses a separate challenge-dismissal flow. It has no general app PIN requirement.

## Sending to 100 friends

1. Test on your own phone first: 2-minute alarm, lock screen, solve challenge, mute/volume, reboot, varied maths/typing/colour questions, data import, all widgets and world shop.
2. Test the SAME signed APK on 3–5 friends' phones before scaling up.
3. Share **only** `Anchor.apk` via an HTTPS release download link, then paste that link into WhatsApp. You can share the APK directly, but WhatsApp or Android might restrict attachments or unknown-source installation.
4. Tell testers to verify the publisher, and never ask them to disable Play Protect. Android can require an **Install unknown apps** confirmation; a signed sideloaded APK cannot bypass that protection.
5. If you want fewer security prompts and automatic updates, use Google Play testing instead: up to 100 testers on the **internal** testing track, or more through closed testing (subject to approval and policies).

## No zero-error guarantee

Do not rely on an untested wake alarm as your only morning alarm. Android/OEM device behavior, exact alarm access, notification permission and full-screen intent permission affect delivery. Keep the system Clock as a fallback until it works on your actual phone.
