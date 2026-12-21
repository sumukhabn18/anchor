& (Join-Path $PSScriptRoot 'build.ps1') -Mode PlayBundle
if ($LASTEXITCODE -ne 0) { throw 'Play bundle build failed.' }
