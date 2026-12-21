$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
New-Item -ItemType Directory -Force 'build\world-final-test' | Out-Null
$java=@('app\src\main\java\com\anchor\focus\WorldCatalog.java', 'app\src\main\java\com\anchor\focus\RealmCatalog.java', 'app\src\main\java\com\anchor\focus\IslandMesh.java', 'tests\WorldEconomyTest.java', 'tests\IslandMeshTest.java')
javac -d 'build\world-final-test' $java
if($LASTEXITCODE -ne 0){throw 'JVM test compilation failed'}
java -Xmx512m -cp 'build\world-final-test' com.anchor.focus.WorldEconomyTest
if($LASTEXITCODE -ne 0){throw 'Economy tests failed'}
java -Xmx512m -cp 'build\world-final-test' com.anchor.focus.IslandMeshTest
if($LASTEXITCODE -ne 0){throw '3D mesh tests failed'}
Write-Host 'PASS Anchor final world game tests' -ForegroundColor Green
