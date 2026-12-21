# Anchor 18 — 100-person distribution gate

**Do not distribute the debug APK as the public release.** Debug applications can expose additional developer-only behavior and are not R8-minified by default.

Before sending a link to 100 people:

1. Compile the **release** variant with the same permanent, protected signing key as every future release. Never upload the JKS, passwords, or private service-account credentials to GitHub, chat, or cloud drives shared with testers.
2. Verify `apksigner verify --verbose --print-certs`, SHA-256 checksum and `app/build/outputs/mapping/release/mapping.txt`. Back up the `mapping.txt` privately for crash decoding.
3. Test all nine missions on at least three physical phones, different Android versions, **locked screen**, power-saving modes, reboot, full-screen intent and exact-alarm permissions. Verify default and custom ringtone volume and notification permissions.
4. Test no duplicate snooze, max snoozes, cancelled camera and scanner fallback, background timer, focus-blocking emergency unpause, all widgets, 3D controls, saved purchases and backup/restore.
5. Check App Info permissions and privacy-policy explanation. Keep the Accessibility service user opt-in; do not try to bypass Android or Play Protect restrictions.
6. Have trusted testers run the signed APK and collect errors and crash logs. **Only after a small successful pilot** extend to 100 people.
7. Host the signed APK (not its source and not the keystore) on a trustworthy HTTPS download page / GitHub Releases, and publish the SHA-256 hash and package name alongside it. A download link does not remove Android sideload warnings.
8. For seamless install and updates, prefer Google Play Internal Testing/Closed Testing or public release when you can afford and complete Google Play Console registration and reviews.

**No technical method guarantees a sideloaded APK installs without Android prompts or security checks.** Never ask users to disable Play Protect. The Android permissions for Accessibility, Usage Access and exact alarms will remain necessary for corresponding features regardless of distribution.

The debug package is `com.anchor.focus.studio18`; the intended public package is `com.anchor.focus`. They do not share data automatically. Import from an explicitly exported JSON backup if supported.

No monetization is enabled. Secure purchase validation requires a running backend and additional deployment work.
