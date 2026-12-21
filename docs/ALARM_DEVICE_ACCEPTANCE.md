# Anchor Studio 16 — Alarm acceptance tests

This app must **not** replace your system Clock until the test matrix passes on your phone. The Android operating system may suppress background full-screen launches; Anchor uses a full-screen intent notification and offers a STOP action in the notification shade and ringing screen. If neither is accessible, sound is capped at five minutes for safety.

## Before testing

- Open Anchor → Settings. Allow **Alarms & reminders** (exact alarms).
- Allow **Notifications** and, on Android 14+, **Full-screen notifications** for Anchor. Verify notification channel "Wake-up alarms" isn't silenced.
- Set your device alarm volume to a safe audible level. Keep your system Clock backup.
- Test with the screen locked; a successful in-app test alone is insufficient.

## Required scenarios

| Case | Action | Required result |
|---|---|---|
| A1 | Create alarm two minutes ahead | Confirmation shows next ring interval; time appears in alarm list/widget |
| A2 | Phone unlocked, app foreground | Ringing screen opens, alarm audio audible, volume appropriate |
| A3 | Phone locked, app recently backgrounded | Full-screen challenge opens; if full-screen access denied, user can tap the notification to solve |
| A4 | Press **STOP ALARM** in notification | Sound and vibration stop within seconds, notification disappears |
| A5 | Press **STOP ALARM (EMERGENCY)** in ringing screen | Confirm → sound stops and activity closes |
| A6 | Solve all mathematics challenges | Sound stops and activity closes, no further vibration |
| A7 | Snooze once, where allowed | Sound stops and new alarm rings at configured delay |
| A8 | Swipe Anchor out of recent apps after setting alarm | Alarm fires from AlarmManager, subject to OEM restrictions |
| A9 | Restart phone with repeating alarm enabled | Alarm is rescheduled following boot |
| A10 | Disable exact-alarm access | New alarms show scheduling warning instead of a misleading success |
| A11 | Disable full-screen access | Visible alarm notification still has a Solve and STOP action when notifications allowed |
| A12 | Select built-in sound and preview | Selected sound plays, stops after preview ends; scheduled alarm uses the selected sound |
| A13 | Open and close app while alarm is ringing | Stop remains reachable from the notification / Alarms tab |

## Known limits

- **Force Stop** in Android app settings prevents the app from receiving scheduled alarms until reopened. Removing from Recents is different and OEMs may also have task-killer rules.
- Android may prevent full-screen notifications without the required special access. Avoid direct `startActivity()` from background receivers, which is restricted on modern Android; full-screen notifications are the supported route.
- Preview-only tests do not establish sound behavior in Doze, under lockscreen or with battery-optimizer restrictions.
- No guarantee of zero errors is asserted until actual Gradle compilation, installation and all relevant device tests pass.
