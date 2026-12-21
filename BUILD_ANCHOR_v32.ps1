<# Builds the full Android source using the owner's original Anchor release keystore.
   Does not copy/store/sign with any key unless the owner enters the hidden prompts.
#>
param([string]$PreviousReleaseApk='')
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
Set-Location $PSScriptRoot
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
Write-Host "Anchor v32 / Java: $env:JAVA_HOME" -ForegroundColor Cyan
& python -X utf8 '.\tools\verify_anchor_v32.py'
if($LASTEXITCODE -ne 0){throw 'Anchor v32 checks failed.'}
& java '.\tools\JavaSyntaxCheck.java' 'app/src/main/java'
if($LASTEXITCODE -ne 0){throw 'Java syntax checks failed.'}
$dir=Join-Path $PSScriptRoot 'build\v32-test-classes'
New-Item -ItemType Directory -Path $dir -Force | Out-Null
$files=@(
  'app\src\main\java\com\anchor\focus\FocusGuardPolicy.java',
  'app\src\main\java\com\anchor\focus\MindfulRules.java',
  'app\src\main\java\com\anchor\focus\PomodoroPlan.java',
  'app\src\main\java\com\anchor\focus\SoundscapeSynth.java',
  'tests\MindfulRulesTest.java','tests\PomodoroPlanTest.java','tests\SoundscapeSynthTest.java'
)
& javac -encoding UTF-8 -d $dir @files
if($LASTEXITCODE -ne 0){throw 'New Focus/Pomodoro/Sound tests failed to compile.'}
foreach($test in @('MindfulRulesTest','PomodoroPlanTest','SoundscapeSynthTest')){
    & java -cp $dir "com.anchor.focus.$test"
    if($LASTEXITCODE -ne 0){throw "$test failed."}
}
# Existing release test suite and signed APK build.
$signing=@('-NoProfile','-ExecutionPolicy','Bypass','-File','BUILD_ANCHOR_SIGNED_UPDATE.ps1')
if($PreviousReleaseApk){$signing+=@('-PreviousReleaseApk',$PreviousReleaseApk)}
& powershell @signing
if($LASTEXITCODE -ne 0){throw 'Android build or signing failed. Read FIRST Gradle error.'}
$apk=Join-Path $PSScriptRoot 'dist\Anchor.apk'
if(!(Test-Path $apk)){throw 'Signed APK missing.'}
$size=[math]::Round((Get-Item $apk).Length/1MB,2)
Write-Host "SIGNED ANCHOR v32: $apk ($size MiB)" -ForegroundColor Green
Write-Host 'Test app-blocking, UPI payments, Mindful Pause, Pomodoro and sound playback on a real phone before sharing.' -ForegroundColor Yellow
