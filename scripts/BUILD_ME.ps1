# Run from the extracted Anchor project folder in Windows PowerShell.
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root
$env:ANDROID_HOME=Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$env:PYTHONUTF8='1'
$env:PYTHONIOENCODING='utf-8'
Write-Host 'ANCHOR | TEST THEN BUILD' -ForegroundColor Cyan
& '.\scripts\test-anchor18.ps1'
if(!$?){throw 'Source verification failed.'}
& '.\scripts\build-debug.ps1'
if(!$?){throw 'Gradle build failed. Look in build-logs.'}
$apk=Join-Path $root 'dist\Anchor-debug-TEST-ONLY.apk'
if(!(Test-Path $apk)){throw 'Expected APK does not exist.'}
Write-Host "APK READY: $apk" -ForegroundColor Green
Start-Process explorer.exe -ArgumentList (Split-Path $apk -Parent)
