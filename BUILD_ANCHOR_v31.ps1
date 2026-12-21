<# Anchor v31 local build / signing entrypoint.
   This file is INCLUDED IN THE SOURCE ZIP. A separate Desktop helper is not needed.
   Never upload your keystore or type passwords into the ChatGPT conversation.
#>
param([string]$PreviousReleaseApk='')
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
Set-Location $PSScriptRoot
$env:PYTHONUTF8='1'
$env:PYTHONIOENCODING='utf-8'
$env:ANDROID_HOME=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}

# Avoid a stale JAVA_HOME after automatic JDK updates.
$candidates=@()
if($env:JAVA_HOME){$candidates+=@($env:JAVA_HOME)}
foreach($parent in @('C:\Program Files\Eclipse Adoptium','C:\Program Files\Java')){
    $candidates+=@(Get-ChildItem $parent -Directory -ErrorAction SilentlyContinue | Where-Object {
        $_.Name -match '^jdk-17(?:[.\-]|$)'
    } | Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)
}
$candidates+=@('C:\Program Files\Android\Android Studio\jbr')
$jdk=@($candidates|Where-Object {$_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\java.exe'))}|Select-Object -First 1)
if($jdk.Count -eq 0){throw 'JDK not found. Install Temurin JDK 17, or update the Java path in this script.'}
$env:JAVA_HOME=$jdk[0]
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
Write-Host "Anchor v31 / Java: $env:JAVA_HOME" -ForegroundColor Cyan
& java -version
if($LASTEXITCODE -ne 0){throw 'Java executable failed.'}
if(!(Get-Command python -ErrorAction SilentlyContinue)){throw 'Python 3 is required for local source checks.'}
& python -X utf8 '.\tools\verify_anchor_v31.py'
if($LASTEXITCODE -ne 0){throw 'v31 regression checks failed. Do not distribute.'}
& java '.\tools\JavaSyntaxCheck.java' 'app/src/main/java'
if($LASTEXITCODE -ne 0){throw 'Java syntax check failed. Do not distribute.'}

$signing=@('-NoProfile','-ExecutionPolicy','Bypass','-File','BUILD_ANCHOR_SIGNED_UPDATE.ps1')
if($PreviousReleaseApk){$signing+=@('-PreviousReleaseApk',$PreviousReleaseApk)}
& powershell @signing
if($LASTEXITCODE -ne 0){throw 'Signing or Android build failed. Inspect the earlier error in the terminal.'}
$apk=Join-Path $PSScriptRoot 'dist\Anchor.apk'
if(!(Test-Path -LiteralPath $apk)){throw 'Release APK missing; do not distribute.'}
$size=[math]::Round((Get-Item -LiteralPath $apk).Length/1MB,2)
Write-Host "SIGNED ANCHOR v31: $apk ($size MiB)" -ForegroundColor Green
Write-Host 'Before sharing: test Focus with app closed/widget, alarm confirmation, and UPI payments.' -ForegroundColor Yellow
