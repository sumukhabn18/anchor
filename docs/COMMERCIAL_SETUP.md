> **v47 update:** Anchor Plus is now a monthly subscription (`anchor_plus_monthly`). The one-time `anchor_pro_lifetime` product below remains supported for existing buyers. Subscription setup steps are in [V47_TRANSFORMATION_REPORT.md, section E](V47_TRANSFORMATION_REPORT.md#e-subscription-readiness-anchor-plus-anchor_plus_monthly).

# Anchor v41 — commercial launch setup (not a deployed service)

## First: install the local v41 APK
Use BUILD_ANCHOR.ps1. It keeps commerce disabled and preserves v39's full features. Version 41 is higher than both v39 and v40. Install over the old app with its original signing certificate. Do not uninstall. Test existing Focus, payment apps, alarms, worlds, and saved data. The source is based on v39; v40's visual redesign is NOT included.

## Commercial product decisions
One application, `com.anchor.focus`, free install plus one non-consumable lifetime product `anchor_pro_lifetime`. Suggested initial price ₹199; select your actual price in Play Console. No hard-coded price in the APK. Set exactly one active **Buy** purchase option, no rent, preorder, multi-quantity or consumable options. The purchase screen refuses ambiguous multiple available offers. Free preserves core tasks, alarms, Focus, Pomodoro, Mindful Pause, all 13 worlds, sound mixing and 3 animated theme choices + original background. Pro unlocks switching to the other 8 themes, four additional quick sound presets and a personal Home line. This is a deliberately conservative initial tier split, NOT a decision to remove previous users' worlds. Previously selected premium themes and saved mixes remain usable. The unconfigured local test build retains all features; no automatic migration from sideloaded free copies to a paid entitlement. Consider a founder discount or grandfather program separately before release. Do not promise all future features forever without defining the product terms.

## Google and Firebase accounts (owner must do these)
1. Create Google Play developer account and merchant payment profile. Create a free Anchor listing using the existing app ID; ensure it is available to your account. Configure Play App Signing with the EXISTING signing identity if you want to update your friends' sideloaded APKs. The upload key may be different from the Play app-signing key; follow the console instructions and keep private keys local. Do not upload the keystore to ChatGPT.
2. Create a **new dedicated Firebase project** (not CampusFlow). Enable email/password sign-in, email verification, password reset, and Firestore in production mode. Register Android app `com.anchor.focus`. Copy the Android App ID, public API key and project ID from Firebase settings. Do not ship service account JSON. Configure authorized domains and email templates. Enable Cloud billing for Cloud Run/Firestore as needed, budget alerts, and quota monitoring (budgets are not hard spend caps).
3. Enable Android Publisher API, Cloud Run, Cloud Build, Artifact Registry, Pub/Sub and Secret Manager. Create dedicated runtime service accounts. Grant only the needed Firestore, Firebase Auth Admin, secret access, and Play Console app-specific purchase/orders permissions. Invite the runtime service account in Play Console Users and permissions; it needs permission to verify and acknowledge purchases. Use attached service accounts / Application Default Credentials, not downloaded keys.
4. Deploy `backend/firestore.rules` ONLY to the dedicated Anchor project: direct mobile access is denied. Backend uses the Admin SDK. No tasks, usage histories or world saves are uploaded. Configure Firestore location and backups according to requirements.

## Separate entitlement signing key
This is NOT your Android release keystore. Generate locally with OpenSSL, keep the private key in Secret Manager, and only distribute the public key.

```sh
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out anchor-entitlement-private.pem
openssl pkey -in anchor-entitlement-private.pem -pubout -outform DER | openssl base64 -A
```
The second command prints the public configuration value. Do not commit the private PEM. Create secret `anchor-entitlement-private` in Secret Manager from that file. Protect and rotate keys deliberately; changing the public key invalidates existing cached proofs until refreshed.

## Deploy Cloud Run services
Source is `backend/` (Node 22, Dockerfile). Run `npm install`, review generated lockfile and dependencies, `npm test`, `npm audit` before deploy. Use the Console or gcloud with a configured Google Cloud project. Deploy two separate services using the same source:

- **anchor-api**: public HTTPS ingress, `ANCHOR_MODE=api`, `GOOGLE_CLOUD_PROJECT=YOUR_PROJECT`, secret env `ANCHOR_SIGNING_PRIVATE_KEY=anchor-entitlement-private:latest`. Also set `ANCHOR_FIREBASE_API_KEY` (public key usable for Identity Toolkit web sign-in, use proper API restrictions), `ANCHOR_SUPPORT_EMAIL`, `ANCHOR_DEVELOPER_NAME`. Protect `/v1/*` through Firebase ID tokens; 12 authenticated calls per account per minute, request size limits, no raw token logs. Start with min instances 0, max instances 3, 512 MiB and 60 s timeout. Add Cloud Armor/API gateway quotas if abused; per-account rate limits don't stop distributed signup/DoS.
- **anchor-rtdn**: private HTTPS ingress accessible by authenticated Pub/Sub push requests, **no unauthenticated invoker**. `ANCHOR_MODE=rtdn`, `GOOGLE_CLOUD_PROJECT=YOUR_PROJECT`. Does not need the private signing secret. Keep the notification endpoint on the private service, not the public API. Private here means IAM-authenticated Cloud Run; Pub/Sub must be able to reach its URL. Grant only the push service account Cloud Run Invoker. Confirm IAM before testing.

Create Pub/Sub topic for Play real-time developer notifications, grant `google-play-developer-notifications@system.gserviceaccount.com` Publisher on that topic, and configure the topic in Play Console to include one-time purchases. Create authenticated push subscription to `https://YOUR_PRIVATE_SERVICE/rtdn` with the push service account. Configure retries/dead-letter monitoring. Test Google Play's test notification. RTDN is treated as a signal to recheck the authoritative Play API; voided purchase events revoke the recorded token. The public service intentionally does not expose RTDN. Set max instance counts and review billing/logs.

## Build commercial AAB
Copy `commerce.example.ps1` to `commerce.local.ps1`. Fill in only the PUBLIC Firebase config, public Cloud Run URL and entitlement public key. Never put private RSA, service account or release passwords in this file. Run `BUILD_PLAY_BUNDLE.ps1` from the extracted project. It prompts for your upload keystore passwords and produces `dist/Anchor.aab`. Confirm AAB signer is the upload key configured in Play. The normal BUILD_ANCHOR.ps1 deliberately disables commerce for local testing. Test commercial AAB via Play internal track; sideloaded/local APK is not a valid end-to-end checkout test. The uploaded bundle must have version code higher than any prior Play release. Test 16 KB alignment and native Filament libraries on Play Console and devices. R8 alone is not a guarantee of anti-tamper protection.

## Test purchase lifecycle
- Sign in, verify email, use Play license testers. Confirm Play-provided localized price appears and a successful purchase creates a server record, is acknowledged, returns a signed proof, and unlocks the listed Pro controls. Never consume the lifetime product.
- Test cancelled and pending payments, insufficient funds, network failure, account mismatch, duplicate token, reinstall/restore with original account, revoked/refunded purchase and duplicate Pub/Sub deliveries. Verify account ownership hash was passed when checkout began. Failed/pending payments must not unlock Pro.
- Proof is signed RSA, scoped to uid/package/product, valid for up to 7 days. Status is rechecked on foreground use at most every six hours per account and on explicit restore. Core works offline indefinitely. An expired proof disables new premium customization until verified; saved worlds/mixes are never removed. Offline revocations are delayed until next verification/expiry. Local clock manipulation and patched APKs are residual risks; consider Play Integrity + server-enforced features later.
- Delete account from Settings or web page. Recent sign-in required (five minutes); sign out/in and retry if needed. Deletion deletes Firebase account, removes raw purchase tokens, retains hashed account/purchase tombstones for reconciliation and anti-replay. Define a legal retention schedule before launch, implement cleanup, and disclose the exact schedule. Purchase restoration after account deletion requires a support-assisted process, not automatic transfer to a new UID. Deletion does not automatically refund Google Play payments.

## Store release gates
Deploy public `/privacy` and `/delete-account` pages from the API with real developer name/support email and test deletion on both mobile and web. The hosted policy is a draft; review actual data processing, cloud logs, retention and API key restrictions. Update the bundled privacy policy and old `site/privacy-policy.html` (historical local-only draft). Complete Data safety and account deletion declarations. Check app blocker/overlay, Usage Access, foreground-service special-use, exact alarm, full-screen intent eligibility and all other Play policy forms. Google Play publishing does not guarantee UPI compatibility. No Accessibility/Reels counter added. Review native 16 KB page size support, Play testing requirements, store assets, content rating and closed-testing results. Crashlytics is intentionally not installed until opt-in/consent and data-safety requirements are decided. No dedicated load balancer/cache/replica needed initially.

Official references:
- https://developer.android.com/google/play/billing/integrate
- https://developer.android.com/google/play/billing/security
- https://developer.android.com/google/play/billing/lifecycle/one-time
- https://developer.android.com/google/play/billing/rtdn-reference
- https://firebase.google.com/docs/auth/android/password-auth
- https://cloud.google.com/run/docs/triggering/pubsub-push

Cloud project, Play listing, real product, signing, purchase/refund, backend deployment and Android device tests remain owner's setup/testing tasks. Do not publish this as a production-ready payment system until all are completed.
