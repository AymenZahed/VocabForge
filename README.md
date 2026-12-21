# VocabForge

VocabForge is an **offline-first Android vocabulary app** backed by the existing Python content generator. Enter or look up a word, keep a structured library with audio, images and examples, then review it with spaced retrieval, multiple exercise types and progress analytics.

The original Python tool remains fully usable: it can still build cards, download licensed audio/images, generate AI examples/quizzes and export `.apkg` decks for AnkiDroid. The Android app stores everything locally in Room and never needs an account.

## Setup
```bash
uv sync                      # add --extra tts for the local TTS fallback (pyttsx3; Linux needs espeak-ng)
cp .env.example .env         # set LLM_API_KEY (Gemini key, or point LLM_* at Ollama for free local AI)
uv run vocab-gen             # opens the Streamlit app (Generate is instant; AI content is on demand)
uv run --extra dev pytest    # run tests
```

## Android app
```bash
cd android
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest
```
`sdk.dir` must be set in `android/local.properties`. See `docs/android_app.md` for architecture, features, data model and the optional backend, and `docs/performance_ux_review.md` for how navigation speed and the UI were tuned (transition strategy, blur cost, startup, progress aggregation) plus the recommended next steps.

## Android lookup and optional HTTP backend
Dictionary lookup, UK/US audio and Wikimedia Commons/Openverse images run directly on the phone (Cambridge
Cambridge Learner's Dictionary primary, full English fallback), with every matching
Cambridge meaning, example, CEFR level, synonym and antonym kept per sense. Add word and Anki export work
without a server; Anki `.apkg` packages are also built on-device.

AI enrichment can be configured directly in **Profile → AI** with any OpenAI-compatible base URL,
model and key; the key stays in the app's private preferences. The Python backend remains an optional
alternative:
```bash
pip install -e ".[api]"
uvicorn backend.app:app --host 0.0.0.0 --port 8000
```
Then set the server URL in **Profile → Backend**. No API key is shipped in the APK.

## Layout
| Module | Responsibility |
|---|---|
| `dictionary/` | `DictionaryProvider` interface; Cambridge English (primary, main entry meanings only); Cambridge Learner's Dictionary fallback |
| `pronunciation/` | Download audio once, local TTS fallback |
| `images/` | Wikimedia Commons + Openverse search with licence + attribution |
| `ai/` | Provider interface (Gemini OpenAI-compatible or Interactions API), cached JSON generation, retries, validators |
| `anki/` | genanki model/templates/export (stable GUIDs → re-import updates, not duplicates) |
| `database/` | SQLite schema + repository (only place with SQL) |
| `pipeline.py` | Orchestration; the UI only calls this |
| `ui/app.py` | Streamlit pages: Generate, Library, Export history, Settings |
| `backend/app.py` | Optional FastAPI bridge for Android lookups and media |
| `android/` | Native Kotlin/Compose app: Room, Hilt, DataStore, WorkManager, SM-2 scheduler, exercises, backup |

## Design decisions to review
- **Cambridge is the only source.** `cambridge.py` fetches the Cambridge Learner's Dictionary entry first, then the full English entry as a fallback, caching each page once. It reads only the primary Cambridge dictionary section, avoiding duplicate entries from the American, Business and Essential dictionaries embedded on the same page. It parses all definitions and examples from that primary entry, plus the British (UK) and American (US) pronunciation audio. Cambridge's terms restrict automated extraction and reuse of entries/audio, so treat downloaded data as personal study material and review their terms before sharing decks. The Android app keeps Cambridge CEFR, synonyms and antonyms attached to the exact Cambridge sense; a missing field stays empty rather than mixing meanings or sources.
- **Fill-in-the-blank card is a second template** that Anki only generates when `ClozeSentence` is non-empty; the UI checkbox just blanks that field.
- **AI never silently replaces dictionary definitions.** During normal dictionary lookup it keeps the Cambridge definition and uses it as context; it fills or changes a definition only when the user requests **Lookup + AI** or presses the AI button on that field.
- Image search runs per meaning from Create Word, after the user selects a definition; dictionary lookup no longer attaches an automatic word-level image. When AI is configured it interprets the selected sense into a visual concept, visual description and 3–5 queries, then reviews the top Wikimedia Commons/Openverse candidates against that meaning and rejects weak matches. Without AI, deterministic visual queries and metadata scoring keep search usable. Each meaning offers three icon actions: Classic search (no AI), With AI (meaning-aware interpretation and relevance review), and From phone (device photo picker). Users can edit the visual description, retry, or continue without an image; failures never block saving. Licence/source/attribution are stored and shown with the card. The optional Python backend image search remains legacy word-level and is not used by this flow.
- **Single example on the card** (the first line in the editor); put your favourite first.

## Android features
- Add/edit/delete words with multiple meanings, examples, CEFR level, notes and collections. Dictionary lookup imports all Cambridge meanings for a headword; Add Word and Word Detail collapse each meaning to its image, word, definition and level until expanded. The Words library shows meaning-specific images with a word-level fallback.
- On-device lookup using the same sources as the desktop tool: meanings from the Cambridge Learner's Dictionary entry, then the full English entry when the learner entry is unavailable, and finally a Cambridge spelling-suggestion list when no dictionary has the word (tap a suggestion to look it up). Every definition and example from the primary Cambridge entry is imported; Cambridge CEFR, synonyms and antonyms are parsed per sense, and no non-Cambridge lexical data is merged. Wikimedia audio completes the card, and Create Word searches images for the selected meaning on demand. Optional AI fills examples, register, collocations, word forms, CEFR, synonyms/antonyms and notes through **Lookup + AI** or the AI button on each expanded field. Media can be downloaded for offline use.
- Spaced review: FSRS-6 by default with an SM-2 fallback, configurable retention and daily limits, durable review logs, per-skill progress.
- Exercise modes: multiple choice, fill-in-the-blank, listening, matching, free sentence construction, pronunciation recording/self-assessment, collocations, contextual and adaptive practice.
- Progress: due/new counts, daily goal, streaks, weekly/monthly activity, vocabulary growth, due forecast, receptive/productive skill accuracy, review history and difficult words.
- Backup: full `.vocabforge.zip` export/import with media, JSON and CSV import/export, plus native Anki `.apkg` export.
- Daily WorkManager reminders, dark/light/system theme, configurable session size and daily goal.
- JSON backup format is versioned; Android export schemas live in `android/app/schemas/`.

## Known limitations
- The Android UI and instrumentation tests were compiled, but the authoring environment could not install the APK (MIUI `INSTALL_FAILED_USER_RESTRICTED`) or run an emulator (insufficient disk).
- FSRS-6 is enabled with an SM-2 fallback; existing cards keep the algorithm recorded when they were created. SM-2 is an established baseline, not a claim of scientific optimality.
- Pronunciation uses model audio, microphone recording/playback and self-assessment; no speech recognition scoring.
- Images are shown from Wikimedia/Openverse thumbnail URLs, memory/disk cached and downsampled for list/detail sizes; auto-download is opt-in.
- Cambridge content is for personal study. Review Cambridge's terms before sharing downloaded decks or media.
