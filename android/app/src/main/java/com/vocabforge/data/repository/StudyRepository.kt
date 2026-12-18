package com.vocabforge.data.repository

import androidx.room.withTransaction
import com.vocabforge.data.local.VocabForgeDatabase
import com.vocabforge.data.local.dao.ExampleDao
import com.vocabforge.data.local.dao.ExerciseDao
import com.vocabforge.data.local.dao.LearningItemDao
import com.vocabforge.data.local.dao.MeaningDao
import com.vocabforge.data.local.dao.MediaDao
import com.vocabforge.data.local.dao.ReviewDao
import com.vocabforge.data.local.dao.SkillDao
import com.vocabforge.data.local.dao.VocabularyDao
import com.vocabforge.data.local.entity.ExerciseAttemptEntity
import com.vocabforge.data.local.entity.ReviewLogEntity
import com.vocabforge.data.local.entity.ReviewStateEntity
import com.vocabforge.data.local.entity.SkillProgressEntity
import com.vocabforge.data.local.entity.VocabularyEntity
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.DueSummary
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.MediaItem
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.model.Rating
import com.vocabforge.domain.model.SkillType
import com.vocabforge.domain.scheduler.SchedulerRegistry
import com.vocabforge.domain.scheduler.SchedulerState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

@Singleton
class StudyRepository @Inject constructor(
    private val db: VocabForgeDatabase,
    private val reviewDao: ReviewDao,
    private val learningItemDao: LearningItemDao,
    private val meaningDao: MeaningDao,
    private val mediaDao: MediaDao,
    private val vocabularyDao: VocabularyDao,
    private val exampleDao: ExampleDao,
    private val skillDao: SkillDao,
    private val exerciseDao: ExerciseDao,
    private val schedulerRegistry: SchedulerRegistry,
    private val clock: Clock,
) {
    fun observeDueSummary(): Flow<DueSummary> = combine(
        reviewDao.observeDueCount(clock.millis()),
        reviewDao.observeLearningCount(),
        reviewDao.observeNewCount(),
        reviewDao.observeReviewedToday(),
    ) { due, learning, newCount, reviewedToday ->
        DueSummary(
            due = due,
            learning = learning,
            newCount = newCount,
            reviewedToday = reviewedToday,
        )
    }

    suspend fun dueCount(): Int = reviewDao.dueCount(clock.millis())

    suspend fun allExerciseAttempts(): List<com.vocabforge.data.local.entity.ExerciseAttemptEntity> =
        exerciseDao.getAllOnce()

    suspend fun skillsForMeaning(meaningId: Long): List<SkillProgressEntity> =
        skillDao.getByMeaning(meaningId)

    suspend fun resetProgress() {
        val scheduler = schedulerRegistry.active()
        db.withTransaction {
            reviewDao.deleteAllStates()
            reviewDao.deleteAllLogs()
            skillDao.deleteAll()
            exerciseDao.deleteAll()
            val now = clock.millis()
            learningItemDao.getAllOnce().forEach { item ->
                if (!item.enabled) return@forEach
                val initial = scheduler.initial(now)
                reviewDao.insertState(
                    ReviewStateEntity(
                        learningItemId = item.id,
                        schedulerType = scheduler.type,
                        state = initial.state,
                        dueAt = initial.dueAt,
                        intervalDays = initial.intervalDays,
                        easeFactor = initial.easeFactor,
                        repetitions = initial.repetitions,
                        lapses = initial.lapses,
                        step = initial.step,
                        stability = initial.stability,
                        difficulty = initial.difficulty,
                    ),
                )
            }
        }
    }

    suspend fun getDueCards(limit: Int): List<PracticeCard> {
        val states = reviewDao.getDueStates(clock.millis(), limit)
        return states.mapNotNull { assembleCard(it) }
    }

    suspend fun getSessionCards(
        sessionSize: Int,
        newLimit: Int,
        reviewLimit: Int,
    ): List<PracticeCard> {
        val now = clock.millis()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startOfDay = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDay = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val introduced = reviewDao.newIntroducedBetween(startOfDay, endOfDay)
        val reviewed = reviewDao.reviewedNonNewBetween(startOfDay, endOfDay)
        val remainingNew = (newLimit - introduced).coerceAtLeast(0)
        val remainingReviews = (reviewLimit - reviewed).coerceAtLeast(0)
        val due = reviewDao.getDueStatesAll(now)
        val newCards = due.filter { it.state == LearningState.NEW }.take(remainingNew)
        val reviewCards = due.filter { it.state != LearningState.NEW }.take(remainingReviews)
        val selected = ArrayList<ReviewStateEntity>(sessionSize)
        val reviewIterator = reviewCards.iterator()
        val newIterator = newCards.iterator()
        while (selected.size < sessionSize && (reviewIterator.hasNext() || newIterator.hasNext())) {
            if (reviewIterator.hasNext()) selected += reviewIterator.next()
            if (selected.size < sessionSize && newIterator.hasNext()) selected += newIterator.next()
        }
        return selected.mapNotNull { assembleCard(it) }
    }

    suspend fun getAllCards(): List<PracticeCard> =
        reviewDao.getAllStatesOrdered().mapNotNull { assembleCard(it) }

    suspend fun getCard(meaningId: Long, cardType: CardType = CardType.RECOGNITION): PracticeCard? {
        val item = learningItemDao.getByMeaningAndType(meaningId, cardType) ?: return null
        val state = reviewDao.getStateForItem(item.id) ?: return null
        return assembleCard(state)
    }

    suspend fun getCardsForMeaning(meaningId: Long): List<PracticeCard> =
        learningItemDao.getByMeaning(meaningId).mapNotNull { item ->
            reviewDao.getStateForItem(item.id)?.let { assembleCard(it) }
        }

    suspend fun setCardTypeEnabled(card: PracticeCard, enabled: Boolean) {
        learningItemDao.setEnabled(card.learningItemId, enabled)
    }

    suspend fun rateCard(card: PracticeCard, rating: Rating, responseTimeMs: Long) {
        db.withTransaction {
            val now = clock.millis()
            val current = reviewDao.getStateForItem(card.learningItemId) ?: return@withTransaction
            val scheduler = schedulerRegistry.forType(current.schedulerType)
            val next = scheduler.review(card.schedulerState, rating, now)
            reviewDao.updateState(current.copyFrom(next, now, current.schedulerType))
            reviewDao.insertLog(
                ReviewLogEntity(
                    learningItemId = card.learningItemId,
                    reviewedAt = now,
                    rating = rating,
                    exerciseType = ExerciseType.FLASHCARD,
                    wasCorrect = rating != Rating.AGAIN,
                    responseTimeMs = responseTimeMs,
                    previousState = current.state,
                ),
            )
            recordSkill(card.meaningId, card.cardType.toSkill(), rating != Rating.AGAIN, now)
        }
    }

    suspend fun recordExercise(
        meaningId: Long,
        exerciseType: ExerciseType,
        userAnswer: String,
        correctAnswer: String,
        isCorrect: Boolean,
        responseTimeMs: Long,
    ) {
        db.withTransaction {
            val now = clock.millis()
            exerciseDao.insert(
                ExerciseAttemptEntity(
                    meaningId = meaningId,
                    exerciseType = exerciseType,
                    userAnswer = userAnswer,
                    correctAnswer = correctAnswer,
                    isCorrect = isCorrect,
                    createdAt = now,
                ),
            )
            val recognitionItem = learningItemDao.getByMeaningAndType(meaningId, CardType.RECOGNITION)
            if (recognitionItem != null) {
                reviewDao.insertLog(
                    ReviewLogEntity(
                        learningItemId = recognitionItem.id,
                        reviewedAt = now,
                        rating = null,
                        exerciseType = exerciseType,
                        wasCorrect = isCorrect,
                        responseTimeMs = responseTimeMs,
                    ),
                )
            }
            recordSkill(meaningId, exerciseType.toSkill(), isCorrect, now)
        }
    }

    private suspend fun recordSkill(
        meaningId: Long,
        skillType: SkillType,
        isCorrect: Boolean,
        now: Long,
    ) {
        val existing = skillDao.get(meaningId, skillType)
        val attempts = (existing?.attempts ?: 0) + 1
        val correct = (existing?.correct ?: 0) + if (isCorrect) 1 else 0
        val strength = ((existing?.strength ?: 0.0) * 0.7) + if (isCorrect) 0.3 else 0.0
        if (existing == null) {
            skillDao.insert(
                SkillProgressEntity(
                    meaningId = meaningId,
                    skillType = skillType,
                    attempts = attempts,
                    correct = correct,
                    lastPracticedAt = now,
                    strength = strength,
                ),
            )
        } else {
            skillDao.update(
                existing.copy(
                    attempts = attempts,
                    correct = correct,
                    lastPracticedAt = now,
                    strength = strength,
                ),
            )
        }
    }

    private suspend fun assembleCard(state: ReviewStateEntity): PracticeCard? {
        val item = learningItemDao.getById(state.learningItemId) ?: return null
        val meaning = meaningDao.getById(item.meaningId) ?: return null
        val vocabulary = vocabularyDao.getById(meaning.vocabularyId) ?: return null
        val examples = exampleDao.getByMeaning(meaning.id).map { it.text }
        val media = mediaDao.getByVocabulary(vocabulary.id).map {
            MediaItem(
                id = it.id,
                meaningId = it.meaningId,
                type = it.type,
                remoteUrl = it.remoteUrl,
                localPath = it.localPath,
                downloadState = it.downloadState,
                attribution = it.attribution,
                license = it.license,
                altText = it.altText,
                origin = it.origin,
            )
        }
        return PracticeCard(
            learningItemId = item.id,
            meaningId = meaning.id,
            vocabularyId = vocabulary.id,
            word = vocabulary.word,
            phonetic = vocabulary.phonetic,
            partOfSpeech = meaning.partOfSpeech,
            definition = meaning.definition,
            translation = meaning.translation,
            cefrLevel = meaning.cefrLevel,
            examples = examples,
            cardType = item.cardType,
            schedulerState = state.toSchedulerState(),
            media = media,
            synonyms = meaning.synonyms,
            collocations = meaning.collocations,
            wordForms = meaning.wordForms,
            enabled = item.enabled,
        )
    }

    private fun ReviewStateEntity.toSchedulerState() = SchedulerState(
        state = state,
        dueAt = dueAt,
        intervalDays = intervalDays,
        easeFactor = easeFactor,
        repetitions = repetitions,
        lapses = lapses,
        step = step,
        stability = stability,
        difficulty = difficulty,
        lastReviewedAt = lastReviewedAt,
    )

    private fun ReviewStateEntity.copyFrom(
        next: SchedulerState,
        now: Long,
        schedulerType: String,
    ): ReviewStateEntity = copy(
        schedulerType = schedulerType,
        state = next.state,
        dueAt = next.dueAt,
        intervalDays = next.intervalDays,
        easeFactor = next.easeFactor,
        repetitions = next.repetitions,
        lapses = next.lapses,
        step = next.step,
        stability = next.stability,
        difficulty = next.difficulty,
        lastReviewedAt = now,
        firstReviewedAt = firstReviewedAt ?: now,
    )

    private fun ExerciseType.toSkill(): SkillType = when (this) {
        ExerciseType.FLASHCARD -> SkillType.RECOGNITION
        ExerciseType.MULTIPLE_CHOICE -> SkillType.RECALL
        ExerciseType.FILL_BLANK -> SkillType.RECALL
        ExerciseType.WORD_MATCHING -> SkillType.RECOGNITION
        ExerciseType.SENTENCE_CONSTRUCTION -> SkillType.PRODUCTION
        ExerciseType.LISTENING -> SkillType.LISTENING
        ExerciseType.PRONUNCIATION -> SkillType.PRONUNCIATION
        ExerciseType.COLLOCATION -> SkillType.PRODUCTION
        ExerciseType.CONTEXTUAL -> SkillType.RECALL
        ExerciseType.SPELLING -> SkillType.SPELLING
    }

private fun CardType.toSkill(): SkillType = when (this) {
    CardType.RECOGNITION, CardType.CONTEXT -> SkillType.RECOGNITION
    CardType.PRODUCTION -> SkillType.PRODUCTION
    CardType.CLOZE -> SkillType.RECALL
    CardType.LISTENING -> SkillType.LISTENING
}
}
