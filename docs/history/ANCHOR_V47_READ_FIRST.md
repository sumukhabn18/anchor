# Anchor 47.0.0 — read first

Version `47.0.0` (versionCode 48), package `com.anchor.focus`, signing configuration unchanged.

New in this release: the Tidewater design system (light and dark), a Today home with quick capture, Anchor Plus monthly subscription code (client and backend), World renderer improvements, widget day/night palette, and several reliability fixes.

**Read [docs/V47_TRANSFORMATION_REPORT.md](docs/V47_TRANSFORMATION_REPORT.md) before releasing.** It lists what is verified, what is not, and the external blockers: the OpenAI key in Secret Manager is rejected, and the Plus subscription is untested until it is configured in Play Console.

Build signed as before with `.\BUILD_ANCHOR.ps1` (enter the keystore passwords at the prompts) or `.\BUILD_PLAY_BUNDLE.ps1` for Play.
