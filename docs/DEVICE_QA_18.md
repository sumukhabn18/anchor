# Mandatory Android acceptance tests — Studio 18

Do not trust this experimental alarm as your sole wake-up alarm or publicly share Anchor until **all critical tests pass on a phone**. Keep Android Clock enabled as backup.

## CRITICAL alarm tests

1. From Settings allow **Alarms & reminders**, **Notifications** and (on supported Android versions) **Full-screen alarm display**. If any are unavailable, the app must report that limitation.
2. Set an alarm two minutes ahead. Confirm it says **Alarm scheduled · rings in …**; deny exact permission and confirm the app says **saved but NOT scheduled** instead.
3. With the screen locked, swipe Anchor from Recents (not Android **Force stop**). At ring-time confirm audible tone + vibration + full-screen challenge where Android permits, or actionable heads-up **SOLVE / DISMISS** and **STOP ALARM** actions otherwise.
4. Tap **STOP ALARM** from the notification while Anchor is not visible. Verify ringtone, vibration and notification stop within seconds. Repeat with Stop in the challenge screen and in the Alarms tab.
5. Select Maths and answer three correct equations, including a negative number. Confirm the ring stops, notification disappears and no phantom second alarm remains.
6. Select Colour/Stroop and tap **ink** colour tiles (not the written text). Confirm only ONE 2×3 grid exists for each question and wrong answers do not dismiss.
7. Verify Memory (digits after hide) and Typing. Test a more advanced mission: missing sensor/QR/camera must offer safe fallback to Maths and emergency Stop.
8. Enable snooze; verify it fires at the correct time and no unscheduled snooze is promised. A timed safety cap prevents indefinitely hidden ringing.
9. Verify alarms after phone reboot, timezone change, date change, Do Not Disturb, battery saver, screen locked, screen unlocked and 24h/12h format. Check Settings → Alarm diagnostics if any failed.
10. Android **Force Stop** can stop alarms until the app is opened again. It is not supported to promise otherwise.

## Core and world

- Create multiple tasks/subtasks/routines and confirm completion/history survive restart; no auto-deletion, accidental duplicates or missing entries.
- Focus with and without Accessibility/Usage permissions. Pause, emergency unlock, finish while backgrounded; verify completion sound/notification and **award points exactly once**.
- New World begins barren; soil/trees/river/mountains/castle are locked until correct points and prerequisites. Cancel a purchase to ensure no points spent. Confirm persist after app restart and data backup/restore.
- Perform 10 minutes of high-load world navigation with 0/30/150 assets; orbit, pinch, tap placement, music, sunrise/sunset, reduce motion, and return from background. Monitor graphics failures and battery.

## Widgets

- Add Tasks/Focus/Alarms/Timer widgets; test compact/expanded resize, task scrolling, task completion, alarm row toggling and alarm Stop, focus chronometer when phone locked/unlocked, and timer actions.
- Test at least two launchers/manufacturers. Native RemoteViews support real chronometers and state updates, **not** continuous 3D moving game canvases.

## Release

- Do an actual **clean Gradle build** and install resulting APK. Test update signing and package IDs: debug ID is `com.anchor.focus.studio18`, production is `com.anchor.focus`. They do not share data automatically.
- Review Accessibility and precise alarm permissions, privacy policy, signed AAB and Play testing policies before wide distribution. Do not ask testers to disable Play Protect.
