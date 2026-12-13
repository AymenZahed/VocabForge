# Phase 0 — Architecture Assessment and Migration Plan

Date: 2026-12-08
Scope: assess the existing `vocabulary-generator` repository, preserve working functionality, and define the path to **VocabForge**, a native offline-first Android vocabulary application.

This document does not implement Android code. It is the Phase 0 deliverable requested before any rewrite.

---

## 1. Existing architecture

### 1.1 What exists today

The repository is a **Python 3.10+ desktop application**, not an Android project.

```
src/vocabulary_generator/
  main.py                    launches Streamlit
  config.py                  .env -> frozen Settings, data directories
  models.py                  Card + Quiz domain models
  pipeline.py                orchestration facade used by the UI
  cache.py                   JSON file cache
  dictionary/
    base.py                  DictionaryProvider, DictionaryEntry, Sense
    cambridge.py             Cambridge Learner's English scraper (primary)
    alternative.py           Free Dictionary API fallback (Wiktionary)
  pronunciation/
    audio_service.py         UK/US audio download, Commons fallback, TTS fallback
    tts_service.py           optional pyttsx3
  images/image_service.py    Wikimedia Commons search + licence/attribution
  ai/
    ai_service.py            LLM provider interface, Gemini + OpenAI-compatible, retry, JSON cache
    example_generator.py     examples, synonyms, fill-blank, explanation
    quiz_generator.py        multiple-choice quiz + validation
  anki/
    deck_generator.py        genanki model/deck/export, stable GUIDs
    templates.py             card templates and CSS
  database/
    models.py                raw SQLite DDL (JSON text columns)
    repository.py            all SQL; Card <-> row mapping
  ui/app.py                  Streamlit pages: Generate, Library, Export history, Settings
```

Runtime flow:

```
Streamlit UI -> Pipeline -> Cambridge/FreeDictionary -> AudioService -> ImageService
                        -> AIService (Gemini/OpenAI-compatible)
                        -> VocabularyRepository (sqlite3)
                        -> genanki export
```

### 1.2 Current capabilities

| Area | Status |
|---|---|
| Dictionary lookup | Cambridge Learner's English primary, Free Dictionary fallback |
| Definitions | Multiple senses available in memory, but only one is saved per word |
| UK/US audio | Downloaded and stored locally; Wikimedia Commons fallback; TTS fallback |
| Images | Wikimedia Commons search, licence + attribution stored |
| AI content | Examples, synonyms/antonyms, fill-blank, quiz, explanation; cached |
| Persistence | Single SQLite `words` table (one row per word) + `exports` |
| Anki export | `.apkg` with fixed model/deck IDs and stable GUIDs |
| Tests | 19 pytest tests (dictionary parsing, AI parsing/retry, repository, Anki); all pass |
| Offline learning | Not applicable: no scheduler, no review system, no mobile app |

### 1.3 Current data model

`words` is a flat table. Lists (`examples`, `synonyms`, `antonyms`) and `quiz` are JSON text. There is a unique case-insensitive `word` column, so the application cannot store two meanings of the same word as separate learning objects. Scheduling, review history, skills, collections and settings do not exist.

The local database currently contains one saved word (`coach`). Media and cache directories contain real generated content.

### 1.4 Reusable components

These are valuable and should be preserved, not rewritten:

1. **Dictionary provider abstraction** and Cambridge/Free Dictionary implementations.
2. **Audio resolution** logic (UK/US download, Commons fallback, TTS fallback).
3. **Image search** with licence and attribution metadata.
4. **AI provider abstraction**, retry/backoff, structured JSON validation, file caching.
5. **AI prompt/validation logic** for examples, synonyms, fill-blank, quiz, explanation.
6. **Anki export** implementation for optional compatibility.
7. **Existing tests** as regression protection.
8. **Existing SQLite content** as seed/import data.

### 1.5 What must change

| Problem | Consequence | Action |
|---|---|---|
| Python desktop UI | Cannot ship as Android app | Build native Compose UI; keep Python as backend |
| No HTTP API | Android cannot reuse services | Add FastAPI wrapper around existing services |
| Flat `words` schema | One meaning per word; no multi-sense learning | New normalized Room schema |
| JSON columns for core data | Hard to query/filter/validate | Proper entities and relations |
| No scheduler | Cannot replace AnkiDroid | Dedicated scheduler module, local review state |
| No exercises | Only static flashcards | Exercise engine + evaluators |
| No skill tracking | No receptive/productive separation | `SkillProgress` per meaning and skill |
| No progress analytics | No retention/weakness data | Review logs + aggregate queries |
| No settings | No goals, accent, theme, limits | DataStore |
| No backup/import/export except Anki | Data lock-in | JSON/CSV backup + restore |
| Desktop file paths | Not portable to Android storage | URI/local-path abstraction + media cache |
| API key in local `.env` | Cannot ship in APK | Keys stay on backend only |

---

## 2. Proposed target architecture

### 2.1 Repository layout

Keep the Python project intact and add an Android project beside it:

```
/                         current Python package (preserved)
  src/vocabulary_generator/    existing services (source of truth for content generation)
  backend/                     new FastAPI adapter reusing vocabulary_generator
  android/                     new Gradle project (VocabForge)
  docs/                        architecture + learning science
  scripts/                     export/migration helpers
```

The existing Streamlit app remains as a development/administration tool until Android reaches parity. It is not part of the Android runtime.

### 2.2 Android module boundaries (Clean Architecture)

```
:app                         NavHost, Hilt aggregation, Material 3 theme, bottom nav
:core:model                  Pure Kotlin domain types; no Android dependencies
:core:database               Room entities, DAOs, migrations, converters
:core:datastore              Preferences DataStore
:core:network                Backend API client (Ktor/Retrofit), DTOs, serialization
:core:media                  Audio playback/recording, image loading, file storage
:core:designsystem           Reusable Compose components and theme tokens
:data                        Repository implementations, mappers, sync/enrichment
:domain                      Use cases, scheduler abstraction, exercise evaluators,
                             adaptive rules, progress calculators (pure Kotlin)
:feature:home                Dashboard
:feature:addword            Add/Edit word flow
:feature:library            My Words, collections, search/filter
:feature:practice           Practice hub + all exercise screens
:feature:progress           Analytics
:feature:profile            Goals, settings, backup/restore
```

Dependency rule:

```
feature -> domain <- data -> core:database / core:network / core:media
app wires everything with Hilt
```

- Composables contain UI only.
- ViewModels own screen state and call use cases.
- Repositories are interfaces in `domain` (or `data` API surface) and implementations live in `data`.
- No SQL in ViewModels, no scheduler code in UI, no Android types in `domain`.

### 2.3 Technology choices

| Concern | Choice | Licence (verify at integration) |
|---|---|---|
| UI | Jetpack Compose, Material 3, Navigation Compose | Apache-2.0 |
| DI | Hilt | Apache-2.0 |
| Async | Coroutines + Flow | Apache-2.0 |
| DB | Room + SQLite, exported schemas, migrations | Apache-2.0 |
| Preferences | DataStore | Apache-2.0 |
| Background | WorkManager | Apache-2.0 |
| Serialization | kotlinx.serialization | Apache-2.0 |
| HTTP | Ktor client or Retrofit/OkHttp | Apache-2.0 |
| Images | Coil | Apache-2.0 |
| Audio playback | AndroidX Media3 (ExoPlayer) | Apache-2.0 |
| Recording | MediaRecorder or AudioRecord (platform) | Android platform |
| Notifications | AndroidX NotificationCompat / WorkManager | Apache-2.0 |

### 2.4 Scheduler

Define a scheduler interface in `:domain`:

```kotlin
interface Scheduler {
    fun initial(now: Instant): ReviewState
    fun review(state: ReviewState, rating: Rating, now: Instant): ReviewResult
    fun dueAt(state: ReviewState): Instant
}
```

Implementations:

- `FsrsScheduler` using a maintained FSRS implementation. Candidates found during Phase 0:
  - `open-spaced-repetition/FSRS-Kotlin` — Kotlin FSRS v6, MIT.
  - `open-spaced-repetition/java-fsrs` — Java FSRS, MIT, Maven Central.
  - `one.felsen.fsrskt` — Kotlin Multiplatform FSRS-6, **GPL-3.0**, avoid unless licensing is acceptable.
- `Sm2Scheduler` — documented SM-2 baseline behind the same interface.

Requirements: inject a `Clock`, store UTC instants, convert to local timezone only for display and day boundaries, handle overdue reviews, keep scheduler deterministic for tests, store only fields the selected algorithm needs. Verify any third-party implementation against published reference cases before relying on it; do not port an unverified algorithm silently.

### 2.5 Local database model (Room)

Recommended normalized schema (adjust names during implementation):

- `vocabulary` — id, word, phonetic, difficulty, createdAt, updatedAt.
- `meaning` — id, vocabularyId, partOfSpeech, definition, definitionLanguage, register, source, sourceUrl.
- `example` — id, meaningId, sentence, translation, contextType, source.
- `media` — id, vocabularyId (or meaningId), mediaType (UK_AUDIO, US_AUDIO, IMAGE, TTS), localPath, sourceUrl, license, attribution, downloadState.
- `collection` — id, name, description.
- `collection_word` — collectionId, vocabularyId (composite PK).
- `learning_item` — id, meaningId, cardType, direction, enabled; one row per scheduled learning activity.
- `review_state` — learningItemId, schedulerType, state (NEW/LEARNING/REVIEW/RELEARNING), dueAt, stability, difficulty, lastReviewedAt, step.
- `review_log` — id, learningItemId, reviewedAt, rating, responseTimeMs, exerciseType, wasCorrect.
- `skill_progress` — meaningId, skillType (RECOGNITION, RECALL, PRODUCTION, LISTENING, PRONUNCIATION), attemptCount, correctCount, lastPracticedAt.
- `exercise_attempt` — id, meaningId, exerciseType, userAnswer, correctAnswer, isCorrect, createdAt.

Use foreign keys, indices on `dueAt`, `vocabularyId`, `meaningId`, and exported Room schema JSON. Prefer explicit migrations; do not use destructive fallback in production. Store one identity per word and multiple meanings/learning items beneath it.

Important refinement: part of speech belongs to a **meaning**, not only the vocabulary, because the same written word can be a verb and a noun. The suggested entity list in the brief places it on `VocabularyEntity`; the implementation should move or duplicate it on `MeaningEntity` to avoid incorrect grouping.

### 2.6 Backend (FastAPI)

Wrap the existing services; do not duplicate them:

```
GET  /health
GET  /words/{word}          dictionary senses, phonetics, media URLs, attribution
POST /enrich                AI examples / synonyms / quiz / explanation (validated, cached)
GET  /images/search?q=
POST /media/tts
POST /export/anki           optional Anki compatibility
```

Rules:

- API credentials live in backend environment only, never in the APK.
- Keep request/response schemas versioned and documented via OpenAPI.
- Return media as download URLs plus licence/attribution; Android stores local copies.
- Cache AI/dictionary results on the backend.
- Android must not require the backend for reviews, saved content, scheduling or exercises.

### 2.7 Offline-first behaviour

- Room is the single source of truth for all learning data.
- Opening, searching, reviewing, scheduling, exercising and analytics work with no network.
- Network is used only to add/enrich new content, fetch media, or optional sync/backup.
- Every content field has an explicit local state; missing audio/image must never block saving.
- Backend responses are persisted before being displayed as saved content.

---

## 3. Migration plan

The guiding rule: **preserve the Python generator and its data; add Android as a consumer.**

1. **Freeze current behaviour**
   - Keep the 19 tests passing.
   - Add characterization tests for Cambridge parsing, audio fallback, and Anki export before refactoring.

2. **Extract the HTTP boundary**
   - Add `backend/` FastAPI app importing the existing package.
   - Add endpoints and contract tests.
   - Do not move or rewrite provider logic.

3. **Create a portable export**
   - Add a script that reads `data/vocabulary.db` and emits `vocabforge-export.json`:
     word, phonetic, POS, definition, source, examples, synonyms, antonyms, quiz,
     media file references, licences, timestamps.
   - Map the flat row to one `vocabulary` + one `meaning` because the old model cannot
     express multiple meanings. Flag multi-sense words for manual review.

4. **Scaffold Android**
   - Gradle + version catalog, Compose, Hilt, Navigation, Room, DataStore.
   - Bottom navigation: Home | My Words | Practice | Progress | Profile.
   - Running app with empty-state screens before data work.

5. **Port the data layer**
   - Room entities/DAOs, repository interfaces, mappers from the export DTO.
   - Import the JSON export, copy/re-fetch media, verify counts and attributions.

6. **Port learning systems** in the phase order below.
   - The scheduler and exercise evaluators are pure Kotlin and unit-tested before UI.

7. **Retire nothing early**
   - Keep Streamlit, CLI and `.apkg` export until Android has equivalent functionality.
   - Remove Python parts only after explicit sign-off.

---

## 4. Development roadmap

| Phase | Deliverable | Main work | Exit criteria |
|---|---|---|---|
| 0 | This assessment + learning science doc | Audit, API contract, schema plan | Approved plan |
| 1 | Running Android app | Gradle, Compose, Hilt, NavHost, theme, bottom nav | App launches, navigates |
| 2 | Offline data layer | Room entities/DAOs/migrations, DataStore, repositories | Persist + restart works |
| 3 | Vocabulary management | Add/Edit word, My Words, search/filter, collections, backend enrichment | Full library usable |
| 4 | Media | Audio download/playback, image loading/caching, missing-media states | Offline media works |
| 5 | Flashcards | Card variants, reveal, Again/Hard/Good/Easy, review log | Review flow usable |
| 6 | Spaced repetition | Scheduler interface, FSRS (or SM-2), due selection, states, tests | Deterministic scheduling tests pass |
| 7 | Exercises | MC, fill-blank, matching, recall, sentence, listening, contextual, collocations | All modes usable offline |
| 8 | Adaptive practice | Skill tracking, weak-skill rules, recommendations | Adaptive selection tested |
| 9 | Progress | Dashboard, retention, weekly/monthly, per-skill stats | Metrics match logs |
| 10 | Final features | Notifications, backup/restore, JSON/CSV import/export, optional Anki | End-to-end daily use |
| 11 | QA | Unit/integration/UI/offline/migration/performance tests | Stable personal daily driver |

### Phase 1 file expectation

```
android/settings.gradle.kts
android/build.gradle.kts
android/gradle/libs.versions.toml
android/app/build.gradle.kts
android/app/src/main/AndroidManifest.xml
android/app/src/main/java/.../VocabForgeApp.kt
android/app/src/main/java/.../MainActivity.kt
android/app/src/main/java/.../navigation/VocabForgeNavHost.kt
android/app/src/main/java/.../ui/theme/...
android/app/src/main/java/.../feature/home/HomeScreen.kt
android/app/src/main/java/.../feature/library/LibraryScreen.kt
android/app/src/main/java/.../feature/practice/PracticeScreen.kt
android/app/src/main/java/.../feature/progress/ProgressScreen.kt
android/app/src/main/java/.../feature/profile/ProfileScreen.kt
```

---

## 5. Testing strategy

| Layer | Tests |
|---|---|
| Domain | Scheduler ratings/states/overdue/timezone/DST, exercise evaluators, adaptive rules, progress math |
| Data | DAO queries, relations, cascade/FK, migrations, import/export round-trip |
| Network | Backend contract tests with recorded fixtures; error/timeout handling |
| Media | Audio file resolution, missing media, attribution persistence |
| UI | Navigation, add/edit, review reveal/ratings, exercise feedback, empty states |
| Offline | Instrumented test with network disabled: review, exercise, scheduling, analytics |
| Learning system | Correct/incorrect logging, corrective feedback, separate skill updates, scheduler responses |

Do not report a phase complete unless its tests have actually run. Keep scheduler tests independent of Android framework classes.

---

## 6. Risks and open decisions

1. **Licensing and terms** — Cambridge content/audio and Wikimedia results carry attribution and reuse limits. Store attribution and make sharing/export explicit. The current Cambridge scraper is appropriate for personal use; review before distribution.
2. **FSRS implementation maturity** — Prefer a maintained MIT implementation; validate against reference cases. Keep SM-2 fallback.
3. **Pronunciation assessment** — Reliable automatic scoring is hard. Ship recording/playback first; only add assessment if a trustworthy solution is chosen, and label uncertainty.
4. **Scope** — The brief spans a full app. Enforce one phase at a time and keep the app usable after each phase.
5. **Backend optionality** — Reviews must never depend on it. Treat enrichment as an optional online action.
6. **Data migration** — The old flat schema cannot represent multiple meanings. Import conservatively and flag ambiguous words.
7. **Android storage/background limits** — Prefer app-private storage, scoped media access, and WorkManager constraints; no always-on network requirement.

## 7. Immediate next step

Phase 1 only: scaffold the Android project with Compose, Hilt, Navigation and the five bottom-navigation destinations, then run the build and a smoke test. No scheduling or exercise logic before the data layer exists.

Learning-science documentation requested by the brief lives in `docs/learning_science.md`.
