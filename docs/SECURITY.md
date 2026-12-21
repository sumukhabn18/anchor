# Security / privacy notes

- The app's use of Accessibility and Usage Access is **sensitive**. Grant only after informed consent; Android permissions can be revoked at any time.
- No internet permission or backend is present in this reconstructed source. Avoid adding unreviewed libraries or transmitting private app usage.
- A source-code archive is not a security audit or Google Play approval. Inspect code, test on a spare phone, and review permissions before sharing.
- Manual JSON backups may include personal tasks, study habits, blocked-app names, alarms and time history. Treat as private files; don't put backups in public repositories or support tickets.
- Keep signed release keys outside the project, private and backed up. Don't commit any keystore or secret to GitHub.
- Existing beta builds can have bugs and security flaws. Do not rely on Anchor as the sole emergency alert system or critical alarm.
- Disallow sensitive features by default: blocking and short-video counters require explicit user opt-in and relevant Android permission.

## Anchor Studio 16 changes

- The QR mission uses Google's optional Code Scanner. The `play-services-code-scanner` dependency is client-side and cannot verify real purchases or protect payments.
- Photo challenges retain a local perceptual fingerprint, not the camera image; a perceptual fingerprint is **not** a cryptographic proof of a real-world location.
- Signed APKs prevent unauthorized in-place upgrades under the same package ID, but attackers can repackage apps under different identities; no APK can be made unmodifiable.
- R8 shrinks/obfuscates **release** builds only. Debug builds are not hardened and must never be shared as public final releases.
- The purchase verification server scaffold must not be described as live or as protecting offline World Points. Actual payments remain disabled.
