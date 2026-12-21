$ErrorActionPreference = 'Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root
$apk='app\build\outputs\apk\release\app-release.apk'
if (!(Test-Path $apk)){throw 'Signed RELEASE APK missing. Run scripts/build-release-apk.ps1 first.'}
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
$tool=Get-ChildItem (Join-Path $sdk 'build-tools') -Filter 'apksigner.bat' -Recurse -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if(!$tool){throw 'Android apksigner.bat not found (install SDK Build Tools).'}
& $tool.FullName verify --verbose --print-certs $apk
if($LASTEXITCODE -ne 0){throw 'APK signature verification failed. Do not distribute.'}
# The release APK is signed. Confirm that R8 mapping exists (minification is configured in release).
if (!(Test-Path 'app\build\outputs\mapping\release\mapping.txt')) {
    throw 'R8 release mapping missing: this may be an unminified build. Do not distribute.'
}
$hash=(Get-FileHash $apk -Algorithm SHA256).Hash
$size=(Get-Item $apk).Length
$dest=Join-Path $root 'dist';New-Item -ItemType Directory -Force $dest|Out-Null
Copy-Item $apk (Join-Path $dest 'Anchor.apk') -Force
($hash.ToLowerInvariant() + "  Anchor.apk") | Set-Content (Join-Path $dest 'SHA256SUMS.txt') -Encoding ascii
Write-Host "Signed APK verified. Bytes: $size" -ForegroundColor Green
Write-Host "SHA256: $hash" -ForegroundColor Green
Write-Host "Output: $dest\Anchor.apk" -ForegroundColor Green
Write-Warning 'Still test on physical devices. APK signatures and R8 do not stop all reverse engineering.'
