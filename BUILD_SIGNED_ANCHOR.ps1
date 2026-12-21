<#
Anchor local release signer for Windows PowerShell 5.1+
Keeps the private keystore on the owner's laptop; NEVER ships secrets.
Preserves com.anchor.focus application ID and produces dist\Anchor.apk.
IMPORTANT: A new key cannot update an existing differently signed installation.
#>
param(
    [string]$SigningKey = '',
    [string]$SigningAlias = '',
    [string]$PreviousReleaseApk = '',
    [string]$ExpectedCertificateSha256 = ''
)
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root
$env:ANDROID_HOME = if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
$env:PYTHONUTF8='1'
$env:PYTHONIOENCODING='utf-8'

# Prefer the SAME existing local keystore over creating a new signing identity.
if ([string]::IsNullOrWhiteSpace($SigningKey)) {
    $keys = @(
        (Join-Path $HOME 'AnchorKeys\anchor-release.jks'),
        (Join-Path $HOME 'AnchorKeys\anchor-upload.jks')
    )
    foreach ($candidate in $keys) {if(Test-Path -LiteralPath $candidate){$SigningKey=$candidate;break}}
}
if ([string]::IsNullOrWhiteSpace($SigningKey) -or !(Test-Path -LiteralPath $SigningKey)) {
    throw 'Your ORIGINAL release keystore was not found under $HOME\AnchorKeys. For an UPDATE, supply -SigningKey with your existing .jks path. Never generate a replacement key for an installed release.'
}
if ([string]::IsNullOrWhiteSpace($SigningAlias)) {
    $suggested=if((Split-Path $SigningKey -Leaf) -eq 'anchor-upload.jks'){'anchor-upload'}else{'anchor-release'}
    $entered=Read-Host "Signing key alias [$suggested]"
    $SigningAlias=if([string]::IsNullOrWhiteSpace($entered)){$suggested}else{$entered}
}

# Optional but strongly recommended: block distribution if the certificate differs from a previous RELEASE APK.
function CertDigest([string]$path,[string]$signer) {
    $output = & $signer verify --print-certs $path 2>&1
    if($LASTEXITCODE -ne 0){throw "Could not verify APK certificate: $path"}
    $line=@($output | Where-Object {$_ -match 'certificate SHA-256 digest\s*:\s*([0-9a-fA-F:]+)'}) | Select-Object -First 1
    if(!$line){throw "APK signer did not return a certificate digest: $path"}
    return ([regex]::Match([string]$line,'certificate SHA-256 digest\s*:\s*([0-9a-fA-F:]+)').Groups[1].Value -replace ':','').ToLowerInvariant()
}
$apksigner=Get-ChildItem -LiteralPath (Join-Path $env:ANDROID_HOME 'build-tools') -Recurse -Filter apksigner.bat -File -ErrorAction SilentlyContinue |
    Sort-Object FullName -Descending | Select-Object -First 1
if(!$apksigner){throw 'Android apksigner.bat missing. Install Android SDK Build Tools in Android Studio.'}

$existingDigest=''
if($PreviousReleaseApk){
    if(!(Test-Path -LiteralPath $PreviousReleaseApk)){throw "Previous release APK missing: $PreviousReleaseApk"}
    $oldApkPath=(Resolve-Path -LiteralPath $PreviousReleaseApk).Path
    $existingDigest=CertDigest $oldApkPath $apksigner.FullName
}
if($ExpectedCertificateSha256){
    $expected=($ExpectedCertificateSha256 -replace '[:\s]','').ToLowerInvariant()
    if($expected -notmatch '^[0-9a-f]{64}$'){throw 'Invalid -ExpectedCertificateSha256; expected exactly 64 hex characters'}
    if($existingDigest -and $existingDigest -ne $expected){throw 'Previous release signer does not match the expected fingerprint'}
    $existingDigest=$expected
}
if(!$existingDigest){
    Write-Warning 'No prior release fingerprint supplied. Signature verification WILL NOT establish compatibility with an already installed version. If distributing an update, pass -PreviousReleaseApk or -ExpectedCertificateSha256.'
}

$secureStore=Read-Host 'Keystore password (input hidden)' -AsSecureString
$secureKey=Read-Host 'Key password (input hidden; often the same as keystore)' -AsSecureString
function Reveal([Security.SecureString]$secure){
    $ptr=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try{return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)}
    finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)}
}
$env:ANCHOR_KEYSTORE=(Resolve-Path -LiteralPath $SigningKey).Path
$env:ANCHOR_KEY_ALIAS=$SigningAlias
$env:ANCHOR_STORE_PASSWORD=Reveal $secureStore
$env:ANCHOR_KEY_PASSWORD=Reveal $secureKey
try {
    & (Join-Path $root 'scripts\build.ps1') -Mode ReleaseApk
    if($LASTEXITCODE -ne 0){throw 'Android release build failed; inspect build-logs.'}
    $apk=Join-Path $root 'app\build\outputs\apk\release\app-release.apk'
    if(!(Test-Path -LiteralPath $apk)){throw 'Release APK is missing'}
    & $apksigner.FullName verify --verbose $apk
    if($LASTEXITCODE -ne 0){throw 'APK signature failed verification'}
    if(!(Test-Path -LiteralPath (Join-Path $root 'app\build\outputs\mapping\release\mapping.txt'))){throw 'R8 obfuscation mapping missing; release not safe to distribute'}
    $actualDigest=CertDigest $apk $apksigner.FullName
    if($existingDigest -and $actualDigest -ne $existingDigest){throw 'CERTIFICATE MISMATCH: the new APK cannot update the previous signed release. Refusing distribution.'}
    $dist=Join-Path $root 'dist';New-Item -ItemType Directory -Path $dist -Force | Out-Null
    $out=Join-Path $dist 'Anchor.apk';Copy-Item -LiteralPath $apk -Destination $out -Force
    $sha=(Get-FileHash -LiteralPath $out -Algorithm SHA256).Hash.ToLowerInvariant()
    ("$sha  Anchor.apk") | Set-Content (Join-Path $dist 'SHA256SUMS.txt') -Encoding ascii
    ("APP ID: com.anchor.focus`r`nCERT SHA256: $actualDigest`r`nAPK SHA256: $sha") | Set-Content (Join-Path $dist 'VERIFIED_BUILD.txt') -Encoding ascii
    Write-Host "\nSIGNED, R8-SHRUNK APK VERIFIED: $out" -ForegroundColor Green
    Write-Host "Signing certificate SHA256: $actualDigest" -ForegroundColor Cyan
    Write-Host 'Only send dist\Anchor.apk (NOT source or keystore). First test the alarm on a real device.' -ForegroundColor Yellow
    Start-Process explorer.exe -ArgumentList $dist
} finally {
    foreach($var in @('ANCHOR_KEYSTORE','ANCHOR_KEY_ALIAS','ANCHOR_STORE_PASSWORD','ANCHOR_KEY_PASSWORD')){
        [Environment]::SetEnvironmentVariable($var,$null,'Process')
    }
}
