# VocabForge Android app

## Goals
- Offline-first: all words, review states, logs and media references live on the device.
- Local-first privacy: no account and no API key in the APK. The optional backend is user-configured.
- Retrieval practice with spaced review as the core; exercises broaden retrieval conditions.
- Preserve the Python generator and Anki export while adding a native mobile experience.

## Build
```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
# optional, requires a working device/emulator:
./gradlew :app:connectedDebugAndroidTest
```
Requirements: JDK 17+ (project verified with JDK 21), Android SDK 35, `local.properties` with `sdk.dir`.
The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

## Architecture
| Layer | Responsibility |
|---|---|
| `domain/model` | Enums, UI-facing models, add-word inputs |
| `domain/scheduler` | `Scheduler` interface, `FsrsScheduler`, `Sm2Scheduler` |
| `domain/exercise` | Exercise model/generation/scoring |
| `domain/adaptive` | Chooses exercise type from recent accuracy |
| `data/local` | Room entities, DAOs, relations, converters, database |
| `data/repository` | Word, collection, study, progress, backup orchestration |
| `data/media` | File storage, media download, audio/TTS playback |
| `data/remote` | Optional FastAPI lookup client |
| `data/preferences` | DataStore settings |
| `feature/*` | Compose screens + Hilt ViewModels |
| `notifications` | Daily WorkManager reminder + channel |
| `navigation` | Bottom navigation and detail routes |

## Data model
Normalized Room schema:
- `vocabulary` (unique word, phonetic, difficulty, timestamps)
- `meaning` (part of speech, definition, translation, CEFR, notes, register, source, synonyms/antonyms/collocations/word forms) → `vocabulary`
- `example` → `meaning`
- `media` (UK/US/TTS audio, per-meaning or word-level image; remote URL, local path, download state, attribution, licence) → `vocabulary`, optional `meaning`
- `collection` and `collection_word` join table
- `learning_item` (card type per meaning)
- `review_state` (scheduler type, state, due date, interval, ease, repetitions, lapses, step, FSRS stability/difficulty)
- `review_log` (rating, exercise type, correctness, response time, previous state)
- `skill_progress` (recognition/recall/production/listening/pronunciation attempts and strength)
- `exercise_attempt` (answers + correctness)

Adding a word creates one recognition learning item and an initial due state. Other card types and exercise skills are supported by the schema and exercise engine.

## Scheduling
FSRS-6 is the default (`io.github.open-spaced-repetition:fsrs`) with configurable desired retention, learning/relearning steps and a maximum interval. `Sm2Scheduler` remains available as a fallback. The scheduler type and FSRS memory state are persisted per learning item; existing cards keep the algorithm they were created with until progress is reset.

## Exercises
- Multiple choice, word matching, fill-in-the-blank, listening, free sentence construction, pronunciation recording/self-assessment, collocations and contextual retrieval.
- Adaptive practice selects a type from per-skill attempts/correct counts:
  - no attempts → recognition; low accuracy → recognition;
  - medium → fill-in/context; higher → listening/matching;
  - strong with ≥5 attempts → production/pronunciation.
- All attempts update `exercise_attempt`, `review_log` and per-skill accuracy.

## Backup
- Full ZIP export contains all tables, a format version and media bytes; import restores media files and rewrites local paths.
- JSON export/import remains available for data-only backups.
- CSV export writes one row per meaning with advanced lexical fields.
- CSV import accepts an optional header and creates one meaning per row.
- Anki `.apkg` export is generated on-device (SQLite collection + media zip) from the phone's vocabulary.
- Files are written/read through `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`, so no storage permission is required.

## Reminders
WorkManager schedules a unique periodic worker at the selected local hour. It honours the due-card/streak notification settings, checks the due count and posts only when cards are due and notification permission is granted.

## Optional backend API
```bash
pip install -e ".[api]"
uvicorn backend.app:app --host 0.0.0.0 --port 8000
```
- `GET /health`
- `POST /api/v1/lookup` with `{ "word": "coach", "generate_ai": false, "include_image": false }`
- `GET /api/v1/words?query=`
- `DELETE /api/v1/words/{word}`
- `POST /api/v1/export/anki` with `{ "deck_name": "VocabForge", "words": [...] }`
- Static media at `/media/audio/...` and `/media/images/...`
- CORS defaults to localhost; set `VOCABFORGE_CORS_ORIGINS` for other web clients.

The backend remains optional. Without it, lookup runs on-device with the same provider order as the desktop pipeline: the Cambridge Learner's Dictionary entry, then the full English dictionary section (`/dictionary/english/`) when the learner entry is unavailable, and finally Cambridge English spelling suggestions from `/spellcheck/english/` when no source has the word (shown as tappable “Did you mean…” chips); Wikimedia Commons audio fallback and on-demand Wikimedia Commons + Openverse image search; Anki export is built locally. No API key is embedded in the APK. Every definition and example from the primary entry is imported; embedded American/Business/Essential dictionary duplicates are excluded. Cambridge CEFR is parsed from each sense's `.def-info .epp-xref`, and Cambridge `Synonyms`/`Synonym`/`Opposite` cross-references are attached to the same sense; sense-body-level references apply only to the first definition in that sense. No non-Cambridge lexical data is merged, so synonyms/antonyms cannot leak in from another source. Dictionary lookup no longer attaches an automatic image; Create Word searches a different image for each meaning using that definition as context. With AI configured, the selected sense is interpreted into a structured visual concept, visual description and 3–5 queries, then up to 10 top Wikimedia Commons/Openverse candidates are reviewed in one AI relevance pass against that meaning. Weak or ambiguous matches are rejected rather than shown. Each meaning exposes three icon actions: Classic search (heuristic queries without AI), With AI (meaning interpretation plus candidate review) and From phone (the Android photo picker, copied into app storage so the local image survives). The user can edit the visual description, retry, or continue without an image. Without AI, deterministic visual queries and metadata scoring provide a local fallback. Provider failures are isolated, duplicate URLs are merged by confidence, and licence/source/attribution are saved with the image. Add Word and Word Detail collapse each meaning to its image, word, definition and level with an expand control; list images prefer the meaning image and fall back to a word-level image. Thumbnail URLs are memory/disk cached and downsampled.

With a backend configured, `POST /api/v1/lookup` returns a `meanings` array containing every parsed sense (part of speech, definition, examples, CEFR, synonyms, antonyms and per-sense source). The original single-meaning fields remain for compatibility; Android maps `meanings` when present and falls back to the legacy fields for older servers.

AI enrichment can also run entirely in-app: **Profile → AI** accepts any OpenAI-compatible base URL, model and API key, and **Lookup + AI** fills examples, synonyms, antonyms, register, collocations, word forms and CEFR. Every editable meaning field also has an AI fill button (phonetic, part of speech, definition, translation, CEFR, example, register, synonyms, antonyms, collocations, word forms and notes); the request includes the word, part of speech, selected definition, current field value and other meanings to avoid. Translation uses the device locale as the target language. The key is stored in the app's private DataStore. With a backend configured, its response is mapped to `NewWordInput` and can provide AI sections through the existing Python pipeline.

## Verified
- `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` must pass after image-search changes. Tests cover coach, bank, bat, bark, light and spring meanings, meaning parsing, AI verdict parsing, user visual-description overrides, relevance rejection, dedupe and provider-failure isolation.
- Cambridge parser tests cover all examples per sense, including the hidden “More examples” accordion, multiple def-blocks in one sense, per-sense CEFR (`A2`/`B1`/`B2`), `Synonyms`/`Synonym` and `Opposite` references, sense-body-level synonyms attaching only to the first definition, English fallback and spelling suggestions.
- Live Cambridge HTML inspection confirmed per-sense CEFR inside `.def-info`, synonym/opposite cross-reference blocks in English entries, and all matching definitions/examples. The same cached pages produce 19 English senses for `coach` (4 learner), 22 for `bank` (6 learner) and 54 for `run` (12 learner), with 17/126/151 examples respectively.
- Python `py_compile` passed for `base.py`, `cambridge.py` and `backend/app.py`; manual parser checks on cached HTML verified English-first parsing, all examples, and per-sense CEFR/synonyms/antonyms.
- Cambridge English spelling suggestions are parsed from the spellcheck page for misspellings such as `wintertim` → `wintertime` and `accomodation` → `accommodation`, with the typed word excluded.
- Cambridge English fallback parses words missing from the learner dictionary, e.g. `wintertime` → “the season of winter” with source `Cambridge Dictionary`.
- Python tests were not rerun: the current `.venv` has neither `pytest` nor `fastapi`, so pytest and the FastAPI `meanings` response could not be executed. The serialization logic was compile-checked only.

## Not verified / limitations
- UI instrumentation tests could not be executed: the connected phone rejected installs (`INSTALL_FAILED_USER_RESTRICTED`) and the emulator could not start on the available disk space.
- No speech-recognition scoring; pronunciation is a self-assessment flow.
- Cloud sync and multi-device merge are not implemented.
- Auto-download media respects the profile setting, but remote images are also loaded on demand when viewed.
- The native Anki `.apkg` export has not been opened in AnkiDroid on a device yet.
- `usesCleartextTraffic` is enabled for local development backends. Use HTTPS and remove it for production.
