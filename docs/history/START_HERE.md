# Start here — Anchor

This archive contains the full Android Studio / Gradle **source** for Anchor.

For signed releases and sharing by WhatsApp, see `docs/SIGN_AND_SHARE.md`.

On Windows, extract the archive to `C:\Projects\AnchorFinal`, open `C:\Projects\AnchorFinal\Anchor`, then run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-final-release.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_SIGNED_ANCHOR.ps1
```

**The signed APK is generated on your computer using your private signing key**, not included in the source ZIP. The output after a successful build is `dist\Anchor.apk`. Do not use a new signing key to try to update an old release installation.

Current archive verification includes Java syntax/manifest/resource consistency and pure-Java economy, world, alarm and challenge-variation tests. Real Android compilation and locked-screen alarm testing remain required. Keep system Clock enabled as a backup.
