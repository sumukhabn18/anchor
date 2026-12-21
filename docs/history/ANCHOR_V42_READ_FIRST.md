# Anchor v42 — Distinct Realms

Base: complete v41 Classic & Commerce project. Only the 12 non-Sakura world GLBs, realm-specific stage captions, version metadata and art/build validators are changed. Sakura's GLB, Filament renderer, all other Android source/resources, permissions, original signing workflow and backend are unchanged. Existing realm IDs, stage levels, decorations, area accounting and Essence prices are preserved. Purchased stages show the corresponding redesigned district instead of the previous layout. Locked worlds remain hidden. No fake previews or new paid gates. The previous commerce setup remains undeployed until the owner configures Google Play and Firebase.

## What is actually implemented
- 12 independently authored structural layouts, each with an initial scene and 12 permanent build stages. No standard radial eight-bridge layout. Only Jade, Celestial and Aether have a single explicit sky bridge; Infinity has a winding stairway, Skyglass an elevated transit line.
- Sol: sandstone pyramids and sun monument; Jade: elevated pagodas and mountains; Chola: gopurams, central shrine, pillared halls and stepped temple tank; Emerald: overgrown stepped ruins; Lotus: curved petal palace; Arcane: library and observatory; Moonlit: concentric maze; Celestial: tiered floating islands; Skyglass: twisted glass-like skyscrapers; Bazaar: market stalls and canal boats; Infinity: castle with cosmic ornaments; Aether: separated docks, palace and crown.
- Stage-safe baked daylight/night color variation and directional occlusion. No dependence on GPU PBR lighting in the existing default baked-color mode. Movements are actual glTF channels, including water highlights, atmospheric particles, lanterns, orbit ornaments, a transit car, a canal boat and Aether airships/steam. Motion is simplified, not a fluid simulation. Optional decoration bits retain the same meaning but their positions/models are reauthored. Reduced motion is handled by the unchanged renderer.
- Asset generators: blender/rebuild_realms_v42.py and blender/shade_realms_v42.py (Python, NumPy, Pillow, Numba). These are procedural geometry scripts, not Blender-authored photorealistic assets. Regenerate from the v41 GLB templates, run the rebuild then shade once. All generated GLBs are already included; no Python graphics dependencies are needed to build the APK. The release verification script is tools/verify_anchor_v42.py. Older v35/v37 historical asset assertions now apply only to Sakura; replacement assets have their own tests.

## What remains limited
The concept images are cinematic illustrations, not editable meshes. This release does not reproduce their photorealistic materials, density, volumetric lighting, reflections or cinematic environments. Actual QA renders are plain CPU orthographic previews of the included GLB geometry and colors. They do not show animation or Android camera/sky effects. No image backgrounds substitute for real 3D scenes. No Android SDK or physical GPU test has been performed here. Performance, real-world visuals and signed APK/AAB builds require validation on the owner's PC/phone. Commerce remains pending deployment. Old native fallback geometry is unchanged if Filament fails.

## Build
Extract into a fresh directory, e.g. C:\Projects\Anchor42. Open PowerShell inside the extracted Anchor folder and run:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1

Use original signing credentials at hidden prompts. Expected output dist\Anchor.apk after successful signing. Install as an update, not an uninstall/reinstall. Keep original key and v41 backup. Local APK has payments disabled, commercial AAB uses the existing BUILD_PLAY_BUNDLE.ps1 after configuration. Read docs/COMMERCIAL_SETUP.md for backend requirements.

## Checks completed
- Actual GLB structure, stage gating, all 8 optional decoration bits, 156 distinct structural stages (12 initial + 144 upgrades in changed realms), 65 animation channels, baked-color accessors and bounds, 79 Java files parsed, existing source contracts and Android XML syntax.
- JVM economy, migration, Focus guard, usage analytics, Mindful Pause, Pomodoro, audio, Home and entitlement proof, alarm challenge checks passed. Compared all non-world source files, resources and backend with original v41; only RealmCatalog.java and LivingWorldActivity.java changed in Android source. Sakura bytes unchanged.
- Actual CPU previews of all 13 worlds generated, with separate Chola stage progression sheet. Not Android screenshots. Visual quality is stylized 3D and still substantially below the reference art.
