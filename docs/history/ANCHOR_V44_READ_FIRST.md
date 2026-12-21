# Anchor — Notes and Vocabulary Lab

This is the complete Android source built on the v43 project. It is not a patch or a signed APK.

## What changed

- **Normal Notes** — original saved notes retained in `anchor_notebook_v1` SharedPreferences; full-height independent scrolling editor; 650 ms debounced autosave; pin, archive, search title/body, share text, and word-count indicator. The editor resizes for the keyboard.
- **Vocabulary Lab** — a separate native Java screen linked from Notes, with multiple named notebooks, chat-style term/definition bubbles, Enter-to-define, search within one or across all notebooks, rename/delete notebooks, manually correct definitions, and PDF export. It uses its own SQLite database, `anchor_vocabulary_v1.db`.
- **Vocabulary PDF** — multi-page A4 export using `android.graphics.pdf.PdfDocument` and Android's system document picker, no broad storage permission or cloud dependency.
- **Navigation** — tap the `◉ ANCHOR` logo in Notes or Vocabulary Lab to return directly to Home; the logo is also used in the Theme, Alarm, and Pro screens.
- **Backend** — optional `/v1/define` endpoint, authenticated via the existing Firebase ID token, with a daily per-account quota and the Gemini API key held **only** on the server. Existing payment endpoints are unchanged.

## Actual lookup capabilities

**Without commercial/cloud configuration:** words and phrases are sent on demand to `https://api.dictionaryapi.dev` for dictionary lookups. This free service primarily covers English dictionary entries; some slang, specialist words, and idioms may not be found. A missing definition is explicitly marked. Manual definitions can be written and saved, including entirely offline.

**With a configured commercial API:** signing in with a Firebase-authenticated, email-verified account lets Vocabulary Lab call `POST /v1/define`. The backend sends only the submitted term to the configured Gemini model. It returns a brief definition and optional usage example. The mobile APK contains no Gemini API secret. AI-generated meanings are fallible and should be checked when important. There is no claim of guaranteed coverage for literally every word or phrase.

To enable AI lookups in an existing deployed Anchor Cloud Run API:
1. Deploy the updated `backend` directory using the existing `docs/COMMERCIAL_SETUP.md` instructions.
2. Set `ANCHOR_GEMINI_API_KEY` as a **secret** in Cloud Run, not in `app/build.gradle`, source files or Play Console metadata.
3. Optionally set `ANCHOR_LEXICON_MODEL` to a currently available text model compatible with `generateContent` (example: `gemini-2.5-flash`). Confirm model availability in your API account.
4. Optionally set `ANCHOR_LEXICON_DAILY_LIMIT` (default: 40 per authenticated account per day, server-side, capped at 500). Existing per-minute limit also applies.
5. Build the commercial app with the existing public `ANCHOR_API_URL`/Firebase configuration (see `BUILD_PLAY_BUNDLE.ps1`); test real authenticated definitions and provider quotas in Play internal testing.

The local signing script `BUILD_ANCHOR.ps1` sets `ANCHOR_COMMERCE_ENABLED=false`, so **AI backend calls are disabled in that build**, while the public dictionary lookup and manual definitions still work. No user login is needed for ordinary Notes.

## Security and privacy

- Normal notes, private draft contents and saved vocabulary are not uploaded to the Anchor backend.
- Pressing Define sends the submitted text to the public dictionary service or, once configured, the Anchor AI backend and its third-party AI provider. Do not submit passwords, bank details or other secrets.
- PDF export uses Android's document picker; the user selects where to save the file.
- No new Android permissions were requested. The existing app data remains intact when updating with the same app ID and signing certificate.
- **Do not uninstall** your existing Anchor installation: local notes and vocabulary may be lost because the manifest currently disables Android backups.
- This source ZIP does not contain your device's saved notes and does not contain signing keystores or API secrets.

## Install on Windows

1. Extract this ZIP into `C:\Projects\Anchor44` so that `C:\Projects\Anchor44\Anchor\BUILD_ANCHOR.ps1` exists.
2. Open PowerShell in `C:\Projects\Anchor44\Anchor`.
3. Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1`.
4. Use your **existing original** Anchor signing credentials. Never generate a replacement keystore for an update.
5. If signing and compilation succeed, the APK is at `dist\Anchor.apk`.
6. Install over existing Anchor (do **not** uninstall). Test notes from v43, screenshots of the full keyboard, large scrolling documents, new notebooks, Enter-to-define, search, PDF export and Home logo.

## Quality gates

Available source and JVM checks have passed, but **Android Gradle compilation and physical phone tests have not been run in this environment**. A source-level parse is not a runtime test. Validate the backend's actual Gemini integration, networking under poor coverage, and PDF formatting for your scripts/languages before releasing to friends or Play Store.

## Other Anchor functionality

All 13 world GLBs, Focus/UPI guard and alarm code, Pomodoro, Sound Studio, payment verification, and original application ID remain included. The release does not attempt to redesign those systems.
