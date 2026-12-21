# Anchor v38 — Aether Crown + readable Focus history

## What's actually new

- Weekly Focus graphs now display **hours and minutes** for seven days and their totals. E.g. 1,525 minutes -> **25h 25m**; 5,915 -> **98h 35m**; 4,894 -> **81h 34m**.
- A 13th, **hidden** realm, **Aether Crown**, combining three themes from the provided images: industrial airship harbor, waterfall cliff kingdoms with copper domes, and golden sky palace with monumental rotating rings.
- Real 3D GLB stage-gated geometry (13 visible construction states, 12 purchases), including multiple animated native glTF groups for flowing water, vapor, lantern drift, flags, ships and rotating rings. Atmosphere is stylized 3D; this does not equal photorealistic film-quality artwork.
- Same Essence income, unchanged original 12-world costs; new realm unlocks only after Infinity Castle's stage 12. The 13-world campaign now includes 156 permanent upgrades.
- Compatible with old 12-entry level/decoration save strings; automatically interprets missing new-world value as zero. The first purchase stores a canonical 13-entry ledger. Backups from earlier v37 remain accepted.
- Existing 12 GLB world assets are **byte-for-byte unchanged** from v37, including the known-good baked-color rendering mode.
- No changes to Focus blocking, alarms, payments/UPI exemptions, audio or Pomodoro.

## Build on Windows

Use the **same original release keystore** as all earlier signed updates. Do not uninstall the current Anchor app; preserve personal app data.

1. Extract this complete source ZIP into a fresh folder, such as `C:\Projects\Anchor38`, so the project is at `C:\Projects\Anchor38\Anchor`.
2. Open PowerShell inside `C:\Projects\Anchor38\Anchor`.
3. Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1`.
4. When prompted, enter the existing keystore and original private-key passwords. Do not send the keystore, passwords or signing environment variables to anyone.
5. The signed APK is created as `dist\Anchor.apk` if compilation/signing succeeds.

If a build fails, share the first compiler or Gradle error from `build-logs`, not the final wrapper exception.

## Testing before sharing to friends

1. Verify update installs over your currently signed Anchor with the same application ID `com.anchor.focus` and **versionCode 38**.
2. Confirm all previous Focus history, Essence, purchases and decorations remain.
3. Open Focus -> Weekly Trends; check card totals and seven bar labels are now hours/minutes.
4. Confirm all 12 existing worlds remain intact and locked previews stay hidden.
5. Confirm the 13th entry is locked until the original 12 are complete; no spoilers from previews.
6. Use a **separate test-data installation** to validate the 13th realm at stages 0, 2, 4, 8 and 12; check that animated entities only appear at their purchased stages. Do not modify your live wallet to test this.
7. Re-test Focus, app blocker, wake alarms, widgets, Pomodoro, Sound Studio and UPI apps on your phone.

## Verification performed here

- 73 Java files parsed; duration chart formatting, economy rules, save migration and selected old-world regression tests pass.
- Every GLB has 13 monotonically increasing visible construction states and 8 decoration gates.
- Aether has baked daylight and moonlight vertex colors and 9+ animated scene channels.
- Source checks confirm original 12 GLB assets remain byte-identical to v37.
- **Full Android Gradle compilation, signing and real-device GPU/audio tests have not been run in this environment.**
