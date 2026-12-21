# SIGN_RELEASE.ps1 - build and sign the Anchor release (APK + AAB) with YOUR existing release key.
#
# Run it yourself in your own PowerShell window:
#     powershell -ExecutionPolicy Bypass -File .\SIGN_RELEASE.ps1
#
# - Passwords are typed into this window only. They are never written to disk, to the project or to a log,
#   and the environment variables that carry them to Gradle are cleared when the script ends.
# - Before building, it checks that the keystore holds the SAME certificate as the Anchor already on your
#   phone (dist\Anchor.apk, v46.0.0). If it does not match, it stops: a different key cannot upgrade the app.
# - Billing stays OFF in this build (ANCHOR_COMMERCE_ENABLED=false) until Play Console and the backend are ready.
param(
    [string]$Keystore = $(if ($env:ANCHOR_KEYSTORE) { $env:ANCHOR_KEYSTORE } else { Join-Path $HOME "AnchorKeys\anchor-release.jks" })
)
$ErrorActionPreference = 'Stop'
$Expected = 'e949a8adf8c70d2caa34561492daad838ddbf2d8b91ed93e65834b419a80ea82'   # cert SHA-256 of the installed Anchor
$Project  = $PSScriptRoot
$Build    = Join-Path $HOME "AnchorBuild"
$env:JAVA_HOME   = 'C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$buildTools = Get-ChildItem "$env:ANDROID_HOME\build-tools" -Directory | Sort-Object Name | Select-Object -Last 1
$apksigner = Join-Path $buildTools.FullName 'apksigner.bat'

function Get-Plain([Security.SecureString]$s) {
    $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
}
function Get-Sha256([string[]]$lines) {
    $line = $lines | Where-Object { $_ -match 'SHA-?256' } | Select-Object -First 1
    if (-not $line) { return '' }
    return (($line -split '(?i)SHA-?256[^:]*:\s*')[-1] -replace '[^0-9A-Fa-f]', '').ToLower()
}

$logDir = Join-Path $Project 'build-logs'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
Start-Transcript -Path (Join-Path $logDir 'sign-release.log') -Force | Out-Null   # passwords are typed hidden and never appear here
trap { Write-Host "ERROR: $_" -ForegroundColor Red; Stop-Transcript | Out-Null; Read-Host 'Press Enter to close'; break }

if (-not (Test-Path $Keystore)) { throw "Keystore not found: $Keystore" }
Write-Host "Keystore: $Keystore"
$alias = Read-Host 'Key alias'
$storeSecure = Read-Host 'Keystore password' -AsSecureString
$keySecure = Read-Host 'Key password (press Enter if it is the same as the keystore password)' -AsSecureString
if ($keySecure.Length -eq 0) { $keySecure = $storeSecure }

try {
    $env:ANCHOR_KEYSTORE = $Keystore
    $env:ANCHOR_KEY_ALIAS = $alias
    $env:ANCHOR_STORE_PASSWORD = Get-Plain $storeSecure
    $env:ANCHOR_KEY_PASSWORD = Get-Plain $keySecure
    $env:ANCHOR_COMMERCE_ENABLED = 'false'

    # 1. Certificate check BEFORE building.
    $listing = & $keytool -list -v -keystore $Keystore -alias $alias -storepass:env ANCHOR_STORE_PASSWORD 2>&1
    if ($LASTEXITCODE -ne 0) { throw "keytool could not open the key (wrong password or alias?)." }
    $found = Get-Sha256 $listing
    if ($found -ne $Expected) {
        throw "STOP: this key's certificate ($found) is NOT the one on your phone ($Expected). Nothing was built. Do not uninstall the app; find the original key."
    }
    Write-Host "Certificate matches the installed Anchor." -ForegroundColor Green

    # 2. Build from a copy outside OneDrive (avoids file locks), exactly like the debug builds.
    robocopy $Project $Build /MIR /XD build .gradle .git dist build-logs node_modules blender /XF *.zip /NFL /NDL /NJH /NJS /NP | Out-Null
    Push-Location $Build
    try {
        & "$Build\gradlew.bat" -p $Build clean assembleRelease bundleRelease --console=plain
        if ($LASTEXITCODE -ne 0) { throw 'Gradle release build failed.' }
    } finally { Pop-Location }

    $apk = Get-ChildItem "$Build\app\build\outputs\apk\release\*.apk" | Where-Object { $_.Name -notmatch 'unsigned' } | Select-Object -First 1
    $aab = Get-ChildItem "$Build\app\build\outputs\bundle\release\*.aab" | Select-Object -First 1
    if (-not $apk) { throw 'No signed release APK was produced.' }

    # 3. Verify what was produced.
    $apkCert = Get-Sha256 (& $apksigner verify --print-certs $apk.FullName 2>&1)
    if ($apkCert -ne $Expected) { throw "STOP: APK certificate $apkCert does not match. Do not install it." }
    if ($aab) {
        $aabCert = Get-Sha256 (& $keytool -printcert -jarfile $aab.FullName 2>&1)
        if ($aabCert -ne $Expected) { throw "STOP: AAB certificate $aabCert does not match." }
    }

    # 4. Copy to dist.
    $dist = Join-Path $Project 'dist'
    New-Item -ItemType Directory -Force -Path $dist | Out-Null
    $version = (Select-String -Path "$Project\app\build.gradle" -Pattern "versionName '([^']+)'").Matches[0].Groups[1].Value
    $apkOut = Join-Path $dist "Anchor-v$version-release.apk"
    Copy-Item $apk.FullName $apkOut -Force
    Write-Host "APK: $apkOut  ($([math]::Round((Get-Item $apkOut).Length/1MB,1)) MB)" -ForegroundColor Green
    if ($aab) {
        $aabOut = Join-Path $dist "Anchor-v$version-release.aab"
        Copy-Item $aab.FullName $aabOut -Force
        Write-Host "AAB: $aabOut" -ForegroundColor Green
    }
    Write-Host "Both are signed with the same certificate as the app on your phone ($Expected)."
    Write-Host "Tell Claude it is done; it will test the upgrade on the emulator before you install it on the phone."
}
finally {
    Remove-Item Env:ANCHOR_STORE_PASSWORD, Env:ANCHOR_KEY_PASSWORD, Env:ANCHOR_KEY_ALIAS, Env:ANCHOR_KEYSTORE -ErrorAction SilentlyContinue
}
Stop-Transcript | Out-Null
Read-Host 'Finished. Press Enter to close'
