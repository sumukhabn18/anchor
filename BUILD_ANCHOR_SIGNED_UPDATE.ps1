<#
Creates a signed update with the user's existing local signing key, without
copying the keystore or ever logging passwords. Must be run on the user's PC.
The expected certificate fingerprint matches the signed prior Anchor supplied
by the user in the conversation; DO NOT replace this value with a new key.
#>
param([string]$PreviousReleaseApk='')
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:PYTHONUTF8='1'
$env:PYTHONIOENCODING='utf-8'
$env:ANDROID_HOME=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
if(!(Test-Path '.\scripts\test-final-release.ps1')){throw 'Extract the complete Anchor project first.'}
if(!(Test-Path '.\BUILD_SIGNED_ANCHOR.ps1')){throw 'Signing workflow missing from this folder.'}
Write-Host 'Running Java, XML, alarm, and motion checks...' -ForegroundColor Cyan
& python -X utf8 .\scripts\test-aurora-alarm-contract.py
if($LASTEXITCODE -ne 0){throw 'Alarm and animation checks did not pass.'}
& powershell -NoProfile -ExecutionPolicy Bypass -File '.\scripts\test-final-release.ps1'
if($LASTEXITCODE -ne 0){throw 'Local feature tests did not pass.'}
& powershell -NoProfile -ExecutionPolicy Bypass -File '.\scripts\test-realms.ps1'
if($LASTEXITCODE -ne 0){throw 'Realm progression and animated 3D tests did not pass.'}
$expected='E949A8ADF8C70D2CAA34561492DAAD838DDBF2D8B91ED93E65834B419A80EA82'
$parameters=@('-NoProfile','-ExecutionPolicy','Bypass','-File','.\BUILD_SIGNED_ANCHOR.ps1',
    '-SigningAlias','anchor-release','-ExpectedCertificateSha256',$expected)
if($PreviousReleaseApk){$parameters+=@('-PreviousReleaseApk',$PreviousReleaseApk)}
Write-Host 'Now building with the original Anchor keystore. Enter passwords only at the hidden prompts.' -ForegroundColor Yellow
& powershell @parameters
if($LASTEXITCODE -ne 0){throw 'Release signing failed. See messages above.'}
if(!(Test-Path '.\dist\Anchor.apk')){throw 'Signed Anchor.apk not found.'}
Write-Host 'SIGNED UPDATE READY: ' (Resolve-Path '.\dist\Anchor.apk').Path -ForegroundColor Green
