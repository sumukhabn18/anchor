@echo off
rem Double-click to build and sign the Anchor release. Type your passwords only in this window.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0SIGN_RELEASE.ps1"
