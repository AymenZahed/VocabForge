package com.vocabforge.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class CardType {
    RECOGNITION,
    PRODUCTION,
    CLOZE,
    LISTENING,
    CONTEXT,
}

@Serializable
enum class SkillType {
    RECOGNITION,
    RECALL,
    PRODUCTION,
    LISTENING,
    PRONUNCIATION,
    SPELLING,
}

@Serializable
enum class ExerciseType {
    FLASHCARD,
    MULTIPLE_CHOICE,
    FILL_BLANK,
    WORD_MATCHING,
    SENTENCE_CONSTRUCTION,
    LISTENING,
    PRONUNCIATION,
    COLLOCATION,
    CONTEXTUAL,
    SPELLING,
}

@Serializable
enum class Rating {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

@Serializable
enum class LearningState {
    NEW,
    LEARNING,
    REVIEW,
    RELEARNING,
}

@Serializable
enum class MediaType {
    UK_AUDIO,
    US_AUDIO,
    IMAGE,
    TTS,
}

@Serializable
enum class DownloadState {
    LOCAL,
    REMOTE,
    MISSING,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class ContentOrigin {
    USER,
    DICTIONARY,
    AI,
    BACKEND,
    IMPORTED,
}

@Serializable
enum class ExampleContext {
    GENERAL,
    DEFINITION,
    COLLOCATION,
    IDIOM,
    ACADEMIC,
    NEWS,
    SPOKEN,
    LITERATURE,
    OTHER,
}

@Serializable
enum class PreferredAccent {
    UK,
    US,
    TTS,
}

@Serializable
enum class DictionarySource(val displayName: String) {
    CAMBRIDGE("Cambridge"),
    OXFORD("Oxford"),
}
