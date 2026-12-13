package com.vocabforge.data.repository

import com.vocabforge.data.local.dao.ReviewDao
import com.vocabforge.data.local.dao.SkillDao
import com.vocabforge.data.local.dao.VocabularyDao
import com.vocabforge.domain.model.DailyActivity
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.ProgressSummary
import com.vocabforge.domain.model.SkillStat
import com.vocabforge.domain.model.SkillType
import com.vocabforge.data.local.relation.ReviewHistoryRow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Singleton
class ProgressRepository @Inject constructor(
    private val reviewDao: ReviewDao,
    private val skillDao: SkillDao,
    private val vocabularyDao: VocabularyDao,
    private val clock: Clock,
) {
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
        val wordCount = base.wordCount
        val logs = base.logs
        val states = base.states
        val skills = base.skills
        val difficult = base.difficult
        val now = clock.millis()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val daysWithReviews = logs.map {
            Instant.ofEpochMilli(it.reviewedAt).atZone(zone).toLocalDate()
        }.toSet()
        val totalReviews = logs.size
        val correct = logs.count { it.wasCorrect }
        val skillStats = SkillType.entries.map { skill ->
            val rows = skills.filter { it.skillType == skill }
            SkillStat(
                skill = skill,
                attempts = rows.sumOf { it.attempts },
                correct = rows.sumOf { it.correct },
            )
        }.filter { it.attempts > 0 }
        val formatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val weekly = (6 downTo 0).map { offset ->
            val day = today.minusDays(offset.toLong())
            DailyActivity(
                label = day.format(formatter),
                count = logs.count {
                    Instant.ofEpochMilli(it.reviewedAt).atZone(zone).toLocalDate() == day
                },
            )
        }
        ProgressSummary(
            totalWords = wordCount,
            totalReviews = totalReviews,
            accuracyPercent = if (totalReviews == 0) 0 else (correct * 100) / totalReviews,
            streakDays = streak(today, daysWithReviews),
            dueNow = states.count { it.dueAt <= now },
            stateCounts = states.groupingBy { it.state }.eachCount()
                .let { counts ->
                    LearningState.entries.associateWith { counts[it] ?: 0 }
                },
            skillStats = skillStats,
            weeklyActivity = weekly,
            monthlyActivity = (29 downTo 0).map { offset ->
                val day = today.minusDays(offset.toLong())
                DailyActivity(
                    label = day.dayOfMonth.toString(),
                    count = logs.count {
                        Instant.ofEpochMilli(it.reviewedAt).atZone(zone).toLocalDate() == day
                    },
                )
            },
            vocabularyGrowth = (29 downTo 0).map { offset ->
                val day = today.minusDays(offset.toLong())
                DailyActivity(
                    label = day.dayOfMonth.toString(),
                    count = creationTimes.count {
                        Instant.ofEpochMilli(it).atZone(zone).toLocalDate() <= day
                    },
                )
            },
            dueForecast = (0..7).map { offset ->
                val day = today.plusDays(offset.toLong())
                DailyActivity(
                    label = day.dayOfMonth.toString(),
                    count = states.count {
                        it.dueAt >= day.atStartOfDay(zone).toInstant().toEpochMilli() &&
                            it.dueAt < day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() &&
                            it.state != LearningState.NEW
                    },
                )
            },
            difficultWords = difficult.map {
                com.vocabforge.domain.model.WordSummary(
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

    val history: Flow<List<ReviewHistoryRow>> = reviewDao.observeHistory()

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

private data class BaseProgress(
    val wordCount: Int,
    val logs: List<com.vocabforge.data.local.entity.ReviewLogEntity>,
    val states: List<com.vocabforge.data.local.entity.ReviewStateEntity>,
    val skills: List<com.vocabforge.data.local.entity.SkillProgressEntity>,
    val difficult: List<com.vocabforge.data.local.relation.WordListRow>,
)
