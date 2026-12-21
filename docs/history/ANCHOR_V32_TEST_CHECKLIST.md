# Anchor v32 acceptance checklist

**Installation and preservation**
- Compile with Android SDK Platform 36 / Java 17, sign with the SAME original release certificate.
- Update the existing Anchor in place. Never uninstall a working version just to overcome a signature mismatch.
- Confirm tasks, active alarms, focus history, saved Essence and World levels are unchanged.

**Focus warning**
- Start Focus, select Instagram to block, open Instagram.
- The blocker attempts to send Home immediately; a small reminder should stay on the launcher for about **10 seconds**.
- Open GPay during Focus and confirm there is NO Anchor overlay over it. Test payments separately; compatibility is not guaranteed.

**Mindful Pause**
- Without a Focus session, opt in under Focus > Mindful Pause.
- Select Instagram in its separate app list and choose 15 seconds.
- Open Instagram: the animated sand hourglass and breathing prompts appear; Continue remains disabled for 15 seconds.
- Tap Continue; only that single foreground visit is allowed. Leave and reopen to check the delay triggers again.
- Try the "Go back" action. Test 20 and 30 seconds. Disable the mode and verify the persistent notification is gone.
- Disable overlay permission if your UPI app signals a safety problem. Never try to override the payment provider's security controls.

**Pomodoro**
- Open Focus > Pomodoro Studio, pick Classic / Deep Work / Ultradian, verify intervals.
- Customize work, short and long break; verify settings persist on return.
- Start a 1-minute custom work interval, finish normally, verify Focus credit is awarded once.
- Start a break, lock the screen, reopen; confirm the stored deadline (and notification when allowed).
- Cancel a work interval and verify that no Essence is awarded.

**Sound Studio**
- Open Focus > Sound Studio, choose Study and start playback.
- Mix rain and forest independently; verify the audio changes.
- Lock phone and verify playback continues with an ongoing Android notification.
- Stop from the notification; test lowering phone volume and an incoming call. Audio focus interruptions should stop the service.

**Known restrictions**
- Non-Accessibility Usage Access only notices foreground apps *after* they are opened.
- Mindful Pause can be delayed by Android background service restrictions or killed by battery optimization.
- Payment apps can block overlays because of permissions alone, even if payment apps are whitelisted.
- No real-device or signed APK tests could be run in the source-build environment.
