# Anchor v46 vocabulary notebook

Build the update from this directory with `.\BUILD_ANCHOR.ps1`. Enter the original signing passwords at the hidden prompts. The verified signed update is written to `dist\Anchor.apk`.

Open **Notes** and select a vocabulary notebook. Enter submits the current word and saves its meaning on the same page. The app reuses saved definitions, checks local vocabulary, then uses a free dictionary for new single words. Phrases and dictionary misses use the existing Firebase-authenticated Cloud Run service.

The release package is `com.anchor.focus`, version `46.0.0` (46). Public vocabulary settings ship with the app. The AI provider secret stays in Google Secret Manager. The project settings and commands for live and emulator tests are in [AI vocabulary setup](docs/AI_VOCABULARY_V46.md).
