$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
& (Join-Path $PSScriptRoot 'test-anchor18.ps1')
if($LASTEXITCODE -ne 0){throw 'Existing functionality test failed'}
New-Item -ItemType Directory -Force 'build\challenge-tests' | Out-Null
javac -encoding UTF-8 -d 'build\challenge-tests' 'app\src\main\java\com\anchor\focus\WakeChallengeDeck.java' 'app\src\main\java\com\anchor\focus\AlarmChallengeRules.java' 'tests\WakeChallengeDeckTest.java'
if($LASTEXITCODE -ne 0){throw 'Challenge generator test compiler failed'}
java -cp 'build\challenge-tests' com.anchor.focus.WakeChallengeDeckTest
if($LASTEXITCODE -ne 0){throw 'Challenge generator assertions failed'}
Write-Host 'All available JVM source tests passed. Phone testing is still required.' -ForegroundColor Green
