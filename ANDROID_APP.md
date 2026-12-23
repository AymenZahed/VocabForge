# VocabForge Android App

VocabForge is an offline-first Android vocabulary study app written in Kotlin and Jetpack Compose. It stores a personal word library locally, schedules reviews with spaced-repetition algorithms, provides multiple practice exercise types, supports dictionary/AI lookup and image search, and includes backup, export, and reminder features.

- **Package / application ID:** `com.vocabforge`
- **UI:** Jetpack Compose + Material 3
- **Language:** Kotlin
- **Minimum Android version:** Android 8.0 (API 26)
- **Target / compile SDK:** API 35
- **Version:** `0.1.0` (`versionCode = 1`)
- **Source root:** `android/app/src/main/java/com/vocabforge/`

## Tech Stack

| Area | Technology |
|---|---|
| UI | Jetpack Compose, Material 3, Material Icons Extended |
| Navigation | Navigation Compose |
| Dependency injection | Hilt (Dagger Hilt) |
| Local database | Room (SQLite), schema version 3 |
| Preferences | DataStore Preferences |
| Background work | WorkManager |
| Async/concurrency | Kotlin Coroutines and Flow |
| Serialization | kotlinx.serialization + JSON |
| Scheduling algorithms | FSRS and SM-2 |
| HTML parsing | Jsoup |
| Networking | `HttpURLConnection` |
| Blur/glass styling | Haze 1.3.1 |
| Testing | JUnit, AndroidX Compose UI Test, Espresso |

## App Startup and Navigation

1. `MainActivity` enables edge-to-edge drawing and sets the Compose content to `VocabForgeRoot()`.
2. `VocabForgeRoot` reads the saved theme mode from `AppViewModel` / `SettingsRepository`, applies `VocabForgeTheme`, briefly shows `VocabForgeSplash` for about 900 ms, then displays `VocabForgeApp()`.
3. `VocabForgeApp` owns the main shell:
   - floating top app bar with logo and **Add word** button,
   - frosted floating bottom navigation bar,
   - Compose `NavHost` for all screens.
4. `VocabForgeNavHost` connects routes defined in `navigation/AppRoutes.kt` and `TopLevelDestination.kt`.

### Main bottom-navigation tabs

| Tab | Route | Main file | Purpose |
|---|---|---|---|
| Home | `home` | `feature/home/HomeScreen.kt` | Due/review summary, daily goal, metrics, recently added words, learning resources |
| My Words | `words` | `feature/library/LibraryScreen.kt` | Search, filter, sort, and browse the saved library |
| Practice | `practice` | `feature/practice/PracticeScreen.kt` | Launch review sessions or specific exercise modes |
| Progress | `progress` | `feature/progress/ProgressScreen.kt` | Vocabulary size, accuracy, streak, activity charts, skill performance |
| Profile | `profile` | `feature/profile/ProfileScreen.kt` | Goals, scheduler, appearance, audio, reminders, backup, privacy |

### Other screens

- `feature/review/ReviewScreen.kt` — flashcard review session with reveal, spelling comparison, audio playback, and Again/Hard/Good/Easy ratings.
- `feature/addword/AddWordScreen.kt` — add a new word with meanings, examples, notes, images, AI/lookup helpers, and media import.
- `feature/editword/EditWordScreen.kt` — edit an existing word and meaning.
- `feature/worddetail/WordDetailScreen.kt` — view word details, meanings, examples, media, and edit/delete actions.
- `feature/exercise/ExerciseSessionScreen.kt` — run a practice exercise session for a selected `ExerciseType`.
- `feature/history/ReviewHistoryScreen.kt` — review history list.
- `feature/settings/SettingsViewModel.kt` — handles settings operations used by the Profile screen.

## Project Structure

```text
android/app/src/main/java/com/vocabforge/
├── MainActivity.kt / VocabForgeApplication.kt / VocabForgeRoot.kt / AppViewModel.kt
├── navigation/
│   ├── VocabForgeApp.kt          # App shell, top/bottom bars, Haze sources
│   ├── VocabForgeNavHost.kt      # All navigation destinations and transitions
│   ├── TopLevelDestination.kt    # Bottom navigation tabs
│   └── AppRoutes.kt              # Route constants/helpers
├── feature/
│   ├── home/ library/ practice/ progress/ profile/
│   ├── addword/ editword/ worddetail/
│   ├── review/ exercise/ history/ settings/
├── domain/
│   ├── model/                    # Domain data classes and enums
│   ├── scheduler/                # FSRS, SM-2, scheduler registry
│   ├── exercise/                 # Exercise generation and spelling diff
│   └── adaptive/                 # Adaptive question-choice logic
├── data/
│   ├── local/                    # Room database, entities, DAOs, migrations, relations
│   ├── repository/               # Word, collection, study, progress repositories
│   ├── remote/                   # Dictionary, backend, AI, image search services
│   ├── media/                    # Audio playback/recording, media downloads/storage
│   ├── backup/                   # JSON/ZIP backup and restore
│   ├── export/                   # Anki `.apkg` export
│   └── preferences/              # DataStore-backed settings
├── di/                           # Hilt modules (AppModule, ImageSearchModule)
├── notifications/                # Notification channels and daily reminder worker
└── ui/
    ├── theme/                    # Colors, typography, shapes, tokens
    ├── SplashScreen.kt
    └── components/               # Reusable cards, glass/glow styles, MediaImage, rows
```

## Architecture Overview

The app follows a layered MVVM-style structure:

- **UI / Feature layer:** Compose screens and Hilt ViewModels. Screens collect `StateFlow` state with `collectAsStateWithLifecycle()` and send user actions to ViewModels.
- **Domain layer:** Pure Kotlin models, enums, schedule calculators, adaptive selection logic, and exercise generation.
- **Data layer:** Repositories coordinate Room DAOs, DataStore, file storage, and remote services.
- **DI layer:** Hilt supplies the database, DAOs, DataStore, repositories, network services, and worker dependencies.

### Local database

Defined in `data/local/VocabForgeDatabase.kt`, version 3. Main tables:

- `vocabulary` — word, phonetic, difficulty, timestamps.
- `meaning` — part of speech, definition, translation, CEFR level, notes, synonyms/antonyms/collocations/word forms, source metadata.
- `example` — example sentences with translations, context type, origin.
- `media` — image/audio URLs, local paths, download state, attribution, license, origin.
- `collection` and `collection_word` — user-created word collections.
- `learning_item` — per-meaning review card types (e.g. recognition).
- `review_state` — current spaced-repetition state.
- `review_log` — every review/attempt record.
- `skill_progress` — accuracy/strength per meaning and skill type.
- `exercise_attempt` — practice attempt history.

Schema migrations live in `data/local/Migrations.kt`; exported Room schemas are under `android/app/schemas/`.

### Settings

`data/preferences/SettingsRepository.kt` stores settings in a Preferences DataStore named `vocabforge_settings`:

- daily goal, session size, daily new/review limits,
- theme mode,
- scheduler type and desired retention,
- reminders and notification options,
- auto-play audio, show translations, auto-download media, preferred accent,
- optional backend URL and AI endpoint/model/key.

## Feature Details

### 1. Home

`HomeViewModel` combines:

- due summary (`StudyRepository.observeDueSummary`),
- recent words,
- difficult words,
- app settings,
- progress summary (`ProgressRepository.summary`).

The Home screen shows a primary action depending on state (review due cards, start practice, or add the first word), a daily goal progress bar, three metric cards, recently added words with images, and a curated list of external learning resources.

### 2. My Words (Library)

- Search across word, definition, and translation.
- Filter by collection, CEFR level (A1–C2), and learning state.
- Sort alphabetically, by recency, difficulty, or lapses.
- Create/delete collections.
- Display word rows with optional thumbnail images via `MediaImage`.
- `LibraryViewModel` debounces search input, queries Room, filters/sorts results, and exposes UI state.

### 3. Add Word / Edit Word

`AddWordScreen` and `AddWordViewModel` support:

- Manual entry of word, phonetic spelling, multiple meanings, examples, notes, CEFR level, synonyms, antonyms, collocations, word forms, and register.
- Dictionary lookup providers (`CambridgeProvider`, `NativeLookupService`, `BackendClient`).
- Optional AI enrichment through `AiEnrichmentService` using an OpenAI-compatible `/chat/completions` endpoint.
- One-request AI field filling for empty fields (`AiFillAllRequest`, `fillEmptyFields`).
- Image search and import from:
  - Wikimedia Commons (`WikimediaCommonsImageProvider`),
  - Google/Bing image search (`GoogleImageProvider`, `GoogleImageSearchService`, `BingImageProvider`),
  - Openverse (`OpenverseImageProvider`).
- Image relevance scoring/filtering and AI-based image relevance checks.
- Selecting an image downloads it locally to app storage and records attribution/license/origin.
- Importing media from the device.

### 4. Review

`ReviewViewModel` and `StudyRepository` implement spaced-repetition review:

- Due/new card selection respecting daily limits and session size.
- Schedulers: FSRS (`FsrsScheduler`) and SM-2 (`Sm2Scheduler`), selected via `SchedulerRegistry`.
- Ratings: `AGAIN`, `HARD`, `GOOD`, `EASY`.
- Updates review state, inserts review logs, and updates skill progress in a single Room transaction.
- Review card shows a masked word/example front, image/definition, typed answer support, reveal state, spelling diff highlighting, audio playback, and rating buttons.
- Records skill progress using skills such as recognition, recall, listening, pronunciation, spelling, production.

### 5. Practice and Exercises

`ExerciseEngine` generates exercises for these `ExerciseType` values:

- Flashcard
- Multiple choice
- Fill in the blank
- Word matching
- Sentence construction
- Listening
- Pronunciation
- Collocation
- Contextual
- Spelling

`ExerciseSessionViewModel` manages session flow, answers, feedback, scoring, and recording attempts via `StudyRepository.recordExercise`. Spelling exercises use `SpellingDiff` to highlight correct/incorrect letters. `AdaptiveEngine` adjusts choice difficulty based on skill/attempt signals.

### 6. Progress

`ProgressRepository.summary` combines vocabulary count, creation times, review logs, review states, skill progress, and difficult words to produce:

- total words,
- total reviews and accuracy percentage,
- streak days,
- due count and state counts,
- skill statistics,
- weekly/monthly activity,
- vocabulary growth,
- due forecast,
- difficult words.

`ProgressScreen` visualizes these with cards, bars, and a small line chart.

### 7. Profile, Backup, Export, and Privacy

The Profile screen exposes settings, scheduler/retention options, reminders, audio/display preferences, AI/backend configuration, and data actions:

- **Full backup with media:** ZIP backup.
- **JSON backup:** portable text backup.
- **Import backup:** restore ZIP, JSON, or CSV.
- **Anki export:** builds a native `.apkg` package using `AnkiExporter`.
- **CSV export:** one meaning per row.
- **Reset learning progress:** clears review states/logs/skills while keeping words.
- **Delete all data:** permanently clears vocabulary, collections, and review records.

Backup logic lives in `data/backup/BackupRepository.kt` and `BackupModels.kt`.

### 8. Notifications

`notifications/ReminderWorker.kt` and `ReminderScheduler` use WorkManager to schedule a daily reminder notification when enabled. `NotificationChannels.create()` registers the notification channel at app startup.

### 9. Media and Audio

- `data/media/AudioPlayer.kt` — playback/download handling for pronunciation audio.
- `data/media/AudioRecorder.kt` — pronunciation recording support.
- `data/media/MediaDownloader.kt` — downloads media files for vocabulary items.
- `data/media/MediaStorage.kt` — local media file management.
- `ui/components/MediaImage.kt` — Compose image component with:
  - in-memory `LruCache`,
  - disk cache under `cacheDir/image_previews`,
  - remote download with timeouts and user-agent handling,
  - sampled bitmap decoding to the requested height.

## Remote Services

Under `data/remote/`:

- `CambridgeProvider` and `NativeLookupService` — dictionary lookup/scraping.
- `BackendClient` — optional custom backend API.
- `AiEnrichmentService` — LLM-based word enrichment and bulk empty-field filling.
- `AiImageRelevanceEvaluator`, `ImageMeaningInterpreter`, `ImageQueryGenerator`, `ImageRelevanceScorer` — image-search query generation, interpretation, and relevance filtering.
- `ImageSearchService`, `MeaningImageSearchService`, `GoogleImageSearchService` — orchestrate multiple providers and fall back/merge results.
- `ImageResultMerger` — deduplicates/merges image candidates.

Network calls use `HttpURLConnection`; request timeouts and retries are handled in the individual services/client helpers.

## Key ViewModel / State Flow Summary

Most screens follow this pattern:

1. ViewModel injects repositories/services with Hilt.
2. Repository exposes a Flow from Room or DataStore.
3. ViewModel converts it to `StateFlow` with `stateIn(viewModelScope, ...)`.
4. Compose screen collects state and renders UI.
5. User actions call ViewModel methods that launch coroutines and write through repositories.

## Build and Run

Requirements:

- Android Studio with Android SDK 35
- JDK 17
- Android device/emulator API 26+

From the `android/` directory:

```bash
./gradlew assembleDebug
```

Install the debug APK:

```bash
./gradlew installDebug
```

Run unit tests:

```bash
./gradlew testDebugUnitTest
```

Run Android lint:

```bash
./gradlew lintDebug
```

The debug APK is produced under `android/app/build/outputs/apk/debug/`.

## Tests

Existing tests under `android/app/src/test/` cover areas such as:

- `domain/scheduler/` — SM-2 and FSRS scheduler behavior.
- `domain/exercise/ExerciseEngineTest.kt` — exercise generation.
- `domain/exercise/SpellingTest.kt` — spelling diff logic.
- `domain/adaptive/AdaptiveEngineTest.kt` — adaptive choice behavior.
- `data/remote/` — dictionary parsing, image-search parsing/fallback behavior.
- `navigation/TopLevelDestinationTest.kt` — destination configuration.

Instrumented navigation test: `android/app/src/androidTest/java/com/vocabforge/MainNavigationTest.kt`.

## Good Places to Start Reading

1. `MainActivity.kt` → `VocabForgeRoot.kt` → `navigation/VocabForgeApp.kt`
2. `navigation/VocabForgeNavHost.kt`
3. `feature/home/HomeScreen.kt` and `HomeViewModel.kt`
4. `domain/model/Enums.kt` and `DomainModels.kt`
5. `data/local/entity/Entities.kt` and `data/local/dao/Daos.kt`
6. `data/repository/StudyRepository.kt`
7. `domain/scheduler/FsrsScheduler.kt` and `Sm2Scheduler.kt`
8. `feature/review/ReviewScreen.kt` and `ReviewViewModel.kt`
9. `feature/addword/AddWordViewModel.kt`
10. `data/remote/ImageSearchService.kt` and `MeaningImageSearchService.kt`

## Notes

- The app is offline-first: words, review state, settings, and media paths are local; internet is used for optional lookup, AI, image search, and media download.
- AI features require an OpenAI-compatible endpoint, model, and API key configured in Profile → Advanced.
- API keys are stored locally in the app's DataStore; do not commit real keys or signing keystores to version control.
- `android/local.properties`, build outputs, `.gradle/`, `.idea/`, and `.kotlin/` are development/IDE files and are not part of the app source.
