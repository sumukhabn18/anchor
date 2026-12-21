# Anchor Studio 18 — Changes from Studio 18

1. **Home animation:** original `PortalIconView` symbols for Tasks (progressive checks), Focus (rotating rings), World (island/fireflies) and Alarms (swinging bell). All are vector-drawn, with no stock illustrations. They stop drawing when offscreen or when Android reduces animation/power usage.
2. **Alarm emergency Stop:** explicit, non-exported `WakeAlarmStopReceiver` handles notification and widget Stop via `PendingIntent.getBroadcast`. It calls `WakeAlarmService.requestStop`, which calls `stopService` directly—no attempt to start a service merely to shut it down. The service `onDestroy` cleans up player, vibrator and wake lock. In-app Stop and notification Stop both remain visible.
3. **Alarm challenge:** Colour/Stroop answer buttons are constructed exactly once per question (removed duplicate call); other modes (Math, Memory, Typing, Shake, Steps, Squats, QR, Photo) retained with safe fallback to maths where appropriate.
4. **Alarm save confirmation:** `WakeAlarmStore.put` returns the actual Android scheduler result. Toast says *Alarm scheduled* only if scheduling was accepted; otherwise explains the alarm was saved but NOT scheduled. Permission prompts remain.
5. **World performance:** a 30fps capped render loop replaces an uncapped rendering mode; gesture interactions still redraw on touch. Reduced motion freezes continuous rendering and screen closure cancels callbacks. Existing OpenGL animations, earned-only shop, evolving world and 2D fallback preserved.
6. **Alarms tab:** removed the extra permission/test shortcut; those live in Settings. Timer/Stopwatch remains in Alarms.
7. **Widgets:** native styled Task, Focus, Alarm and Timer widgets with scrolling, chronometers and progress retained. Android RemoteViews cannot draw continuous arbitrary OpenGL frames; no false claims about fully animated widgets.
8. **Packaging:** version 18; separate `com.anchor.focus.studio18` debug ID; source-only build with checksum-verified Gradle downloader and an optional standalone ZIP auto-extractor. No previous ZIP required.

**Not verified:** installing/running on actual Android, full Gradle compilation in an SDK-equipped environment, locked-screen full-screen intent, OEM alarm behavior, real GPU performance, or Play Store distribution.
