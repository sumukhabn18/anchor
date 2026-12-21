# Anchor v37 — Hidden Realms

Built directly on the user-confirmed visible v36 renderer. This is a full-source update, not a replacement app. No new signing identity, no change to app data storage, no change to the Essence economy or district prices.

## Changes
- All 12 worlds: a closer default camera, more compact HUD, unique sky color palettes. Pinch to zoom; VIEW removes the gameplay HUD for a more immersive look. The baked surface mode remains the default; day/night and reduced motion remain available.
- Real new geometry: 64,928 shaded vertices in 14 new mesh groups. Sakura gets more shoreline detail at the start, flowering avenue borders at district 3, and an actual eastern land expansion with a garden, promenade and pavilion at district 8. Each other world gets its own new decorative architecture/landscape geometry at district 6. The existing models, materials, baked color bytes and animations are retained, not replaced. New scenery is additive and stage-gated. These are stylized procedural additions, not professionally sculpted photorealistic cities.
- No spoilers: locked realm rows conceal names and do not navigate; the Infinity Castle shortcut and arbitrary district preview are removed. The campaign journal hides undiscovered names. Both the activity and Filament reject locked selections, and the displayed stage is read from the saved ledger. Completed worlds remain revisitable. Existing progression automatically reveals the next world after the last district. This is an in-app rule, not encryption of the bundled assets.

## Windows build
Extract the complete ZIP to a new directory (recommended C:\Projects\Anchor37). Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1` from its Anchor subfolder. Use the original signing key and its passwords at the private prompts. The builder uses the established certificate fingerprint. Keep the previous working APK and install the signed update over it. If the APK builds successfully, find `dist\Anchor.apk`.

## Tests run in this environment
- Java syntax parser: 72 source files; Android XML and resource checks: 25 XML files.
- All 12 masters have 13 increasing built states, eight decoration gates, unique final-stage geometry and valid baked colors (1,064,719 shaded vertices total). All 12 v36 binary payloads, material and animation lists verified unchanged in v37; new geometry appended.
- 7,071 campaign/locked-access and sound-mix assertions; 756 economy assertions; 636 procedural fallback geometry and 360 fallback material contracts; 23 ledger/migration/backup checks; 34 guard, 13 Mindful, 40 Pomodoro, 1,597 wake challenge, 19 alarm, 20 core, 10 timer, 34 legacy economy and 20 legacy world geometry checks. PCM synthesis test also passed.
- CPU render checked Sakura at 0, 6 and 12 completed districts. Not an Android screenshot. Intentionally not included as a spoiler.
- Historical `verify_realm_v26.py` expects at least ten animation channels in each original v26 master; Sakura was rebuilt in v34 with fewer grouped animation channels, so this old standalone verifier rejects the newer layout. The canonical builder instead runs `verify_world_assets.py` plus the v35/v36/v37 verifiers, which passed.

## Remaining verification
No Android SDK or original signing key is available here. Android compilation, signing, phone GPU appearance, actual default camera magnification and runtime performance have not been verified. Check them on your phone, especially a locked realm tap, an existing unlocked scene, day/night, pinch/orbit, and a newly purchased district. Check that the existing balance and district counts are retained. The 12-world economy is unchanged; no paid or preview shortcuts are added.
