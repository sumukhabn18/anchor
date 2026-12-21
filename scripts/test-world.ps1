$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
New-Item -ItemType Directory -Force 'build\world-test' | Out-Null
javac -d 'build\world-test' 'app\src\main\java\com\anchor\focus\RealmCatalog.java' 'app\src\main\java\com\anchor\focus\IslandMesh.java' 'tests\IslandMeshTest.java'
if($LASTEXITCODE -ne 0){throw 'World source Java compile failed.'}
java -Xmx512m -cp 'build\world-test' com.anchor.focus.IslandMeshTest
if($LASTEXITCODE -ne 0){throw 'World mesh generation tests failed.'}
