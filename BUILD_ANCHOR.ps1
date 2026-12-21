<# Builds the full Android source using the owner's original Anchor release keystore.
   Does not copy/store/sign with any key unless the owner enters the hidden prompts.
#>
param([string]$PreviousReleaseApk='')
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
Set-Location $PSScriptRoot
# Local test build: no accidental paid feature gates. Use BUILD_PLAY_BUNDLE.ps1 for commerce.
$env:ANCHOR_COMMERCE_ENABLED='false'
if($env:ANCHOR_VOCAB_AI_ENABLED -eq 'false'){Write-Warning 'AI vocabulary disabled for this build.'}
$env:PYTHONUTF8='1'
$env:PYTHONIOENCODING='utf-8'
$env:ANDROID_HOME=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{Join-Path $env:LOCALAPPDATA 'Android\Sdk'}
$candidates=@()
if($env:JAVA_HOME){$candidates+=@($env:JAVA_HOME)}
foreach($parent in @('C:\Program Files\Eclipse Adoptium','C:\Program Files\Java')){
    $candidates+=@(Get-ChildItem $parent -Directory -ErrorAction SilentlyContinue |
        Where-Object {$_.Name -match '^jdk-17(?:[.\-]|$)'} |
        Sort-Object Name -Descending | Select-Object -ExpandProperty FullName)
}
$candidates+=@('C:\Program Files\Android\Android Studio\jbr')
$jdk=@($candidates | Where-Object {$_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\java.exe'))} | Select-Object -First 1)
if($jdk.Count -eq 0){throw 'JDK not found; install Temurin JDK 17.'}
$env:JAVA_HOME=$jdk[0]
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
if(!(Get-Command python -ErrorAction SilentlyContinue)){throw 'Python 3 required for validation.'}
Write-Host "Anchor v46 / Java: $env:JAVA_HOME" -ForegroundColor Cyan
& python -X utf8 '.\tools\verify_anchor_v45.py'
if($LASTEXITCODE -ne 0){throw 'Previous notes validation failed.'}
& python -X utf8 '.\tools\verify_anchor_v46.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v46 vocabulary AI validation failed.'}
& python -X utf8 '.\tools\verify_anchor_v32.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v32 checks failed.'}
& python -X utf8 '.\tools\verify_world_assets.py'
if($LASTEXITCODE -ne 0){throw 'World asset validation failed.'}
& python -X utf8 '.\tools\verify_anchor_v35.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v35 source checks failed.'}
& python -X utf8 '.\tools\verify_anchor_v36.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v36 baked lighting checks failed.'}
& python -X utf8 '.\tools\verify_anchor_v37.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v37 spoiler and geometry checks failed.'}
& python -X utf8 '.\tools\verify_anchor_v38.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v38 13-world and graph integration checks failed.'}
& python -X utf8 '.\tools\verify_anchor_v42.py'
if($LASTEXITCODE -ne 0){throw 'v42 unique world validation failed.'}
# Pure Java regression suite: formatting, campaign economy and old 12-world save migration.
$verifyDir=Join-Path $PSScriptRoot 'build\v38-test-classes'
New-Item -ItemType Directory -Path $verifyDir -Force | Out-Null
& javac -encoding UTF-8 -d $verifyDir '.\app\src\main\java\com\anchor\focus\DurationLabel.java' '.\app\src\main\java\com\anchor\focus\RealmCatalog.java' '.\tests\DurationLabelTest.java' '.\tests\RealmCampaignTest.java'
if($LASTEXITCODE -ne 0){throw 'v38 chart and economy tests failed to compile.'}
& java -cp $verifyDir 'com.anchor.focus.DurationLabelTest'
if($LASTEXITCODE -ne 0){throw 'v38 chart formatting failed.'}
& java -cp $verifyDir 'com.anchor.focus.RealmCampaignTest'
if($LASTEXITCODE -ne 0){throw 'v38 campaign economy failed.'}
$stubDir=Join-Path $PSScriptRoot 'build\v38-migration-tests'
New-Item -ItemType Directory -Path $stubDir -Force | Out-Null
& javac -encoding UTF-8 -d $stubDir '.\tests\jvm-stubs\android\content\SharedPreferences.java' '.\tests\jvm-stubs\android\content\Context.java' '.\tests\jvm-stubs\android\util\Log.java' '.\app\src\main\java\com\anchor\focus\DataGuard.java' '.\tests\jvm-stubs\com\anchor\focus\TaskStore.java' '.\app\src\main\java\com\anchor\focus\WorldCatalog.java' '.\app\src\main\java\com\anchor\focus\RealmCatalog.java' '.\app\src\main\java\com\anchor\focus\RealmGameStore.java' '.\app\src\main\java\com\anchor\focus\RealmDecorStore.java' '.\tests\RealmStoreMigrationTest.java'
if($LASTEXITCODE -ne 0){throw 'v38 save migration tests failed to compile.'}
& java -cp $stubDir 'com.anchor.focus.RealmStoreMigrationTest'
if($LASTEXITCODE -ne 0){throw 'Existing 12-realm save migration failed.'}
& java '.\tools\JavaSyntaxCheck.java' 'app/src/main/java'
if($LASTEXITCODE -ne 0){throw 'Java syntax checks failed.'}
$dir=Join-Path $PSScriptRoot 'build\v32-test-classes'
New-Item -ItemType Directory -Path $dir -Force | Out-Null
$files=@(
  'app\src\main\java\com\anchor\focus\FocusGuardPolicy.java',
  'app\src\main\java\com\anchor\focus\MindfulRules.java',
  'app\src\main\java\com\anchor\focus\PomodoroPlan.java',
  'app\src\main\java\com\anchor\focus\NoiseEngine.java',
  'tests\MindfulRulesTest.java','tests\PomodoroPlanTest.java','tests\NoiseEngineTest.java',
  'app\src\main\java\com\anchor\focus\RealmCatalog.java','app\src\main\java\com\anchor\focus\RealmProgress.java',
  'app\src\main\java\com\anchor\focus\SoundMixRules.java','tests\AnchorV35RulesTest.java','tests\FocusGuardPolicyTest.java','app\src\main\java\com\anchor\focus\RealmAtmosphere.java','tests\RealmAtmosphereTest.java'
)
& javac -encoding UTF-8 -d $dir @files
if($LASTEXITCODE -ne 0){throw 'New Focus/Pomodoro/Sound tests failed to compile.'}
foreach($test in @('MindfulRulesTest','PomodoroPlanTest','NoiseEngineTest','RealmAtmosphereTest','AnchorV35RulesTest','FocusGuardPolicyTest')){
    & java -cp $dir "com.anchor.focus.$test"
    if($LASTEXITCODE -ne 0){throw "$test failed."}
}
# Exact calendar clipping and visit-based mindful countdown rules.
& python -X utf8 '.\tools\verify_anchor_v39.py'
if($LASTEXITCODE -ne 0){throw 'v39 analytics and guard source checks failed.'}
& javac -encoding UTF-8 -d $dir '.\app\src\main\java\com\anchor\focus\UsageTimeline.java' '.\app\src\main\java\com\anchor\focus\MindfulGate.java' '.\tests\UsageTimelineTest.java' '.\tests\MindfulGateTest.java'
if($LASTEXITCODE -ne 0){throw 'v39 regression tests failed to compile.'}
foreach($test in @('UsageTimelineTest','MindfulGateTest')){
    & java -cp $dir "com.anchor.focus.$test"
    if($LASTEXITCODE -ne 0){throw "$test failed."}
}
# v41 motivational copy and cryptographic proof tests (no account or network required).
& javac -encoding UTF-8 -d $dir '.\app\src\main\java\com\anchor\focus\HomeLines.java' '.\app\src\main\java\com\anchor\focus\EntitlementProof.java' '.\tests\HomeCommerceTest.java'
if($LASTEXITCODE -ne 0){throw 'v41 tests failed to compile.'}
& java -cp $dir 'com.anchor.focus.HomeCommerceTest'
if($LASTEXITCODE -ne 0){throw 'v41 Home and entitlement proof checks failed.'}
# Existing release test suite and signed APK build.
$signing=@('-NoProfile','-ExecutionPolicy','Bypass','-File','BUILD_ANCHOR_SIGNED_UPDATE.ps1')
if($PreviousReleaseApk){$signing+=@('-PreviousReleaseApk',$PreviousReleaseApk)}
& powershell @signing
if($LASTEXITCODE -ne 0){throw 'Android build or signing failed. Read FIRST Gradle error.'}
$apk=Join-Path $PSScriptRoot 'dist\Anchor.apk'
if(!(Test-Path $apk)){throw 'Signed APK missing.'}
$size=[math]::Round((Get-Item $apk).Length/1MB,2)
Write-Host "SIGNED ANCHOR v46: $apk ($size MiB)" -ForegroundColor Green
Write-Host 'Test app-blocking, UPI payments, Mindful Pause, Pomodoro and sound playback on a real phone before sharing.' -ForegroundColor Yellow
