# Anchor — enhanced motion and variable wake-up challenges (source report)

## Changes from previous release

- App display name remains **Anchor**. Release package remains `com.anchor.focus` with `versionCode 21` (internal Android metadata only).
- Removed the entire app-opening PIN flow: no launcher PIN, Settings option, manifest activity, or PIN Java classes. On app start only the obsolete PIN preference values are cleared; task, alarm, and world data is left alone.
- Main UI adds moving light streams, floating motes, brighter pulsing tile borders, travelling light glints, and initial entrance transitions. Android's reduced-motion and battery saver settings are still respected.
- A pure-Java `WakeChallengeDeck` provides shuffled distinct maths styles (addition, subtraction, multiplication, exact division, missing values, sequences, squares, percentage and expressions), 32 typing sentences, and 30 distinct colour/ink combinations alternating between matching **INK** and **WORD**. Colour answer tiles also shuffle between questions.
- The existing full-screen wake-up challenge, notification fallback, alarm audio safety timeout, world, widgets, and Focus app blocker are retained.

## Verification limits

Source syntax, XML, JNI-independent logic tests and source-level checks can be run without Android SDK. No physical lock-screen alarm testing and no signed release compilation happened in the authoring environment. Build and sign `dist/Anchor.apk` using the original keystore **on your own Windows machine**. Test a locked phone, unlocked phone, repeating alarm, typing, colour tiles and mathematics on-device before distribution.

Use `BUILD_ANCHOR_SIGNED_UPDATE.ps1` and **never send your keystore or passwords**.
