# Anchor Studio 16 — Verification and limits

## Verified in this delivery environment (November 7, 2026)

- Java syntax parser accepts **43 Java sources**.
- Android XML/manifest and referenced local `R.*` resources are consistent (**23 XML resources**).
- Android source feature contracts include the four-tile home, Settings entry, Focus/Alarm split, sound picker, visible Stop controls, full-screen permission checks, widget STOP and ongoing 3D World.
- **20** local task/core rules assertions pass.
- **20** geometry tests pass, rendering the castle and sanctuary geometry deterministically.
- **34** World-economy assertions pass across **34** catalog items.
- **10** TimerMath assertions pass.
- **6** payment-backend *scaffold* tests pass; this is not a payment-ready implementation.
- All six built-in alarm `.ogg` tone assets are present, alongside five world ambience files.
- Release config uses R8 shrinker, with a private keystore required for signed production builds.

## Not verified here

- Actual Gradle Android Java compilation/resource linking. This environment does **not** include an Android SDK or an emulator, and cannot fetch one.
- Alarm reliability on a locked phone or after backgrounding, Doze, reboot, notification-permission changes or OEM power restrictions.
- Full-screen intents on Android 14–16 devices. These require user or store-policy-granted access.
- App blocking on various manufacturers' Accessibility implementations.
- Animated frame rate, GPU memory usage, battery consumption and widgets on different launchers.
- Play Store policy approval, signed release distribution, installation/update compatibility or payments.

## Release gate

Run `scripts/BUILD_ME.ps1` on Windows, then complete the physical-device checks in `docs/ALARM_DEVICE_ACCEPTANCE.md`. Do not circulate the debug APK as a production release. A successful source check is **not** proof of a dependable alarm.
