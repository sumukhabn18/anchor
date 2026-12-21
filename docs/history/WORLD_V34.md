# Anchor v34 World build

This working source is based on Anchor_v33_FULL_SOURCE_20261116_222642.zip. Keep that original ZIP as the rollback source. Extract v34 into a separate directory. The Android release package is com.anchor.focus and the version code is 34.

## Build on Windows

Open PowerShell in the extracted Anchor directory. To try the side-by-side debug build, run:

    .\gradlew.bat assembleDebug

The APK is app\build\outputs\apk\debug\app-debug.apk. The existing debug application ID ends in .studio18 and uses its own progression ledger. If that debug app is already installed, it updates that debug installation.

For a signed update, use the existing build and certificate verification workflow. If you have the prior signed APK, supply its path:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1 -PreviousReleaseApk "C:\path\to\previous\Anchor.apk"

The signing script expects your original keystore and checks the signing identity before copying the release to dist\Anchor.apk. Keep your keystore and credentials local.

## What changed

The v33 generator used Z-up coordinates in Y-up glTF and exported textured geometry without vertex normals. In Java a second indirect light replaced the one controlled by day and evening settings. The new assets have a Y-up root and normals. One scene-owned indirect light responds to evening mode. The home camera starts above the city. Locked mesh nodes have their renderable removed during filtering, while their indices remain stable for animation tracks.

Sakura uses a separate stream-cut landscape, swept pagoda roofs, timber supports, flowering trees, gates, two bridges and a twelve-district build sequence. All other realms have new landforms, regional architecture in the outer quarters, and four successive additions to their central landmark. Some minor paths, bridges, vegetation and optional purchased decorations still use v33 geometry. The original ledger, costs, decoration masks and sequential unlock behavior are preserved.

The editable generator is blender/build_world_districts.py. It expects the ORIGINAL v33 worlds directory as its first argument and a separate output worlds directory as its second. It uses Python 3 and NumPy. The packaged Android build loads the prebuilt models directly.

## Verification

The asset check at tools/verify_world_assets.py walks reachable scene nodes for construction levels 0–12 and tests every decoration bit. It checks embedded images, attribute counts, animation target reachability and distinct final geometry. The existing JVM tests cover the campaign economy, legacy save migration, purchases, Focus payment exceptions, alarms, timers, Pomodoro and sound synthesis. Java syntax, manifest components, resource references and XML were checked locally.

Blender renders use the exported models, a studio environment and a daylight sun. They show the geometry and stage composition. Android exposure, shadows, frame rate, thermal behavior, touch handling, R8, signing and playback still require local build and device checks. The build environment could not download Gradle 8.11.1. The original signing key is private.

## Real-phone acceptance

1. Open the debug build on a separate test profile. View Sakura from the starting camera. Rotate through a full turn, pinch, reset, toggle evening, and check the undersides of roofs and the riverbank. Compare with the geometry preview. Repeat with reduced motion.
2. Open locked previews of Sol Dorado, Chola Mandalam, Lotus City, Skyglass Metropolis and Infinity Castle. Check that switching does not alter Essence or saved stages. Verify the previous realm remains the only available upgrade when the next realm is locked.
3. On a test ledger with sufficient earned Essence, buy one upgrade and one eligible decoration. Record the balance before and after. Reopen Anchor and confirm that the structures and balance persist. Inspect stages 1, 3, 6, 9 and 12 using test progression. Leave your normal profile intact.
4. Test reopening the World repeatedly, rotating the camera, returning from the background, normal and reduced-motion playback, and extended use on a midrange phone. Record frame timing and temperature before judging performance.
5. Before installing a release update over your normal v33 installation, verify the signing certificate matches. Record existing alarms, Focus balance, world levels and decorations. Install as an update and compare those values. Exercise an alarm, Focus blocking and payment exceptions, a Pomodoro break, and Sound Studio playback.
