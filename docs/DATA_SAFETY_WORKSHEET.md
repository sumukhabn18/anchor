# Data Safety worksheet — review before answering Play Console

This is **not** a submitted Data Safety declaration. Reconfirm the exact compiled release, any dependencies added later, and whether data is uploaded or shared before completing Google's questions.

## Data access in the current source

| Data type | Why accessed | Storage / transmission in source | User control |
|---|---|---|---|
| Tasks, subtasks, notes, schedules, completion history | Plan tasks | Local Android SharedPreferences / JSON | Edit, delete, manual export |
| Focus sessions and forest | Timer, progress, rewards | Local | Start/pause/stop; backup |
| App usage history | Rank apps and apply limits | Read locally via Android UsageStatsManager; no network permission | Grant/revoke Usage Access |
| Accessibility events | Selected app blocking, estimated short-video swipes | Transient event processing; short-video aggregate counters stored locally | Grant/revoke Accessibility and opt-in toggles |
| Alarm times and repeat days | Wake alarm scheduling | Local | Edit, disable and delete alarms |
| Manual exported JSON files | Backup/restore | Saved to a location chosen by the user; may include tasks, history, counters, alarm settings | User controls destination and sharing |

## Source checks

- No backend service or account system is included.
- No Google/Firebase analytics SDK is included.
- No `INTERNET` permission in the manifest as shipped.
- No advertisements or Google Play Billing code in current source.
- `android:allowBackup="false"` disables automatic Android app-data backup; manual JSON export remains available.

## Important caveats

- Google may distinguish device **access** from data **collection** or **sharing** in its Data Safety definitions. Answer according to Google's latest form and the actual shipped code.
- Device OS, Play Services and any third-party additions may change the answers. You are accountable for the release data flow.
- A user may intentionally export a private backup to cloud storage or another app. Explain that exported files are under the user's control.
- If you add advertising, cloud sync, crash telemetry, payment providers or AI APIs later, rewrite the privacy policy and Data Safety form before shipping.

Official: https://support.google.com/googleplay/android-developer/answer/9859455
