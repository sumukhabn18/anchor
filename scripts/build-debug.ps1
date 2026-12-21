$ErrorActionPreference='Stop'
& (Join-Path $PSScriptRoot 'build.ps1') -Mode Debug
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$src=Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'
if (!(Test-Path $src)) {throw 'Debug build did not create an APK.'}
$dest=Join-Path $root 'dist'
New-Item -ItemType Directory -Force $dest|Out-Null
Copy-Item $src (Join-Path $dest 'Anchor-Studio-18-TEST-ONLY.apk') -Force
Write-Host ('Debug test APK: '+(Join-Path $dest 'Anchor-Studio-18-TEST-ONLY.apk')) -ForegroundColor Green
