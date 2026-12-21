# Anchor v36 — visible world rendering repair

This update is based on the exact v35 full source. The phone screenshot shows a loaded 3D scene with near-black surfaces, not an empty world caused by lack of Essence. Examination of the original embedded JPEG textures found non-black colored albedo. The exact device-side PBR failure could not be isolated without phone GPU diagnostics.

## What changed
- Default baked-color mode: the GLBs contain texture-derived vertex colors with offline directional shading. The Android stage filter selects COLOR_0 and KHR_materials_unlit, stripping live texture slots from the transient GLB. Terrain/building visibility no longer depends on live PBR light or texture decoding. Day and moonlight use separate baked colors.
- The original PBR material definitions and texture bytes remain intact. World Settings offers an experimental live PBR mode, and a switch back to baked colors.
- Camera starts farther from the model and at a higher angle. Existing orbit/zoom, district preview, purchase gates, decorations, animations and ledger retained. No changes to other app features. The appearance remains stylized 3D; baked lighting trades per-pixel texture detail and dynamic shadows for visibility and consistency.
- Graphics diagnostics identifies the chosen surface mode. The renderer still depends on Filament's geometry and unlit vertex-color shader working properly on the device.

## Build
Extract this full source ZIP under C:\Projects\Anchor36. In PowerShell run:

    Set-Location 'C:\Projects\Anchor36\Anchor'
    powershell -NoProfile -ExecutionPolicy Bypass -File '.\BUILD_ANCHOR.ps1'

Use the original signing key alias and passwords at the local hidden prompts. Optionally pass -PreviousReleaseApk with the full path to your prior signed release, to verify certificate compatibility. Do not uninstall Anchor or generate another key. Only a successful release produces dist\Anchor.apk.

## What was verified
- 999,791 vertices across 823 primitives received day and night color attributes. All 12 asset files pass normalized RGBA checks and 13-stage, eight-decoration gate and unique final geometry checks.
- Compared all 12 v36 GLB binary prefixes, node/scene metadata, materials, texture/image metadata and animation tracks byte-for-byte or structurally with v35: originals unchanged.
- CPU raster check of the actual Sakura geometry and colors at 0, 6, 12 completed districts. It uses a fixed camera, omits translucency and runtime animation, and is not an Android screenshot.
- 72 Java files passed syntax parsing. Existing core, world, Focus, Mindful, Pomodoro and SoundMix tests passed. Full Android Gradle compile and signed APK generation not run here; physical Android GPU verification is still required.

## First phone test
1. Install as an update. Open World -> Settings -> Graphics diagnostics. Surface mode should say Baked daylight / moonlight (vertex colors).
2. If daylight is dark because moonlight was previously enabled, choose Switch to daylight. Then reset orbit/camera. Test the actual scene.
3. Settings -> Preview any district -> 6 and 12. No Essence is needed. Verify color, visible construction, orbit and river animation. Exit preview to return to saved state.
4. If baked mode remains black, do NOT spend Essence or repeat the PBR retry. Send graphics diagnostics plus logcat (adb logcat -d -s AnchorRealm3D:* AndroidRuntime:E), Android/device model and screenshot. A device-side shader or color-output issue then remains.
