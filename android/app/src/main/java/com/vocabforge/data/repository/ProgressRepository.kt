package com.vocabforge.data.repository

import com.vocabforge.data.local.dao.ReviewDao
import com.vocabforge.data.local.dao.SkillDao
import com.vocabforge.data.local.dao.VocabularyDao
import com.vocabforge.data.local.relation.ReviewHistoryRow
import com.vocabforge.domain.model.DailyActivity
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.ProgressOverview
import com.vocabforge.domain.model.ProgressSummary
import com.vocabforge.domain.model.SkillStat
import com.vocabforge.domain.model.SkillType
import com.vocabforge.domain.model.WordSummary
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

@Singleton
class ProgressRepository @Inject constructor(
    private val reviewDao: ReviewDao,
    private val skillDao: SkillDao,
    private val vocabularyDao: VocabularyDao,
    private val clock: Clock,
) {
    /** Number of saved words. One cheap aggregate query. */
    val wordCount: Flow<Int> = vocabularyDao.observeWordCount()

    /**
     * The handful of numbers Home and Practice show. It reads the review log once
     * and skips the charts, the difficult-word join and four queries that
     * [summary] needs, so a tab that only needs a headline stays cheap.
     */
    val overview: Flow<ProgressOverview> = combine(
        vocabularyDao.observeWordCount(),
        reviewDao.observeLogsAscending(),
    ) { wordCount, logs ->
        val zone = ZoneId.systemDefault()
        val today = clock.millis().toLocalDate(zone)
        val reviewDays = HashSet<LocalDate>(logs.size)
        var correct = 0
        logs.forEach { log ->
            reviewDays += log.reviewedAt.toLocalDate(zone)
            if (log.wasCorrect) correct++
        }
        ProgressOverview(
            totalWords = wordCount,
            totalReviews = logs.size,
            accuracyPercent = if (logs.isEmpty()) 0 else (correct * 100) / logs.size,
            streakDays = streak(today, reviewDays),
        )
    }.flowOn(Dispatchers.Default)

    val summary: Flow<ProgressSummary> = combine(
        combine(
            vocabularyDao.observeWordCount(),
            reviewDao.observeLogsAscending(),
            reviewDao.observeAllStates(),
            skillDao.observeAll(),
            vocabularyDao.observeDifficult(5),
        ) { wordCount, logs, states, skills, difficult ->
            BaseProgress(wordCount, logs, states, skills, difficult)
        },
        vocabularyDao.observeCreationTimes(),
    ) { base, creationTimes ->
        buildSummary(base, creationTimes)
    }.flowOn(Dispatchers.Default)

    val history: Flow<List<ReviewHistoryRow>> = reviewDao.observeHistory()

    /**
     * Pure aggregation, off the main thread. Each series is derived from a single
     * pass over its source list: the previous version scanned the whole review log
     * once per day of the weekly, monthly and forecast windows.
     */
    private fun buildSummary(
        base: BaseProgress,
        creationTimes: List<Long>,
    ): ProgressSummary {
        val zone = ZoneId.systemDefault()
        val now = clock.millis()
        val today = now.toLocalDate(zone)
        val logs = base.logs
        val states = base.states

        val reviewsPerDay = HashMap<LocalDate, Int>()
        var correct = 0
        logs.forEach { log ->
            val day = log.reviewedAt.toLocalDate(zone)
            reviewsPerDay[day] = (reviewsPerDay[day] ?: 0) + 1
            if (log.wasCorrect) correct++
        }
        val totalReviews = logs.size

        val skillStats = SkillType.entries.map { skill ->
            var attempts = 0
            var hits = 0
            base.skills.forEach { row ->
                if (row.skillType == skill) {
                    attempts += row.attempts
                    hits += row.correct
                }
            }
            SkillStat(skill = skill, attempts = attempts, correct = hits)
        }.filter { it.attempts > 0 }

        val formatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val weeklyActivity = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            DailyActivity(label = day.format(formatter), count = reviewsPerDay[day] ?: 0)
        }
        val monthlyActivity = (29 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            DailyActivity(label = day.dayOfMonth.toString(), count = reviewsPerDay[day] ?: 0)
        }

        // Vocabulary growth is cumulative, so count once per day and walk forward.
        val createdPerDay = HashMap<LocalDate, Int>()
        creationTimes.forEach { createdAt ->
            val day = createdAt.toLocalDate(zone)
            createdPerDay[day] = (createdPerDay[day] ?: 0) + 1
        }
        val growthWindowStart = today.minusDays(29)
        var savedSoFar = 0
        creationTimes.forEach { createdAt ->
            if (createdAt.toLocalDate(zone).isBefore(growthWindowStart)) savedSoFar++
        }
        val vocabularyGrowth = (29 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            savedSoFar += createdPerDay[day] ?: 0
            DailyActivity(label = day.dayOfMonth.toString(), count = savedSoFar)
        }

        val duePerDay = HashMap<LocalDate, Int>()
        var dueNow = 0
        val stateCounts = HashMap<LearningState, Int>()
        states.forEach { state ->
            if (state.dueAt <= now) dueNow++
            val current = stateCounts[state.state] ?: 0
            stateCounts[state.state] = current + 1
            if (state.state != LearningState.NEW) {
                val day = state.dueAt.toLocalDate(zone)
                duePerDay[day] = (duePerDay[day] ?: 0) + 1
            }
        }
        val dueForecast = (0..7).map { offset ->
            val day = today.plusDays(offset.toLong())
            DailyActivity(label = day.dayOfMonth.toString(), count = duePerDay[day] ?: 0)
        }

        return ProgressSummary(
            totalWords = base.wordCount,
            totalReviews = totalReviews,
            accuracyPercent = if (totalReviews == 0) 0 else (correct * 100) / totalReviews,
            streakDays = streak(today, reviewsPerDay.keys),
            dueNow = dueNow,
            stateCounts = LearningState.entries.associateWith { stateCounts[it] ?: 0 },
            skillStats = skillStats,
            weeklyActivity = weeklyActivity,
            monthlyActivity = monthlyActivity,
            vocabularyGrowth = vocabularyGrowth,
            dueForecast = dueForecast,
            difficultWords = base.difficult.map {
                WordSummary(
                    vocabularyId = it.vocabularyId,
                    meaningId = it.meaningId,
                    word = it.word,
                    phonetic = it.phonetic,
                    partOfSpeech = it.partOfSpeech,
                    definition = it.definition,
                    translation = it.translation,
                    cefrLevel = it.cefrLevel,
                    difficulty = it.difficulty,
                    createdAt = it.createdAt,
                    state = it.state,
                    dueAt = it.dueAt,
                    lapses = it.lapses,
                    imagePath = it.imagePath,
                    imageRemoteUrl = it.imageRemoteUrl,
                )
            },
        )
    }

    private fun streak(today: LocalDate, reviewDays: Set<LocalDate>): Int {
        if (reviewDays.isEmpty()) return 0
        var cursor = if (reviewDays.contains(today)) today else today.minusDays(1)
        var count = 0
        while (reviewDays.contains(cursor)) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }
}

private fun Long.toLocalDate(zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

private data class BaseProgress(
    val wordCount: Int,
    val logs: List<com.vocabforge.data.local.entity.ReviewLogEntity>,
    val states: List<com.vocabforge.data.local.entity.ReviewStateEntity>,
    val skills: List<com.vocabforge.data.local.entity.SkillProgressEntity>,
    val difficult: List<com.vocabforge.data.local.relation.WordListRow>,
)
