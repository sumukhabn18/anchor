# Anchor World v26 — first complete asset-backed realm renderer

**Scope:** Visual overhaul of the World section. Existing tasks, alarms, timers, focus points, routines, widgets, release signing identity, storage and 12-realm construction economy are unchanged. Android package `com.anchor.focus`, version code `26`.

## What changed

- All 12 realms now use the same new visual pipeline. Their original, PBR-textured `.glb` 3D environments load through Filament, including a newly generated Infinity Castle scene; the older v25 Infinity assets are not used. The old OpenGL code stays available as an emergency rendering fallback.
- The background environment is a wide natural valley (terrain, cliffs, mature forests, a curved stream and waterfall), not an exposed plate. Sakura has multi-piece trees and upward-curving tiled pagoda roofs; other realms use themed pyramids, gopurams, towers, canals, market districts and lotus architecture. All are original, procedurally authored assets.
- Each realm contains **one** `*_master.glb`, with tagged geometry for stages 0–12. Android filters scene nodes in memory before passing them to Filament; no repeated large files for every upgrade.
- There are named 3D models for all eight optional decorations. Toggling them adds or removes their corresponding objects. The purchase ledger is untouched.
- Every realm can be visited as a **visual-only preview** from Explore Realms. Locked realms remain locked for construction; no Essence is spent in previews.
- Filament gains ambient PBR fill, screen-space ambient occlusion and FXAA. It starts in daytime, with a moonlight toggle.
- Filament dependencies pinned to `1.75.1`, which does not require Android API 37. Android compile SDK and target SDK stay 36; Java 17 and AGP 8.10.1 are unchanged.

## Non-negotiable visual limitations

These are **not** photoreal, handcrafted game environments. They are more detailed original mesh scenes with authored PBR textures. Reaching the cinematic quality of the user's reference images still requires skilled human Blender modelling, high-resolution sculpted architecture, professional vegetation assets, texture baking, art-directed HDRI lighting, postprocessing and real-phone tuning. Do not describe this release as AAA. The Blender script can open an editable scene for that art pipeline, but was not executed here because Blender is not installed in this runtime.

## Device acceptance checks (must pass before sharing)

1. Upgrade installed Anchor *without uninstalling*. Confirm existing focus records, Essence, tasks, alarms, and twelve realm stages survived.
2. Open Sakura Stage 0–4: background should show textured valley/trees/water rather than floating plate and square cloud balls. View should be animated (water/particles), rotate and zoom. Press gallery and visually preview another locked realm—construction button must remain locked and points unchanged.
3. Add/remove each of the eight decorations after the garden stage: visible meshes should appear/disappear and the points balance must not change.
4. Test a 25-minute Focus session: points credit should be unchanged and a new World purchase should change visible models; no free progress or automatic purchase.
5. Test ringing alarm on locked/unlocked screen, challenge-to-dismiss, widgets, and task persistence.
6. Test on weaker Android devices for GPU memory and thermal throttling. Accept 30fps stable and lower frame rate with reduced motion. If Filament fails, fallback alerts and preserves wallet.

## Build (Windows)

Extract the complete source and run `BUILD_ANCHOR_SIGNED_UPDATE.ps1` from the Anchor project folder, or use `Anchor_Build_World_v26.ps1` supplied separately. **Never upload your keystore or password**. The original release SHA256 certificate is checked by the existing signing script.

## Tests performed in the creation environment

- Java parsing and XML validation; existing alarm/core static tests.
- Offline structural/animation/PBR/model compatibility checks for all 12 master GLBs.
- No Android SDK, Blender renderer or GPU-based Android emulator was available, therefore *no full APK build or visual-on-device assertion* was performed here. Any runtime fallback or compile error requires fixing before publication.
