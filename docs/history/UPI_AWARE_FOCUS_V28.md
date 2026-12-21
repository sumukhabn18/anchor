# Anchor v28 — UPI-aware Focus experiment (not payment-certified)

## Why this exists
Anchor v26 Focus used a registered AccessibilityService to block selected apps and count Instagram Reels / YouTube Shorts swipes. Google Pay India may block payments whenever it detects unauthorized apps with enabled Accessibility privileges—even if the payment app itself is excluded. Publishing on Play Store does not guarantee an exemption.

v27 removed app blocking, replacing it with informational GOAL buttons. This is **not** what the user requested.

v28 restores the previous blocked-app selection, optional time limits (while a Focus session is active), and emergency pause. It removes the Accessibility service entirely. Instead, an **explicitly permissioned on-demand foreground service** polls Android Usage Access events for the package name of the current app (not screen text). A temporary Android overlay covers a selected distracting app during an active Focus session. The service never intentionally overlays recognized payment apps, Android settings, dialer, emergency/system apps. GPay, PhonePe, Paytm, BHIM and WhatsApp are protected even if persisted settings previously selected them.

### Important limitations

1. **Google Pay is not guaranteed to accept this configuration.** Google Pay also blocks active display overlays on payment screens. Independent payment-app rules may reject the mere presence of overlay permissions or other devices may interpret state differently.
2. No use of Accessibility in v28 means no reliable Reels/Shorts swipe counts. The old recorded estimates remain visible; new swipe detection is unavailable.
3. Usage Access event detection requires polling, is delayed, and does **not** have Accessibility's enforcement strength. Some devices throttle foreground services or break overlays. Focus could fail open (an app stays usable) or block a selected app briefly after switching.
4. App time limits and blocking are only enforced **during active Focus sessions**, not around the clock.
5. This is an experiment. Google Play may restrict **FOREGROUND_SERVICE_SPECIAL_USE** or overlay-based app blocking pending review and disclosures.
6. UPI app package exclusions are not exhaustive. Users must leave any unlisted banking / payment applications unchecked.

## Device acceptance test

1. Update a previous signed Anchor in-place (keep same signing key). The Android app ID remains `com.anchor.focus`; versionCode is 28.
2. **First revoke Anchor app blocker under Settings → Accessibility → Downloaded apps**, restart, and confirm the old service is no longer listed after updating.
3. With the new Focus timer stopped, confirm **GPay and your other UPI apps work**. If payments are still blocked, disable overlays and follow payment-app support instructions; do not attempt to bypass their security.
4. Turn on **Usage Access** and **Display over other apps** for Anchor (without Accessibility). Do not grant Accessibility.
5. In Anchor Focus → App use, select Instagram or YouTube as blocked. Do not select GPay.
6. Start a 2-minute Focus session; open Instagram. Expected: Anchor interruption overlay appears. Tap **Emergency pause Focus** and verify it disappears; the Focus timer pauses.
7. Resume Focus from Anchor. Open **GPay/PhonePe** (or use the **Pause for payment** notification action first). Expected: no Anchor overlay over payment UI. Try a low-value transaction only if comfortable. If payment is still blocked, **do not continue testing payments with this variant; revoke overlay permission** and use the timer-only / Android Digital Wellbeing variant.
8. Check Focus completion, world points, alarms, widgets and task persistence.
9. Test with the phone locked, screen off, and after an Android battery-optimization period. Strict blocking is not guaranteed on all devices.

## Security and privacy

- No AccessibilityService; no reading payment screen content; no outgoing network request in the guard service.
- No handling of UPI credentials, PIN, transactions or payment intents.
- Guard only runs while a user-initiated Focus timer is active.
- Emergency pause and the notification's **Pause for payment** remove the overlay and stop the guard.
- Original data store and the existing worlds are retained.

## How to build

Put `Anchor_UPI_Guard_v28_Source.zip` and `Anchor_Build_UPI_Guard_v28.ps1` together in the same folder. Run the PowerShell script, using the original signing keystore; never upload that key. The extracted project is located in `C:\Projects\AnchorUPIGuard28\Anchor`. On successful compilation and signing only, the APK will be `dist\Anchor.apk`.
