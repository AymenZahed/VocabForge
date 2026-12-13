"""SQLite schema. Lists and the quiz are stored as JSON text columns."""

JSON_COLUMNS = ("examples", "synonyms", "antonyms", "quiz")

SCHEMA = """
CREATE TABLE IF NOT EXISTS words (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    word TEXT NOT NULL UNIQUE COLLATE NOCASE,
    phonetic TEXT DEFAULT '',
    part_of_speech TEXT DEFAULT '',
    definition TEXT DEFAULT '',
    source_name TEXT DEFAULT '',
    source_url TEXT DEFAULT '',
    audio_uk TEXT DEFAULT '',
    audio_us TEXT DEFAULT '',
    audio_tts TEXT DEFAULT '',
    audio_license TEXT DEFAULT '',
    examples TEXT DEFAULT '[]',
    synonyms TEXT DEFAULT '[]',
    antonyms TEXT DEFAULT '[]',
    synonym_notes TEXT DEFAULT '',
    image_path TEXT DEFAULT '',
    image_source TEXT DEFAULT '',
    image_license TEXT DEFAULT '',
    image_attribution TEXT DEFAULT '',
    fill_blank TEXT DEFAULT '',
    fill_answer TEXT DEFAULT '',
    quiz TEXT DEFAULT '{}',
    explanation TEXT DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    exported INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS exports (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    filename TEXT NOT NULL,
    words TEXT NOT NULL,          -- JSON list
    include_cloze INTEGER NOT NULL,
    exported_at TEXT NOT NULL
);
"""
