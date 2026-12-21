# Create a signing key and build distribution files (Windows)

A release signing key is **permanent identity infrastructure**. Back it up securely. Never put it in the project ZIP or GitHub repo. **Do not replace an existing Play app's upload key casually.**

## 1. Generate a private upload/release keystore

PowerShell (replace values and use your own strong passwords):

```powershell
New-Item -ItemType Directory -Force "$HOME\AnchorKeys" | Out-Null
keytool -genkeypair -v -keystore "$HOME\AnchorKeys\anchor-upload.jks" -keyalg RSA -keysize 3072 -validity 10000 -alias anchor-upload
```

Follow the prompts. Keep an encrypted external backup of your JKS and credentials. **Do not paste private key material into ChatGPT or commit it to Git.**

## 2. Configure signing for this PowerShell session

```powershell
$env:ANCHOR_KEYSTORE = "$HOME\AnchorKeys\anchor-upload.jks"
$env:ANCHOR_KEY_ALIAS = "anchor-upload"
```

Enter passwords securely in PowerShell and convert them only for the current process environment (Gradle reads plaintext process environment variables):

```powershell
$secureStore = Read-Host "Keystore password" -AsSecureString
$secureKey = Read-Host "Key password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureStore)
try { $env:ANCHOR_STORE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureKey)
try { $env:ANCHOR_KEY_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
```

Clear the session environment variables afterward. Be aware environment variables can be exposed to other processes under your account; use a dedicated protected workstation for release signing.

## 3. Build

From the extracted project root:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build-release-apk.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build-play-bundle.ps1
```

Outputs:
- Signed friend APK: `app\build\outputs\apk\release\app-release.apk`
- Play bundle: `app\build\outputs\bundle\release\app-release.aab`

Keep Play App Signing enabled in Play Console and submit your **signed AAB**. AAB files are **not directly installable on a phone**. Check certificates with `keytool` or `jarsigner` before uploading.

## Key rules
- Package ID stays `com.anchor.focus` after publishing; don't change it accidentally.
- Increment `versionCode` for every Play update (current source versionCode **19**).
- Keep release key and access credentials for years. Google has upload-key reset processes, but avoid relying on them.
- If older debug versions exist on your phone, back up your tasks before uninstalling to switch signing identities.


## Verification

`BUILD_SIGNED_ANCHOR.ps1` runs the signed release build and verifies the signature and R8 mapping automatically. Do not distribute if `apksigner verify` or R8 mapping checks fail. The verification script creates `dist/Anchor.apk` and its `SHA256SUMS.txt` file. Always compare the release certificate to the prior distributed version before telling existing users to update.
