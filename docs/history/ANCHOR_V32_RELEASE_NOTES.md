# Anchor v32 — Mindful Pause, Pomodoro & Sound Studio

## What changed

1. **Focus warning stays longer:** After a blocked app triggers Focus, the blocker attempts to return Home immediately. A small non-touchable banner remains on the Home launcher for up to **10 seconds**, or disappears when another app opens. There is still no guaranteed pre-launch blocking without device-owner privileges or Accessibility.
2. **Mindful Pause (OFF by default):** Focus → Mindful Pause. Select packages independently of Focus blocks, choose **15 / 20 / 30 seconds**. Outside a Focus session, opening a selected app overlays an animated hourglass, moving sand and changing breathing prompts. `Continue` is disabled until the selected wait finishes; `Go back to what matters` tries to return Home. Pausing is voluntary, not a strict block. Re-entering the app starts a new wait.
3. **Pomodoro Studio:** Focus → Pomodoro. Classic (25/5), Deep Work (50/10), Ultradian (90/20), or customized focus, short rest, long rest and rounds/long rest. Productive work uses the *existing* Anchor Focus session, app-blocking permissions, task-independent credit and Essence pipeline; breaks never earn points. Break reminder notifications use the system alarm scheduler and may be delayed by Doze / notification permissions. Paused work sessions are not credited until completed.
4. **Sound Studio:** Focus → Sound Studio. Five scene presets: Study, Deep Work, Relax, Sleep, Cozy. Six independent original synthesized ambience channels: rainfall, ocean, wind, forest, fireplace, brown noise. Adjustable mix levels. Playback through an Android media foreground service with a visible stop action. No streaming or microphone permission needed.

## What remains unchanged

- Package `com.anchor.focus`, original release signing identity, Java 17, compile/target API 36 and Filament dependencies.
- Tasks, alarm challenge and full-screen routing, 12 realms, progression economy, existing widgets and history.
- No app-opening PIN, no Accessibility service.

## Important platform limits / safety

- **UPI/banking:** Known UPI/payment packages are excluded from Focus blocking and Mindful Pause. However, some financial apps can refuse to operate *merely because overlay permission is granted* or due to other security policies. Never try to hide/bypass those checks. If payment fails, turn off Anchor's overlay permission, restart, and use Timer-only Focus. Bank compatibility must be tested on each phone.
- **Outside Focus:** Mindful Pause is optional and keeps a visible foreground-service notification while enabled. Android can restrict or kill the service. Usage Access events detect apps *after* they start, not before. The animation may appear shortly after the app's first frame.
- **Audio:** Original procedural ambient noise is synthesized offline, not licensed music or professionally recorded sound. Try a low volume, especially for sleep. Foreground playback uses system audio focus and stops when focus is lost.
- **Pomodoro:** Work rounds grant points only after actual completion; break timestamps persist locally, but notification timing is not guaranteed under Doze. Android permission to post notifications might be required.
- **Build status:** Source-level tests run here. Gradle compilation, release signing, installation, alarm reliability, GPay behavior, background operation, audio playback and animation frame rate require a Windows + Android phone test.

## Suggested on-device acceptance tests

1. Focus selected Instagram; leave it for Home. Confirm Home banner stays visible noticeably longer and disappears when GPay opens. Check GPay payments independently.
2. End Focus. Enable Mindful Pause, select Instagram only, set 15 seconds. Open Instagram and confirm the sand moves and Continue stays disabled for 15 seconds. Leave/reopen and verify it reappears. Disable Mindful Pause and confirm the notification disappears.
3. Run Classic Pomodoro, complete a work interval, verify credit and the next break, then test long break after four rounds. Don't attempt to fast-forward credits using system clock changes.
4. Play Study ambience, adjust rain and wind, lock screen and verify playback; stop from notification. Check the app's alarm remains audible without mixed ambience.
5. Update the old signed APK **in place**. Confirm tasks, alarms, Focus history and World levels remain unchanged.
