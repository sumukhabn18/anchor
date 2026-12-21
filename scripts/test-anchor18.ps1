$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$env:PYTHONUTF8='1'
Write-Host 'ANCHOR | SOURCE VERIFICATION' -ForegroundColor Cyan
& (Join-Path $PSScriptRoot 'test-release-core.ps1')
if ($LASTEXITCODE -ne 0) {throw 'Legacy core tests failed'}
$alarmDir='build\alarm-check'
New-Item -ItemType Directory -Path $alarmDir -Force | Out-Null
javac -d $alarmDir 'app\src\main\java\com\anchor\focus\AlarmTimeMath.java' 'app\src\main\java\com\anchor\focus\AlarmChallengeRules.java' 'tests\AlarmRulesTest.java'
if($LASTEXITCODE -ne 0){throw 'Alarm rules test did not compile'}
java -cp $alarmDir com.anchor.focus.AlarmRulesTest
if($LASTEXITCODE -ne 0){throw 'Alarm rules tests failed'}
python '.\tools\verify_anchor_final.py' 
if ($LASTEXITCODE -ne 0) {throw 'Anchor feature-contract audit failed'}
Write-Host 'Source tests passed. Android Gradle compilation and real-device tests are still required.' -ForegroundColor Green
