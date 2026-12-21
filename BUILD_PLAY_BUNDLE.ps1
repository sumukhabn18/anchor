<# Commercial AAB. Public config only; original upload key stays on your computer. #>
param([string]$SigningKey=(Join-Path $HOME 'AnchorKeys\anchor-release.jks'),[string]$SigningAlias='anchor-release')
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!(Test-Path '.\commerce.local.ps1')){throw 'Complete commerce.local.ps1 from commerce.example.ps1 after deploying the backend. See docs/COMMERCIAL_SETUP.md.'}
. '.\commerce.local.ps1'
if($env:ANCHOR_COMMERCE_ENABLED -ne 'true'){throw 'Commercial configuration is not enabled.'}
foreach($name in @('ANCHOR_API_URL','ANCHOR_FIREBASE_API_KEY','ANCHOR_FIREBASE_APP_ID','ANCHOR_FIREBASE_PROJECT','ANCHOR_ENTITLEMENT_PUBLIC_KEY')){if([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))){throw "Missing public config: $name"}}
if(!(Test-Path -LiteralPath $SigningKey)){throw 'Original upload keystore not found. Never generate a replacement app signing key for installed copies.'}
$jdks=@($env:JAVA_HOME)+@(Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue | Where-Object {$_.Name -match '^jdk-17[.-]'} | Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)+@('C:\Program Files\Android\Android Studio\jbr')
$jdk=$jdks | Where-Object {$_ -and (Test-Path (Join-Path $_ 'bin\jarsigner.exe'))} | Select-Object -First 1
if(!$jdk){throw 'JDK not found.'}
$env:JAVA_HOME=$jdk;$env:PATH="$jdk\bin;$env:PATH"
$env:ANDROID_HOME=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
function Reveal([Security.SecureString]$value){$p=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($value);try{[Runtime.InteropServices.Marshal]::PtrToStringBSTR($p)}finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p)}}
$env:ANCHOR_KEYSTORE=(Resolve-Path -LiteralPath $SigningKey).Path
$env:ANCHOR_KEY_ALIAS=$SigningAlias
$env:ANCHOR_STORE_PASSWORD=Reveal (Read-Host 'Upload keystore password (hidden)' -AsSecureString)
$env:ANCHOR_KEY_PASSWORD=Reveal (Read-Host 'Upload private-key password (hidden)' -AsSecureString)
try{
    & (Join-Path $PSScriptRoot 'scripts\build.ps1') -Mode PlayBundle
    if($LASTEXITCODE -ne 0){throw 'AAB build failed.'}
    $bundle=Join-Path $PSScriptRoot 'app\build\outputs\bundle\release\app-release.aab'
    & (Join-Path $jdk 'bin\jarsigner.exe') -verify $bundle
    if($LASTEXITCODE -ne 0){throw 'Bundle signature verification failed.'}
    # jarsigner can return zero for unsigned archives; require an actual signer certificate as well.
    $cert=& (Join-Path $jdk 'bin\keytool.exe') -printcert -jarfile $bundle
    if($LASTEXITCODE -ne 0 -or !($cert -match 'SHA256:')){throw 'No signer certificate found on bundle.'}
    $dist=Join-Path $PSScriptRoot 'dist';New-Item -ItemType Directory -Force $dist|Out-Null
    Copy-Item -LiteralPath $bundle -Destination (Join-Path $dist 'Anchor.aab') -Force
    $cert | Set-Content (Join-Path $dist 'AAB_SIGNER.txt') -Encoding utf8
    Get-FileHash (Join-Path $dist 'Anchor.aab') -Algorithm SHA256
    Write-Host "SIGNED BUNDLE: $dist\Anchor.aab. Verify upload certificate, 16 KB native alignment, billing and Play policies before production." -ForegroundColor Green
    Start-Process explorer.exe -ArgumentList $dist
}finally{foreach($n in @('ANCHOR_KEYSTORE','ANCHOR_KEY_ALIAS','ANCHOR_STORE_PASSWORD','ANCHOR_KEY_PASSWORD')){[Environment]::SetEnvironmentVariable($n,$null,'Process')}}
