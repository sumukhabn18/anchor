# Run from an already-extracted Anchor 18 source project.
$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Set-Location $root
Write-Host ('Building Anchor 18 from '+$root) -ForegroundColor Cyan
& powershell -NoProfile -ExecutionPolicy Bypass -File '.\scripts\BUILD_ME.ps1'
if($LASTEXITCODE -ne 0){throw 'Android build failed. See build-logs\anchor18-debug.log.'}
