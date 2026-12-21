<# Builds a signed Android test APK with secure Vocabulary AI configured.
    PUBLIC Firebase keys only. The OpenAI/Gemini private API key is on Cloud Run, NOT this PC.
    Requires a previously deployed HTTPS Anchor vocabulary service.
#>
param(
    [string]$ApiUrl='',
    [string]$FirebaseApiKey='',
    [string]$FirebaseAppId='',
    [string]$FirebaseProjectId=''
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$settings=ConvertFrom-StringData (Get-Content -Raw (Join-Path $PSScriptRoot 'app/vocabulary-public.properties'))
if(!$ApiUrl){$ApiUrl=$settings.ANCHOR_API_URL}
if(!$FirebaseApiKey){$FirebaseApiKey=$settings.ANCHOR_FIREBASE_API_KEY}
if(!$FirebaseAppId){$FirebaseAppId=$settings.ANCHOR_FIREBASE_APP_ID}
if(!$FirebaseProjectId){$FirebaseProjectId=$settings.ANCHOR_FIREBASE_PROJECT}
if(!$ApiUrl.StartsWith('https://') -or !$FirebaseApiKey -or !$FirebaseAppId -or !$FirebaseProjectId){
    throw 'A deployed HTTPS server and all Firebase public configuration values are required.'
}
$env:ANCHOR_COMMERCE_ENABLED='false'
$env:ANCHOR_VOCAB_AI_ENABLED='true'
$env:ANCHOR_API_URL=$ApiUrl.TrimEnd('/')
$env:ANCHOR_FIREBASE_API_KEY=$FirebaseApiKey
$env:ANCHOR_FIREBASE_APP_ID=$FirebaseAppId
$env:ANCHOR_FIREBASE_PROJECT=$FirebaseProjectId
Write-Host 'Vocabulary AI enabled; no OpenAI or Gemini secret is embedded in Android.' -ForegroundColor Green
try{
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'BUILD_ANCHOR.ps1')
    if($LASTEXITCODE -ne 0){throw 'Android build failed; inspect the first Gradle or signing error.'}
}finally{
    foreach($key in @('ANCHOR_VOCAB_AI_ENABLED','ANCHOR_API_URL','ANCHOR_FIREBASE_API_KEY','ANCHOR_FIREBASE_APP_ID','ANCHOR_FIREBASE_PROJECT')){
        [Environment]::SetEnvironmentVariable($key,$null,'Process')
    }
}
