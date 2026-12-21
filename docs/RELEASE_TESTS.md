# Anchor release acceptance tests (must pass on device)

- [ ] Build `assembleRelease` with the *original* signing key; `apksigner verify` passes and the R8 mapping exists.
- [ ] The phone's launcher displays exactly **Anchor**, not Anchor Studio, RC, preview or a version number.
- [ ] Open Anchor without a PIN prompt, including after reboot and upgrading a previously PIN-protected release. Tasks, alarms and world points remain intact.
- [ ] While an alarm is ringing, opening Anchor goes to the challenge rather than Home.
- [ ] Create an alarm two minutes in the future: saved toast reports time remaining; the alarm rings on a locked device, showing a full-screen challenge if permission is granted.
- [ ] In an unlocked device, Android may show a heads-up notification instead; tapping **SOLVE CHALLENGES** opens the full-screen challenge.
- [ ] Alarm notification has no **STOP ALARM** action; it still has a Solve action.
- [ ] Repeat maths, typing and colour challenges: question formats, sentences, ink/word mode and answer positions vary; all correct answers dismiss alarm.
- [ ] No visible Stop control on ringing screen. Verify correct challenge completion stops sound; verify the 5-minute safety audio cutoff for inaccessible UI (do not rely on this alarm alone).
- [ ] Restart phone; all saved alarms reschedule and show remaining time correctly; confirm no duplicate alarms.
- [ ] Android notification, exact alarm and full-screen intent permissions can be requested without breaking alarm access.
- [ ] Focus tasks, routine recurrence, emergency pause, reminders and stats remain functional after update.
- [ ] Previously purchased world elements, camera, zoom, vegetation sway, rivers, audio and earned points persist after closing/reopening.
- [ ] Widgets update after tasks, focus, alarm changes and resize correctly on multiple Android launchers.
- [ ] Existing installation is upgraded without losing app data ONLY when application ID and signing certificate match.
- [ ] Run a full 30-minute smoke test on at least three Android models before sharing to 100 people.
