$ErrorActionPreference='Stop'
Set-Location (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dest='build\realms-23-test'
New-Item -ItemType Directory -Force -Path $dest | Out-Null
$java=@(
  'app\src\main\java\com\anchor\focus\WorldCatalog.java',
  'app\src\main\java\com\anchor\focus\RealmCatalog.java',
  'app\src\main\java\com\anchor\focus\IslandMesh.java',
  'tests\RealmCampaignTest.java',
  'tests\RealmMeshTest.java',
  'tests\RealmMaterialsTest.java'
)
& javac -encoding UTF-8 -d $dest $java
if($LASTEXITCODE -ne 0){throw 'Realm economy or geometry failed to compile.'}
& java -cp $dest com.anchor.focus.RealmCampaignTest
if($LASTEXITCODE -ne 0){throw 'Realm economy test failed.'}
& java -Xmx1024m -cp $dest com.anchor.focus.RealmMeshTest
if($LASTEXITCODE -ne 0){throw 'Twelve realm mesh check failed.'}
& java -Xmx1024m -cp $dest com.anchor.focus.RealmMaterialsTest
if($LASTEXITCODE -ne 0){throw 'Realism v24 materials check failed.'}
$stubs=@(
  'tests\jvm-stubs\android\content\Context.java',
  'tests\jvm-stubs\android\content\SharedPreferences.java',
  'tests\jvm-stubs\com\anchor\focus\TaskStore.java'
)
$ledger=@(
  'app\src\main\java\com\anchor\focus\RealmGameStore.java',
  'app\src\main\java\com\anchor\focus\RealmDecorStore.java',
  'tests\RealmStoreMigrationTest.java'
)
& javac -encoding UTF-8 -cp $dest -d $dest ($stubs+$ledger)
if($LASTEXITCODE -ne 0){throw 'V22/V23 save migration test failed to compile.'}
& java -cp $dest com.anchor.focus.RealmStoreMigrationTest
if($LASTEXITCODE -ne 0){throw 'Saved ledger migration / reversible decoration test failed.'}
Write-Host 'PASS 12 cities, 144 upgrades, v24 materials and geometry checks.' -ForegroundColor Green
