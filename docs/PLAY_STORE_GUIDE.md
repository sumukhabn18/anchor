# Publish Anchor on Google Play — November 2026

**This project is a beta source archive, not an approved Play Store release.** It requires a successful Gradle build, testing on real phones, accurate privacy/disclosure work, a public privacy URL, store screenshots, an account and Google review.

## 1. Developer account

1. Visit https://play.google.com/console/signup ; Google Play requires the developer to be **18+**.
2. Register a **personal** developer account if building as an individual student. An organization account is optional and has different identity-verification obligations.
3. Pay the **US$25 one-time fee** and complete identity and contact verification.
4. Set a professional public developer name, verified contact email and support contact details. Avoid sharing private information unnecessarily.

Source: https://support.google.com/googleplay/android-developer/answer/6112435

## 2. Important testing rule

For **personal developer accounts created after November 13, 2023**, Google requires a closed test with **at least 12 opted-in testers continuously for 14 days** before you may apply for production access. Google then reviews your application. There is **no guarantee of automatic approval** after 14 days. Internal testing is useful for the first few friends; closed testing is needed for production eligibility.

Source: https://support.google.com/googleplay/android-developer/answer/14151465

## 3. Build prerequisites and bundle

Anchor v9 uses **compileSdk 36, targetSdk 36**, consistent with Google's August 31, 2026 target requirement for new phone apps. It uses AGP 8.10.1, Gradle 8.11.1 and JDK 17. Install Android SDK 36.

Source: https://support.google.com/googleplay/android-developer/answer/11926878

- Complete `docs/RELEASE_SIGNING.md` and build `app-release.aab` via `scripts/build-play-bundle.ps1`.
- An **AAB is for Google Play**, not sideloading to a phone. A signed release **APK** is for direct sharing.
- Enroll in Play App Signing when prompted and preserve your upload key.
- Do not upload a debug APK to a public Play listing.

## 4. Set up Anchor listing

In Play Console: **Create app** → app name **Anchor**, language English, app, free (for now), declarations, store listing.

Complete: app category (Productivity), short and full descriptions, 512px icon, feature graphic, real screenshots, contact/support email and public privacy-policy URL. Use the templates in `docs/STORE_LISTING.md` and `site/privacy-policy.html`. Replace all placeholders accurately before publishing.

## 5. Policies that need careful review

### Accessibility service and usage tracking

Anchor optionally uses Accessibility to interrupt user-selected apps and approximate Reels/Shorts activity. This **does not** make it an `isAccessibilityTool` disability aid. Google requires the Accessibility declaration form, clear in-app prominent disclosure, user consent, correct store listing explanation, and policy compliance. Review app behavior and text on real devices. Never claim exact per-video counting.

Source: https://support.google.com/googleplay/android-developer/answer/10964491

### Usage Access

Anchor requests `PACKAGE_USAGE_STATS` permission for app rankings. Explain why it is needed, how on-device data is used, and how the user can revoke it. Never claim it knows data it cannot measure.

### Alarms and full-screen intent

Anchor uses `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT` and foreground media-playback service for its alarm. Review Google Play's alarms permissions and full-screen intent rules, make the wake-up alarm a genuine prominent feature, and test on locked screens/Do Not Disturb/battery optimization. **Alarm reliability is not guaranteed until verified on your target devices.**

### Privacy policy and Data safety

Publish your app-specific privacy policy at a **public HTTPS web page**, available worldwide without login; provide its URL in Play Console and include accessible policy content in your app. Fill out Data Safety based on the exact release build, not just the example in `docs/DATA_SAFETY_WORKSHEET.md`.

Source: https://support.google.com/googleplay/android-developer/answer/9859455

## 6. Test and submit

1. Run tests in `docs/TEST_PLAN.md` and `docs/RELEASE_CHECKLIST.md`.
2. Create an **internal test** release first and invite 1–5 trusted friends.
3. Fix crashes, widget refreshes, alarm behavior and permissions; increment `versionCode` with every new release.
4. Create a **closed test** release and enroll 12+ people for at least 14 days (for eligible new personal accounts).
5. Apply for production access in Play Console with honest test feedback and evidence.
6. Once approved, create a Production release with your signed AAB, send for review and roll out gradually.

Google may reject or ask for changes even if the source builds. Do not advertise it as certified until accepted.

## 7. Paid features later

Publish as a **free app**, without ads/subscription/purchases at first. A Google Play app can later add in-app products and subscriptions subject to Google Play Billing rules, accurate price disclosures and applicable taxes/merchant setup. Product strategy guidance: `docs/MONETIZATION_LATER.md`. Don't add your own external checkout to unlock in-app digital features without checking current Google Play payments policy.

## Official references

- Play Console: https://play.google.com/console/
- Register developer: https://support.google.com/googleplay/android-developer/answer/6112435
- Testing requirements: https://support.google.com/googleplay/android-developer/answer/14151465
- API level: https://support.google.com/googleplay/android-developer/answer/11926878
- Accessibility API: https://support.google.com/googleplay/android-developer/answer/10964491
- Prepare app for review: https://support.google.com/googleplay/android-developer/answer/9859455
- Release: https://support.google.com/googleplay/android-developer/answer/9859348
