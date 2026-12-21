$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force -Path '.\build\core-test' | Out-Null
javac -d '.\build\core-test' '.\app\src\main\java\com\anchor\focus\CoreRules.java' '.\tests\CoreRulesTest.java'
if ($LASTEXITCODE -ne 0) { throw 'Core Java compilation failed' }
java -cp '.\build\core-test' com.anchor.focus.CoreRulesTest
if ($LASTEXITCODE -ne 0) { throw 'Core rules test failed' }
