param(
    [ValidateSet('Debug','ReleaseApk','PlayBundle')]
    [string]$Mode = 'Debug'
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root

Write-Host "ANCHOR | $Mode | source: $root" -ForegroundColor Cyan
if ($root -match 'OneDrive') { Write-Warning 'Move the extracted project to C:\Projects\Anchor before building to avoid OneDrive file locks.' }

# The project deliberately keeps keystores and passwords OUT of the archive.
if ($Mode -ne 'Debug') {
    foreach ($name in @('ANCHOR_KEYSTORE','ANCHOR_STORE_PASSWORD','ANCHOR_KEY_ALIAS','ANCHOR_KEY_PASSWORD')) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
            throw "Missing $name. See docs/RELEASE_SIGNING.md. Never share your keystore or credentials."
        }
    }
    if (!(Test-Path $env:ANCHOR_KEYSTORE)) { throw "Release keystore path does not exist." }
}

# Android SDK 36 is required for Play updates as of August 2026.
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (!(Test-Path $sdk)) { throw "Android SDK not installed at $sdk. Install Android Studio first." }
$env:ANDROID_HOME = $sdk
if (!(Test-Path (Join-Path $sdk 'platforms\android-36\android.jar'))) {
    Write-Warning 'Android SDK Platform 36 is not installed.'
    $manager = Get-ChildItem -Path (Join-Path $sdk 'cmdline-tools') -Recurse -Filter sdkmanager.bat -File -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notmatch 'legacy' } | Select-Object -First 1
    if ($manager) {
        & $manager.FullName "--sdk_root=$sdk" 'platforms;android-36' 'build-tools;35.0.0'
        if ($LASTEXITCODE -ne 0) { throw 'Android SDK installation failed. Use Android Studio > SDK Manager.' }
    } else {
        throw 'Install Android SDK Platform 36 via Android Studio > SDK Manager, then rerun.'
    }
}

# Bundled source is independent of previous Anchor ZIPs. The first run bootstraps
# the checksum-verified official Gradle distribution, then builds directly.
$version = '8.11.1'
$gradleHome = Join-Path $env:LOCALAPPDATA "Gradle\gradle-$version"
$gradleBat = Join-Path $gradleHome 'bin\gradle.bat'
if (!(Test-Path $gradleBat)) {
    $base = Join-Path $env:LOCALAPPDATA 'Gradle'
    New-Item -ItemType Directory -Path $base -Force | Out-Null
    $zip = Join-Path $env:TEMP "gradle-$version-bin.zip"
    Write-Host "Downloading official Gradle $version from services.gradle.org..."
    Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-$version-bin.zip" -OutFile $zip
    $actual = (Get-FileHash $zip -Algorithm SHA256).Hash.ToLowerInvariant()
    $expected = 'f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6'
    if ($actual -ne $expected) { Remove-Item $zip -Force; throw 'Gradle SHA-256 checksum mismatch. Download rejected.' }
    Expand-Archive -Path $zip -DestinationPath $base -Force
}
if (!(Test-Path $gradleBat)) { throw 'Gradle installation not found after setup.' }

# Build DIRECTLY with the verified Gradle installation. Do not run the Gradle wrapper task.
# This avoids the repeated wrapper-generation failure reported on Windows.
$task = switch ($Mode) { 'Debug' {'assembleDebug'} 'ReleaseApk' {'assembleRelease'} 'PlayBundle' {'bundleRelease'} }
Write-Host "Running Gradle $task with $version..." -ForegroundColor Cyan
$logdir=Join-Path $root 'build-logs'
New-Item -ItemType Directory -Path $logdir -Force | Out-Null
$log=Join-Path $logdir ("anchor-"+$Mode.ToLowerInvariant()+".log")
# cmd.exe captures SDK warnings without PowerShell 5.1 treating stderr as a terminating error.
$cmd = 'call "' + $gradleBat + '" ' + $task + ' --console=plain --no-daemon > "' + $log + '" 2>&1'
& $env:ComSpec /d /c $cmd
$exitCode=$LASTEXITCODE
Get-Content -LiteralPath $log -Tail 75
if ($exitCode -ne 0) {
    Write-Host 'FIRST RELEVANT GRADLE ERRORS:' -ForegroundColor Red
    Select-String -LiteralPath $log -Pattern 'error:','FAILURE:','What went wrong','Caused by:','FAILED','Could not resolve' -Context 1,3 |
       Select-Object -First 12
    throw "Gradle $task failed with exit code $exitCode. Share $log."
}

$path = switch ($Mode) {
    'Debug' {'.\app\build\outputs\apk\debug\app-debug.apk'}
    'ReleaseApk' {'.\app\build\outputs\apk\release\app-release.apk'}
    'PlayBundle' {'.\app\build\outputs\bundle\release\app-release.aab'}
}
if (!(Test-Path $path)) { throw "Gradle completed but $path is missing; inspect the build outputs." }
Write-Host "SUCCESS: $((Resolve-Path $path).Path)" -ForegroundColor Green
