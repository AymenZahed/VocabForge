package com.vocabforge.domain.model

import com.vocabforge.domain.scheduler.SchedulerState

data class WordSummary(
    val vocabularyId: Long,
    val meaningId: Long,
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val translation: String,
    val cefrLevel: String,
    val difficulty: Int = 0,
    val createdAt: Long,
    val state: LearningState?,
    val dueAt: Long?,
    val lapses: Int,
    val imagePath: String = "",
    val imageRemoteUrl: String = "",
)

data class WordDetails(
    val vocabularyId: Long,
    val word: String,
    val phonetic: String,
    val difficulty: Int,
    val meanings: List<MeaningDetails>,
    val media: List<MediaItem>,
    val collections: List<String>,
)

data class MeaningDetails(
    val id: Long,
    val partOfSpeech: String,
    val definition: String,
    val translation: String,
    val cefrLevel: String,
    val notes: String,
    val examples: List<String>,
    val exampleDetails: List<ExampleDetails> = emptyList(),
    val register: String = "",
    val definitionLanguage: String = "en",
    val source: String = "",
    val sourceUrl: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val origin: ContentOrigin = ContentOrigin.USER,
    val image: MediaItem? = null,
)

data class ExampleDetails(
    val text: String,
    val translation: String = "",
    val contextType: ExampleContext = ExampleContext.GENERAL,
    val origin: ContentOrigin = ContentOrigin.USER,
)

data class MediaItem(
    val id: Long,
    val meaningId: Long? = null,
    val type: MediaType,
    val remoteUrl: String,
    val localPath: String,
    val downloadState: DownloadState,
    val attribution: String,
    val license: String,
    val altText: String = "",
    val origin: ContentOrigin = ContentOrigin.BACKEND,
)

data class PracticeCard(
    val learningItemId: Long,
    val meaningId: Long,
    val vocabularyId: Long,
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val translation: String,
    val cefrLevel: String,
    val examples: List<String>,
    val cardType: CardType,
    val schedulerState: SchedulerState,
    val media: List<MediaItem> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val enabled: Boolean = true,
)

data class DueSummary(
    val due: Int,
    val learning: Int,
    val newCount: Int,
    val reviewedToday: Int,
)

/**
 * The headline numbers only: what Home and Practice need to draw a strip of stats.
 * Progress keeps the full, chart-sized [ProgressSummary].
 */
data class ProgressOverview(
    val totalWords: Int = 0,
    val totalReviews: Int = 0,
    val accuracyPercent: Int = 0,
    val streakDays: Int = 0,
)

data class ProgressSummary(
    val totalWords: Int,
    val totalReviews: Int,
    val accuracyPercent: Int,
    val streakDays: Int,
    val dueNow: Int,
    val stateCounts: Map<LearningState, Int>,
    val skillStats: List<SkillStat>,
    val weeklyActivity: List<DailyActivity>,
    val monthlyActivity: List<DailyActivity> = emptyList(),
    val vocabularyGrowth: List<DailyActivity> = emptyList(),
    val dueForecast: List<DailyActivity> = emptyList(),
    val difficultWords: List<WordSummary>,
)

data class SkillStat(
    val skill: SkillType,
    val attempts: Int,
    val correct: Int,
) {
    val accuracyPercent: Int
        get() = if (attempts == 0) 0 else (correct * 100) / attempts
}

data class DailyActivity(
    val label: String,
    val count: Int,
)
