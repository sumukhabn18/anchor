# Anchor v24 — Realism and Material Update

## Change summary
- 16 original locally bundled procedural textures at 512² each, packed into a 2048² atlas. Stone masonry, weathered plaster, ceramic roof tile, wood, blossom, turf, cliff, water, sandstone, jade, metal and glass.
- Added material indices to the pure-Java 3D mesh, expanding the vertex format from 10 to 11 floats. Mesh sizes remain <=320,000 vertices; no v23 save ledger schema changes.
- Replaced vertex-only flat colour shading with texture sampling, normal-based daylight, specular water highlights, distance haze, night colour grading and procedurally generated cloud bands.
- Replaced pointed pagoda roof cones with tiered tiled hipped roofs with lifted eaves, fascia, columns, windows and ornament.
- Added carved stone steps to Mexican-style city architecture and detailed niche rows to South Indian-inspired temple towers.
- Added smaller foliage crowns and rougher island geology. No Google Play dependencies or additional dangerous permissions introduced.

## Economy: unchanged from v23
- 12 sequential realms, 12 stages each (144 upgrades).
- 10 Essence per eligible completed focus minute; all 144 stages total 522,288 Essence (870.48 focus hours), before existing saved credits.
- No artificial 365-day lock. At 2 hours/day from zero credit the model takes about 435.24 days.
- Old v22 campaign remains archived; v23 progress preserved because this update does not modify `RealmGameStore`, `RealmDecorStore`, or backup migration logic.

## Limitations and test status
- Geometry and material contract tests have passed offline. This environment cannot compile Gradle against your Windows Android SDK, run the OpenGL shader on your Android GPU or sign with your private release key.
- Texture and lighting improve surface realism, but the architecture still uses lightweight procedural geometry. It will not match your cinematic inspiration images pixel-for-pixel.
- Test World day/night and the first, fifth, tenth and final construction stages on at least one real phone. Texture decoding uses approx. 12 MB RAM/VRAM; entire atlas is stored as a ~7 MB PNG. On texture failure the renderer falls back to untextured shaded geometry.
- If graphics are blank after an update, capture Android Logcat for tag `AnchorLivingWorld`, revert to a previously installed signed APK only if compatible, and do not clear app data.
