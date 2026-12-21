$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dir='build\release-core-test'
New-Item -ItemType Directory -Force $dir|Out-Null
javac -d $dir 'app\src\main\java\com\anchor\focus\TimerMath.java' 'tests\TimerMathTest.java'
if($LASTEXITCODE -ne 0){throw 'Timer test compilation failed'}
java -cp $dir com.anchor.focus.TimerMathTest
if($LASTEXITCODE -ne 0){throw 'Timer tests failed'}
& (Join-Path $PSScriptRoot 'test-core.ps1')
if($LASTEXITCODE -ne 0){throw 'Core test failed'}
& (Join-Path $PSScriptRoot 'test-final-world.ps1')
if($LASTEXITCODE -ne 0){throw 'World test failed'}
python tools\verify_project_v10.py
if($LASTEXITCODE -ne 0){throw 'Project verification failed'}
Write-Host 'Local release checks passed (Android build and phone tests still needed).' -ForegroundColor Green
