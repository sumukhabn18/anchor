$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'build.ps1') -Mode ReleaseApk
if ($LASTEXITCODE -ne 0) { throw 'Release build failed.' }
& (Join-Path $PSScriptRoot 'verify-release.ps1')
if ($LASTEXITCODE -ne 0) { throw 'Release signature validation failed.' }
