# Anchor v25 · Infinity Castle PBR rendering prototype

This is **a real source and asset update**, not a collection of reference pictures.
The world remains a **stylized 3D prototype**, not photorealistic AAA art. Blender itself
is not available in the build environment used to author this package, so no `.blend`
file or Blender-rendered preview is falsely claimed. A Blender source-build script
is included; it creates the `.blend` file on a machine with Blender installed.

## What changes

- Original `com.anchor.focus` Android app package name is unchanged.
- Internal Android version `versionCode 25` / `versionName 25.0.0`.
- Eleven existing worlds remain in their native OpenGL renderer (no changes to their save data).
- **Infinity Castle** (realm 12 of 12) uses **Google Filament** PBR/glTF instead.
- **13 distinct GLB scene states** represent upgrade levels 0 through 12.
- Each stage includes original procedurally generated surface textures with normal maps,
  metallic/roughness parameters and **one looping animation clip** (`Living_Realm`).
- At stage 12 the clip animates **31 channels**: waterfall ribbons, magical particles,
  glowing lanterns, airship proxies and a floating crown crystal.
- In-game purchases and balances still use the existing `RealmGameStore` and `RealmCatalog`.
  This update does **not** grant upgrades, create points or reset purchases.
- In Realm Settings, the *Preview Infinity Castle* option permits a **view-only final scene**.
  Its construction button remains locked until prior realms are finished.

## Asset statistics

- Stage 00: ~1,700 triangles; earliest terrain state.
- Stage 12: ~35,744 triangles and 31 animation channels.
- Total 13 embedded-GLB assets: approximately 82 MB before APK packaging.
- All material textures, normal maps and animations are packaged offline inside each GLB.
- Filament `1.77.3` libraries add native binaries, so the APK will be larger than 11 MB.
- These triangle counts are not proof of visual fidelity; they are structural/performance metrics.

## Blender workflow (native editable project)

Install **Blender 4.5 LTS or Blender 5.x** on Windows. In the extracted project root:

```powershell
& 'C:\Program Files\Blender Foundation\Blender 5.0\blender.exe' --background --python .\blender\build_infinity_castle.py -- --stage 12
```

**Change the path** to your installed version's `blender.exe`; do not assume the shown directory exists.
Or open Blender → **Scripting** → open `blender/build_infinity_castle.py` → **Run Script**.

Outputs are placed in `blender/output`:

- `infinity_castle_art.blend` — editable Blender scene with imported PBR assets,
  cinema lighting, camera, and timeline keyframes.
- `infinity_stage_12_blender.glb` — exported binary glTF (if Blender exporter succeeds).
- `infinity_stage_12_preview.png` — render (if CPU/GPU rendering succeeds).

For cinematic Blender renders use Cycles, realistic area-light setups, image texture
normals and AgX view transform. The **camera animation and studio lighting do not
automatically transfer** to the mobile glTF renderer. To make the mobile result
truly photorealistic you must art-direct, bake and optimize higher-quality meshes,
normal/roughness maps and HDRI lighting, then test on actual hardware.

## Regenerate the staged assets

The authoring generator `blender/generate_infinity_glbs.py` requires **Python**,
**numpy**, **Pillow** and **trimesh** (not required for Android app users).

```powershell
py -m pip install trimesh numpy pillow
py .\blender\generate_infinity_glbs.py
```

It writes new stage files to `blender/infinity_castle_assets/stages`. Review and
copy the approved files into `app/src/main/assets/worlds/infinity` when you intend
to replace the shipped stages. Avoid rebuilding artwork as part of the Android build.

## Build/sign on Windows

Use the separate `Anchor_Build_Infinity_v25.ps1` helper placed next to the ZIP,
or run the built-in script from the extracted project root. Java 17 and Android
SDK are required. Filament Gradle dependencies need internet **on first download**.

```powershell
Set-Location 'C:\Projects\AnchorInfinity25\Anchor'
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot'
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR_SIGNED_UPDATE.ps1
```

Never share or commit your `.jks` or its passwords. Sign with the exact keystore
used for previous Anchor releases, so updates preserve existing data.

## Device acceptance checklist

1. Install the signed APK as an update. Confirm existing tasks, alarms, widgets,
   focus history and saved realm stages remain intact.
2. In World Settings select **Preview Infinity Castle**. Orbit and pinch-to-zoom.
   Confirm the final model is visibly distinct from procedural realms.
3. Check animation on the waterfall, magical particles, airships and crown.
   Test with Reduce Motion on and off.
4. Confirm the preview does **not** allow purchases and does **not** change the wallet.
5. Compare battery/heat and frame pacing on low- and mid-tier Android devices.
6. Test real alarm dismissals on both unlocked and locked screen after update.

## Verified versus unverified

**Verified here:** Blender script parses as Python; all 13 GLBs load in `trimesh`,
contain valid binary-glTF headers and material/animation/accessor structures; Java
source parses; existing core and geometry regression tests pass.

**Not verified here:** Blender Cycles render, `.blend` output, Android Gradle build,
Filament runtime/API integration, 30/60 FPS on a real phone, high-fidelity visual
quality. Treat this as an advanced **experimental renderer branch**, not a
production-ready APK until those checks pass.
