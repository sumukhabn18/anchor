# READ FIRST — Anchor Cities v23

This is the complete Android source, **not a signed APK**. The correct previous signing identity is required for in-place installation without losing data.

## What's different

The City Builder has 12 realms x 12 districts, 144 permanent upgrades and a 522,288 Essence campaign (~870.48 eligible focus hours). It adds larger connected city quarters, waterfalls, skyline monuments, movable camera, more theme variations, and eight reversible scenery options. The old 8x7 game save remains archived; the new city campaign begins at stage zero, but previously earned focus credit remains in your wallet. The existing Focus graphs, Tasks, Alarms and widgets are preserved.

The art is **stylized procedural OpenGL**, not a photorealistic recreation of your reference images.

## Build

Place the ZIP beside `Anchor_Build_Cities_v23.ps1` and run that helper. If Java 17 has been moved, the helper detects its installed location. It reuses an already-extracted v23 directory rather than overwriting it when retrying a failed build. Alternatively, run the included `BUILD_ANCHOR_SIGNED_UPDATE.ps1` directly from this extracted `Anchor` folder after setting `JAVA_HOME` and `ANDROID_HOME`.

When Gradle, R8 and apksigner verification succeed, the signed release is `dist\Anchor.apk` inside the extracted `Anchor` folder. Do not upload, transfer or share signing keys, keystores, R8 mapping files or passwords.

## Before sharing

1. Update over the currently installed Anchor (same certificate expected). Export a data backup first.
2. Confirm the new City Builder shows district 0 and an Essence balance derived from completed focus minutes; old records remain available in backup JSON.
3. Complete a short Focus session, verify it credits exactly 10 Essence per eligible minute, buy a city district and reopen the app to confirm progress persists.
4. Check the twelve world list and all locked/unlocked states; test orbit, zoom, smoothness and heat, especially after later-stage construction.
5. Toggle a decoration on and off, then export/import a backup and confirm the build ledger is preserved.
6. Test the wake-up challenge on a locked and unlocked phone, widgets, blocking permissions, Tasks and Focus graphs.

Source-level syntax, logic and mesh tests have passed, but **full Android Gradle build, GPU rendering, and phone behavior remain unverified** until you run them locally.
