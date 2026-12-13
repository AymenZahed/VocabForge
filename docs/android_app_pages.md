# VocabForge Android app — pages and activities

This document describes every user-facing screen in the Android app, what it contains, what it does, and how the screens connect.

## App structure

VocabForge uses one Android activity:

- `MainActivity` — the only `Activity`; it hosts the entire Jetpack Compose UI.
- `VocabForgeRoot` — applies the saved theme (light, dark, or system).
- `VocabForgeApp` — owns the navigation host and bottom navigation bar.

All “pages” below are Compose destinations, not separate Android activities.

The bottom navigation bar is visible only on the five top-level pages:

1. Home
2. Words
3. Practice
4. Progress
5. Profile

Detail and session pages hide the bottom bar and provide their own back controls.

## Navigation map

| Route | Page | Opened from |
|---|---|---|
| `home` | Home | App start / bottom nav |
| `words` | Words library | Bottom nav |
| `practice` | Practice hub | Bottom nav |
| `progress` | Progress dashboard | Bottom nav |
| `profile` | Profile and settings | Bottom nav |
| `add_word` | Add word | Home, Words |
| `word/{wordId}` | Word detail | Home, Words, Progress |
| `edit_word/{wordId}` | Edit word | Word detail |
| `review` | Flashcard review session | Home, Practice |
| `exercise/{mode}` | Exercise session | Practice |
| `history` | Review history | Progress |

---

## 1. Home

**Purpose:** daily dashboard and fast entry into study.

**Contains:**
- Three summary counters: due reviews, new words, and reviews completed today.
- Daily-goal card with a progress bar and the number of reviews still needed.
- Primary **Start learning** button that opens the review session.
- **Add word** button.
- Recent words list, up to five entries; tapping a word opens word detail.
- “Needs attention” list of difficult/lapsed words, up to five entries.
- Empty states when there are no recent or difficult words.

**What it does:**
- Reads due/new/reviewed counts from the local review tables.
- Reads the daily goal from settings.
- Answers are not entered here; it is a summary and navigation page.
- Works fully offline.

**Notes:**
- If no cards are due, the page says so and suggests adding words or opening Practice.

---

## 2. Words library

**Purpose:** browse, search, filter, sort, and open the personal vocabulary library.

**Contains:**
- Search field for word, definition, or translation.
- Collection chips, including **All** and a **New collection** action.
- CEFR chips: A1, A2, B1, B2, C1, C2.
- Learning-state chips: New, Learning, Review, Relearning.
- Sort chips: A-Z, Recent, Difficulty, Needs work.
- Result list showing matching words, with the word image thumbnail when one exists.
- **Add a word** button.
- Empty state for no words or no search matches.
- **New collection** dialog with a name field.

**What it does:**
- Searches the local database with a short debounce.
- Filters by collection, CEFR level, and learning state.
- Sorts alphabetically, by creation time, difficulty, or lapse count.
- Creates collections from the dialog.
- Opens word detail when a row is tapped.
- Works fully offline.

**Notes:**
- One vocabulary word can have multiple meanings, so the same word may appear more than once in the result list.
- Each row shows the stored image (downloaded file first, remote URL fallback) or the letter tile when no image exists.
- Collection deletion exists in the view model but is not exposed as a button on this page.

---

## 3. Practice hub

**Purpose:** choose a practice activity.

**Contains:**
- **Start flashcard review** button.
- Explanation that spaced retrieval is the core learning loop.
- Cards/buttons for:
  - Adaptive practice
  - Multiple choice
  - Fill in the blank
  - Listening
  - Word matching
  - Sentence construction
  - Pronunciation
  - Collocations
  - In context

**What it does:**
- Opens the scheduled review session.
- Opens an exercise session with the selected mode.
- Adaptive practice uses current per-skill accuracy to choose exercise types.
- Does not change learning data itself; the next session page does that.

---

## 4. Progress dashboard

**Purpose:** show learning behaviour and memory-related metrics.

**Contains:**
- Summary cards: words, accuracy, streak, reviews, due now, retained cards.
- Last 7 days activity chart.
- Monthly review activity chart.
- Vocabulary growth chart.
- Due forecast for the next days.
- Memory-stage counts with progress bars.
- Receptive vs productive accuracy cards.
- Per-skill accuracy bars: recognition, recall, production, listening, pronunciation.
- **View review history** button.
- “Needs attention” list of difficult words.
- Disclaimer that the metrics describe app behaviour, not a clinical memory assessment.

**What it does:**
- Reads review logs, review states, skill progress, and vocabulary creation dates.
- Computes streaks, accuracy, state counts, growth, and due forecasts locally.
- Opens word detail from difficult words.
- Opens review history.
- Works fully offline.

---

## 5. Profile and settings

**Purpose:** configure the app, notifications, scheduling, audio, backend, backup, and data management.

**Contains:**
- Appearance: System, Light, Dark.
- Daily goal chips.
- Session-size chips.
- Reminders:
  - Daily reminder switch.
  - Reminder-hour chips.
  - Due-card notification switch.
  - Streak-encouragement switch.
- Audio and display:
  - Auto-play audio.
  - Show translations.
  - Download media on save.
- Pronunciation accent: UK, US, TTS.
- Scheduling:
  - FSRS-6 or SM-2.
  - Desired retention.
  - New cards per day.
  - Reviews per day.
- Optional backend URL field with Save and Clear.
- Optional AI settings: base URL, model, API key, Save and Clear.
- Backup and data:
  - Last export time.
  - Full `.vocabforge.zip` export with media.
  - JSON export.
  - CSV export.
  - Anki `.apkg` export built on-device.
  - Import ZIP, JSON, or CSV.
- Privacy explanation.
- **Reset learning progress** dialog.
- **Delete all data** dialog.
- Feedback message card after imports, exports, resets, or errors.

**What it does:**
- Persists settings locally with DataStore.
- Schedules or cancels the daily WorkManager reminder.
- Requests notification permission when needed.
- Applies FSRS/SM-2 settings to future scheduling and progress resets.
- Exports/imports through Android’s system document picker.
- Restores media files from ZIP backups.
- Builds Anki `.apkg` decks on-device; uses the configured Python backend instead when one is reachable.
- Deletes vocabulary, collections, review logs, and exercise attempts after confirmation.

**Notes:**
- Existing cards keep the scheduler type saved with them. Reset progress to convert all cards to the currently selected scheduler.
- Anki export works without a backend. AI enrichment works in-app through Profile → AI; the backend is an optional alternative.
- The backend URL can use HTTP because local development cleartext traffic is enabled.

---

## 6. Add word

**Purpose:** create a new word, meaning(s), media reference, collection membership, and learning cards.

**Contains:**
- Word or phrase field.
- Phonetic field.
- **Look up dictionary** and **Look up + AI** buttons.
- Lookup imports every Cambridge meaning for the headword (all parts of speech and definitions).
- **Search images** button with a Wikimedia Commons result picker; the chosen image replaces the current one.
- Lookup warning display.
- One or more meaning forms, each with:
  - Part of speech.
  - Definition.
  - Translation.
  - CEFR level.
  - Example sentence.
  - Example context.
  - Register.
  - Synonyms, antonyms, collocations, and word forms.
  - Source name and source URL.
  - Personal notes.
- **+ Add another meaning** action.
- Learning-card type chips:
  - Recognition
  - Production
  - Cloze
  - Listening
  - Context
- Listening fallback warning when no audio exists.
- Collection picker.
- Validation messages.
- **Save word** button.

**What it does:**
- Saves the word to Room.
- Creates one learning item and initial review state per selected card type.
- Stores multiple meanings and examples.
- Stores lookup-provided media URLs and provenance, including the chosen image.
- Downloads media after saving if auto-download is enabled.
- Adds the word to the selected collection.
- Opens word detail after a successful save.
- Detects duplicate meanings and reports them.
- Dictionary lookup works on-device using Cambridge only (Learner's Dictionary entry first, then full English fallback).
- Synonyms, antonyms and CEFR are read from the selected Cambridge sense; no other lexical source is merged.
- **Look up + AI** fills examples, synonyms, antonyms, register, collocations, word forms and CEFR using the AI settings in Profile (or the optional Python backend when configured).

**Default card types:** Recognition and Production.

**Typical flow:**
1. Enter a word.
2. Optionally look it up.
3. Review or edit the filled fields.
4. Choose card types and collection.
5. Save.

---

## 7. Word detail

**Purpose:** inspect and manage one saved vocabulary entry.

**Contains:**
- Back, Edit, and Delete actions.
- Image (local or remote) with a text fallback.
- Word and phonetic.
- UK audio, US audio, and TTS **Speak** buttons.
- **Download media for offline use** action when media exists.
- All meanings with:
  - Part of speech and CEFR.
  - Definition and translation.
  - Examples.
  - Synonyms, antonyms, collocations, word forms.
  - Register.
  - Source/provenance.
  - Notes.
- Learning-card rows with current state, interval, and enable/disable switch.
- Collection chips that add or remove the word from collections.
- Media download feedback message.
- Delete confirmation dialog.

**What it does:**
- Reads the full word, meanings, examples, media, and card states.
- Plays local audio, remote audio, or fallback TTS.
- Downloads remote media.
- Enables or disables individual card types.
- Adds/removes collection membership.
- Opens the edit page.
- Deletes the word and its cascading learning history after confirmation.

**Notes:**
- Disabling a card type stops it from appearing in scheduled study and exercise selection.
- Deleting a word removes its examples, media, learning items, review states, and review logs by database cascade.

---

## 8. Edit word

**Purpose:** edit the primary fields of an existing word and its first meaning.

**Contains:**
- Word and phonetic.
- Part of speech.
- Definition.
- Translation.
- CEFR level.
- Example.
- Notes.
- Register.
- Synonyms, antonyms, collocations, and word forms.
- Source and source URL.
- Example-context chips.
- Error message area.
- **Save changes** button.

**What it does:**
- Loads the word detail.
- Updates the word, phonetic, and first meaning.
- Replaces the first meaning’s examples with the edited example.
- Keeps the existing content origin/provenance.
- Returns to the previous page after saving.

**Notes:**
- The page currently edits only the first meaning. Use word detail to review all meanings.
- Word and definition are required.

---

## 9. Review session

**Purpose:** perform scheduled spaced-repetition review.

**Contains:**
- Close button.
- Card progress indicator (“Card X of Y”).
- Card-type label and card content.
- Card-specific front:
  - Recognition: word and phonetic.
  - Production: definition/translation prompt.
  - Cloze: example with the target word blanked.
  - Listening: audio play button.
  - Context: example sentence.
- **Listen / Play audio** buttons where relevant.
- **Show answer** button or tappable card.
- Revealed definition, translation, example, synonyms, and collocations.
- Rating buttons: Again, Hard, Good, Easy.
- Session-complete summary with rating counts.
- **Review again** and **Done** actions.
- Error message area.

**What it does:**
- Loads due cards while respecting daily new/review limits and session size.
- Respects disabled card types.
- Reveals answers, plays audio using the preferred accent, accepts a rating, updates FSRS/SM-2 state, writes a review log, and updates skill progress.
- Finishes when the queue is exhausted.
- Works offline.

**Notes:**
- The session prioritizes due cards and mixes new cards with reviews.
- Rating choices affect future due dates.
- The card’s stored scheduler type determines whether FSRS or SM-2 is used for that card.

---

## 10. Exercise session

**Purpose:** practice a specific skill mode or adaptive practice.

**Contains:**
- Mode title.
- Back button.
- Question progress.
- Prompt.
- Mode-specific controls:
  - Multiple choice: option buttons.
  - Fill in the blank: text answer.
  - Listening: audio button and options.
  - Word matching: separate shuffled word and meaning chips.
  - Sentence construction: multi-line free-text field.
  - Pronunciation: model audio, record/stop, play recording, and self-assessment.
  - Collocation: word answer.
  - Context: sentence with options.
- Correct/incorrect feedback card.
- Answer and hint on mistakes.
- Optional **Try again** after a first mistake.
- **Next question** or **Finish**.
- Final score summary and **Practice again**.
- Microphone permission request for pronunciation.

**What it does:**
- Loads recognition cards in random order, then generates exercises.
- Adaptive mode chooses a type from per-skill accuracy, then falls back to overall exercise attempts.
- Records every attempt in `exercise_attempt`, writes a recognition review log, and updates the matching skill.
- Uses audio from local files, remote media, or TTS fallback.
- Saves pronunciation recordings to the app cache for playback.

**Exercise modes:**

| Mode | User task | Scoring |
|---|---|---|
| Multiple choice | Choose the word matching the definition | Exact option match |
| Fill in the blank | Type the missing word | Case-insensitive text match |
| Listening | Hear audio and choose the word | Exact option match |
| Word matching | Pair words with meanings | All pairs must be correct |
| Sentence construction | Write a sentence using the target word | At least four words and contains the target word |
| Pronunciation | Record and compare with model audio | Self-assessment |
| Collocations | Complete a collocation | Case-insensitive text match |
| Context | Choose the word fitting a sentence | Exact option match |
| Adaptive | Mixed exercise types | Depends on selected type |

**Notes:**
- Spelling slips and meaning mix-ups receive different hints where detectable.
- Pronunciation does not use speech recognition; it is self-assessment.
- The page is not a separate activity.

---

## 11. Review history

**Purpose:** inspect past review events.

**Contains:**
- Back button.
- Total recorded review count.
- List of review rows with:
  - Word.
  - Card type.
  - Exercise type.
  - Correct/missed status.
  - Date and time.
  - Response time.
  - Previous learning state.
- Empty state when no reviews exist.

**What it does:**
- Reads review logs joined to the word and learning item.
- Displays newest reviews first.
- Works offline.

---

## Temporary UI elements

These are dialogs or inline states, not full pages:

- New collection dialog.
- Delete-word confirmation.
- Reset-progress confirmation.
- Delete-all-data confirmation.
- Import/export feedback messages.
- Empty-state cards.
- Loading spinners.
- Error and validation messages.
- Microphone and notification permission prompts.

## Offline and backend behaviour

**Works offline:**
- Home
- Words library
- Practice hub
- Progress
- Profile settings
- Add word without lookup
- Word detail
- Edit word
- Review
- Exercises
- Review history
- Local backup and CSV export/import
- Full ZIP backup/restore

**Requires the internet (no backend needed):**
- Dictionary lookup from Add word (Cambridge Learner's Dictionary first, then full English fallback).
- Remote UK/US audio and Wikimedia Commons images.
- Anki `.apkg` export is built on-device and needs no network.

**Requires optional AI configuration:**
- AI-assisted lookup and enrichment (Profile → AI, or the Python backend).

**Requires Android permissions:**
- Internet: dictionary/media lookup and optional backend calls.
- Notifications: study reminders.
- Microphone: pronunciation recording.

## Core data effects

| Action | Data written/changed |
|---|---|
| Save a word | `vocabulary`, `meaning`, `example`, `media`, `collection_word`, `learning_item`, `review_state` |
| Add/edit meaning | `meaning`, `example` |
| Review a card | `review_state`, `review_log`, `skill_progress` |
| Practice an exercise | `exercise_attempt`, `review_log`, `skill_progress` |
| Toggle a card | `learning_item.enabled` |
| Create/delete a collection | `collection`, `collection_word` |
| Reset progress | Clears review states/logs/skills/attempts and recreates initial states |
| Delete all data | Clears vocabulary, collections, review logs, and exercise attempts |
| Export ZIP | Reads all backup tables plus media files |
| Import backup | Replaces backup tables and restores media files |
