# Anchor v39 — Focus dashboard and session accounting

## Changes from v38
- Replaced UsageStats/aggregate bucket totals with a single timestamped foreground timeline clipped to local calendar days and the current time. Screen-off, lock and shutdown events stop counting. Only one foreground launchable app is counted at once. Instagram and YouTube are separate subsets of the same timeline. The screen-time figure is an estimate of foreground app time, NOT an exact Digital Wellbeing reading. Android can omit events and older history, especially after reboot; unobserved days are marked unavailable, and recorded-day totals are labeled. Android 8 devices may have fewer screen events. Multi-window is intentionally single-foreground rather than summing overlapping sessions.
- Replaced three stacked gradient charts with one compact, animated dashboard. Focus, Screen and Social tabs; tap days, read hours/minutes, grid/axis, separate social series; missing history is marked with a dash. Focus analytics is nearer the timer; verbose help moved into dialogs and app rankings are collapsed by default. Active guard status is checked instead of automatically claiming protection.
- Mindful Pause: installed-app picker, faster polling, per-visit countdown and explicit Continue, no inheritance of completed delay after detected app switches or device lock. The delay also applies during a paused Focus session if enabled. App blocker retains payment/system/home exemptions and no Accessibility service. Monitoring is foreground-service/overlay based and is not a system-level launch block. Android can delay or omit foreground events, kill the service, or suppress overlays. Exact pre-launch blocking cannot be promised.
- No automated individual Reels/Shorts view count: Usage Access cannot report these; Accessibility-based heuristics are not accurate view counts and may break payments. No new privacy-sensitive permissions or invented counters.
- All 13 worlds, GLBs, saved economy, alarms, sounds, themes and existing package/signing identity remain unchanged. No spoilers added.

## Build
Extract this complete source into C:\Projects\Anchor39\Anchor and run BUILD_ANCHOR.ps1 in PowerShell. Use original keystore and passwords. Do not uninstall the old app. If a signing password fails, re-enter the correct original store and private-key passwords. Release path dist\Anchor.apk.

## Phone acceptance test
1. Install as update with existing certificate; verify saved focus history, world balance, and alarms.
2. Compare Screen tab today with Digital Wellbeing at the same moment. Compare app-level Instagram and YouTube as well. Differences are expected from OEM definitions and missing events, but no single-day social time can exceed recorded foreground screen time or elapsed day time. Do not expect old raw aggregate totals to be preserved. If retained events are absent, report unavailable, not zero.
3. Tap each chart tab and several days. Check readability at small widths, day labels, hour axes, missing-data marks and motion settings.
4. Enable Mindful Pause, select Instagram/YouTube, choose 20s, grant Usage Access and overlay, ensure visible guard notification. Open Instagram: after detection the shield must block touches, Continue stays disabled for 20s, and only a deliberate Continue reveals the app. Leave to Home, immediately reopen, switch rapidly between selected apps, lock/unlock, start/pause/end Focus, start from widget, and repeat. Check 15s/30s. If the guard is not running, restart it from Focus. Android can still fail to deliver events or permit overlays; do not represent these as verified until tested.
5. Open payment apps and verify no Anchor overlay remains on them. If the payment provider rejects overlay permission, disable it and follow provider guidance rather than bypassing security.
6. Test alarm lock-screen challenges, Pomodoro, sound studio, and existing world rendering. Do not distribute before testing.

## Verification scope
New pure Java timeline tests and visit gate tests, Java syntax and duplicate-method parser, XML and source contracts, and all 13 world asset validators passed. No Android SDK/phone available in this environment; full Gradle compile, release signing and device runtime remain pending.
