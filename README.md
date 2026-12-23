# Anchor

An offline-first Android app for getting things done: tasks, focus sessions, wake-up alarms with challenges, notes with a vocabulary lab, home-screen widgets, and a 3D world that grows as you focus.

<img src="docs/v47-screens/before_home.png" alt="Anchor home screen" width="280">

## Features

- **Tasks** — due dates, times, priorities, checklists, repeating routines. Completed tasks move to **Done** automatically; long-press (or **Select**) to complete or delete several at once, with undo.
- **Focus** — timed sessions with optional app blocking; focus minutes earn Essence for the world.
- **World** — 13 realms rendered with [Filament](https://github.com/google/filament), each with its own sky, palette and particles, built up district by district.
- **Alarms** — wake-up missions (maths, colour, memory, typing and more), custom sounds, timer and stopwatch.
- **Notes & Vocabulary Lab** — multiline notes and vocabulary notebooks backed by an offline English dictionary (~770k Wiktionary entries + WordNet); optional online AI definitions through your own backend.
- **Widgets** — tasks (with tickable subtask checklists), focus, alarm and timer widgets that update as you work.
- **Planner** — a daily score, top three tasks, a week strip with a day agenda, goals with progress, and a year grid that lights up with every finished task and habit.
- **Habits** — an animated scene that changes with the time of day and blooms as you check in. Build or quit habits anchored to a cue ("after I brush my teeth"), with never-miss-twice chains, decaying momentum, identity votes, best-time and weak-day insights, consistency heatmaps, a graphs page per habit (momentum, weekday, month, time of day), and three widgets.
- **Fully free** — every theme, sound mix and feature is unlocked; there is no paid tier.

Everything is stored on the device. No account is needed.

## Build

Requirements: JDK 17 and the Android SDK (compile/target SDK 36, min SDK 26).

```powershell
.\gradlew.bat assembleDebug
```

The debug APK installs as `com.anchor.focus.studio18`, next to any release install. The offline dictionary is stored zipped in `app/dictionary/english.db.zip` (the raw file is over GitHub's size limit) and is unpacked automatically during the build.

On Windows, build from a folder outside OneDrive; OneDrive locks Gradle's `build/` folder.

### Optional: online AI definitions

Copy `app/vocabulary-public.properties.example` to `app/vocabulary-public.properties` and fill in your own Firebase Android app values and backend URL. The backend is in `backend/` (Node, Cloud Run); see `docs/AI_VOCABULARY_V46.md`. Without the file the app uses the offline dictionary only.

### Release builds

Release signing reads `ANCHOR_KEYSTORE`, `ANCHOR_STORE_PASSWORD`, `ANCHOR_KEY_ALIAS` and `ANCHOR_KEY_PASSWORD` from the environment. Use **your own** keystore. A build signed with a different key is a separate app: it cannot update an installed copy signed by someone else, and the `com.anchor.focus` listing on Google Play belongs to its owner, so publish forks under your own application ID.

## Tests

```powershell
python tools/verify_anchor_v46.py      # static checks (one per release in tools/)
cd backend; node --test                # backend tests
```

JVM tests for the pure-Java logic are in `tests/`.

## Project layout

| Path | Contents |
|---|---|
| `app/` | Android app (Java, programmatic views) |
| `backend/` | Optional vocabulary/entitlement server (Node) |
| `blender/`, `tools/` | Scripts that generate the world models and material atlas |
| `scripts/` | Build, dictionary and test helpers |
| `docs/` | Design notes, privacy policy, store guides; `docs/history/` holds old release notes |

## License

Code: [GPL-3.0](LICENSE). The offline dictionary data keeps its own licenses (Wiktionary content under CC BY-SA 4.0, Princeton WordNet 3.0 license); see `app/src/main/assets/vocabulary/NOTICES.txt`.
