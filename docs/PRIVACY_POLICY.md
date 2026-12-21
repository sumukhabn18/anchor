# Anchor Privacy Policy — development draft (review before distribution)

**Effective date:** [FILL RELEASE DATE]
**App:** Anchor (`com.anchor.focus`)
**Developer / contact:** [ADD PUBLIC SUPPORT EMAIL]

## 1. What this app does

Anchor is an Android productivity application that stores tasks, subtasks, study sessions, alarm settings and virtual forest progress locally on your device. It can optionally show app-usage rankings, interrupt user-selected apps during focus sessions, and estimate Instagram Reels/YouTube Shorts scrolling. Counts are **approximate**, not exact view histories.

## 2. Data processed

- **Tasks and schedules:** task titles, notes, subtasks, categories, times, status and completion history are stored locally.
- **Focus and rewards:** session durations, selected focus task and forest reward history are stored locally.
- **Alarm settings:** wake times, repeat schedules, alarm configurations and local comparison fingerprints are stored on this device. Camera photo-matching retains only an approximate 64-bit comparison fingerprint, not the raw picture. QR/barcode alarm matching retains a SHA-256 fingerprint, not the scanned text.
- **Camera/scan missions:** optional Photo missions launch the system camera app, while optional QR missions use the Google Play services Code Scanner module. The scanner module may download through Google Play services. Please review Google Play services' own privacy disclosures before opting in; Anchor itself compares returned values locally.
- **Step missions:** optional motion/step challenges use the device's motion sensors and may request Android's Physical Activity permission. Anchor does not require this permission for ordinary alarms or tasks.
- **Usage Access (optional):** if enabled, Android app usage statistics are read to rank your most-used apps, support local limits and display totals. The app's source contains no network transmission for this feature.
- **App blocking:** Anchor uses optional Usage Access and overlay permissions. The current manifest declares no AccessibilityService.
- **Manual backups:** you can export/restore a JSON file, which may contain the information listed above. You choose where it is saved and whether to share it with any other app or service.

## 3. Where data goes

Vocabulary is stored locally. If a saved or offline definition is unavailable, a free dictionary may receive the term. For AI fallback, Firebase anonymous authentication identifies the installation account. Google Cloud processes the term and optional usage sentence and forwards them to OpenAI. Account identifiers, request identifiers and usage counters support authentication and rate limits. Google Play services may download its barcode scanning module. The free configuration disables purchases. Exported files go to the destination you choose.

## 4. Retention and deletion

App records remain until you edit, archive or delete them in Anchor, or clear Anchor's app data/uninstall the app. You can delete Android app data through System Settings. Manual backup files saved outside the app must be deleted separately from their saved location.

## 5. Permissions and choices

Android allows you to deny/revoke Usage Access, overlay access, Notifications, optional Physical Activity, and special Alarms & reminders access. Core task functionality should remain available without optional usage/accessibility access, but related usage/blocking features will not work.

## 6. Children, security and changes

This app is not designed specifically for children. The developer should maintain reasonable security protections and update this policy before adding cloud sync, advertising, purchases or other data flows. No software or alarm has zero risk of failure.

## 7. Contact

For questions, contact **[ADD SUPPORT EMAIL]**. Replace this placeholder before publishing.

**Draft only:** This policy is based on reviewed source and must be confirmed against the *actual compiled release* and any future third-party SDKs, as well as local legal requirements.
