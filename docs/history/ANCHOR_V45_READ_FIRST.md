# Anchor v45 — Notes Reimagined

## Scope
This release updates **only the Notes and Vocabulary experience** on top of v44 build-fixed.
All 13 realms, the original Home, Focus and UPI-exemption rules, alarms, Sounds, billing infrastructure, and application ID remain unchanged.

## New unified Notes home
- Two prominent creation choices: **Normal note** and **Vocabulary note**.
- Both kinds of notes appear **in the same searchable list**.
- Vocabulary notebooks are green-tinted and display short saved-word previews.
- Long-press any list item for context actions; no constant Manage/PDF toolbar.
- For vocabulary notebooks: Pin/unpin, Archive/unarchive, Rename, Export PDF, Delete (except protected default notebook).
- For regular notes: Pin/unpin, Archive/unarchive, Share, Delete.
- Tap **◉ ANCHOR** to go straight to Home.

## Vocabulary editor
- One vertically scrollable notebook page, not a chat thread with a fixed bottom input.
- Write the next word or expression on the notebook page and **press Enter / Done**.
- Meaning is inserted under the term and saved to your existing SQLite notebook.
- Quick search within a notebook; global search from the combined Notes home.
- Long-press any word definition to edit, copy or delete it.
- Unsaved editor text is kept as a local draft when leaving the screen.
- Entries appear with a short, unobtrusive entrance animation.

## Definition speed and limits
1. Previously verified definitions are reused **immediately**, including across notebooks.
2. Common words and phrases supported by a small built-in dictionary are **instant and offline**.
3. New words not in cache require the public English Dictionary API (subject to internet and service latency).
4. Arbitrary phrases require the optional authenticated Anchor AI backend, configured separately. In the local APK build it is not enabled.
5. A missing definition is labeled **unavailable** rather than fabricated. Long-press to write a manual definition.

The local dictionary contains a curated starter set, not a comprehensive English lexicon. This update does not promise instant definitions of all possible words or phrases. Only the submitted term leaves the phone when an online lookup is required.

## Data compatibility
- Old regular notes remain in `anchor_notebook_v1` SharedPreferences unchanged.
- Vocabulary remains in `anchor_vocabulary_v1.db`; SQLite schema migrates **version 1 to version 2** by adding `pinned`, `archived`, and `updated` notebook fields. Old words and meanings are preserved.
- Existing note IDs and vocab entry IDs remain unchanged.
- All previous saved worlds, Essence, alarms and app settings are left intact.
- Do **not** uninstall Anchor before updating.

## Build from Windows
1. Extract the entire ZIP to a **new** `C:\Projects\Anchor45` folder.
2. Open PowerShell in `C:\Projects\Anchor45\Anchor`.
3. Run `powershell -NoProfile -ExecutionPolicy Bypass -File .\BUILD_ANCHOR.ps1`.
4. Enter the **original** release keystore credentials; never generate a new signing key.
5. After a successful build, the signed APK should be `C:\Projects\Anchor45\Anchor\dist\Anchor.apk`.

## Test on phone
- Create a normal note and a vocabulary notebook; verify both appear in the same list.
- Write `prudent` and press keyboard Enter; check definition shows without an online wait.
- Write a new uncommon word and check network/lookup feedback; do not assume the service always responds instantly.
- Long-press the vocabulary card and export its contents to PDF.
- Search old normal notes, vocabulary notebook titles, a saved term and a term's definition.
- Force-close and reopen; ensure notes, words and unfinished drafts remain.
- Check ◉ ANCHOR returns Home; test keyboard behavior and long-page scrolling.
- Check Focus, UPI app exemptions, alarms, world progression and billing Settings for regressions.

## Verification status
- Java syntax AST checks (85 sources): passed.
- XML parsing and all 13 worlds: passed.
- Unified Notes source-contract checks: passed.
- SQLite v44-to-v45 migration simulation: passed.
- Existing JVM rules tests: passed.
- **Android Gradle compilation, signed APK creation and actual phone behavior: NOT verified in this environment.**

## Avoid unnecessary redesign
This release does not introduce accounts, ads, extra permissions, a new 3D world renderer, new Play Billing configuration, or new app-lock permissions.
