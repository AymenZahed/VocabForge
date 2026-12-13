package com.vocabforge.domain.scheduler

import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating
import io.github.openspacedrepetition.Card as FsrsCard
import io.github.openspacedrepetition.Rating as FsrsRating
import io.github.openspacedrepetition.Scheduler as FsrsEngine
import io.github.openspacedrepetition.State as FsrsState
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

class FsrsScheduler(
    private val desiredRetention: Double = 0.9,
    private val learningStepsMinutes: List<Int> = listOf(1, 10),
    private val relearningStepsMinutes: List<Int> = listOf(10),
    private val maximumIntervalDays: Int = 36500,
) : Scheduler {
    override val type: String = TYPE

    private val engine: FsrsEngine by lazy {
        FsrsEngine.builder()
            .desiredRetention(desiredRetention.coerceIn(0.7, 0.98))
            .learningSteps(learningStepsMinutes.map { Duration.ofMinutes(it.toLong()) }.toTypedArray())
            .relearningSteps(relearningStepsMinutes.map { Duration.ofMinutes(it.toLong()) }.toTypedArray())
            .maximumInterval(maximumIntervalDays)
            .enableFuzzing(false)
            .build()
    }

    override fun initial(nowMillis: Long): SchedulerState = SchedulerState(
        state = LearningState.NEW,
        dueAt = nowMillis,
    )

    override fun review(current: SchedulerState, rating: Rating, nowMillis: Long): SchedulerState {
        val now = Instant.ofEpochMilli(nowMillis)
        val card = FsrsCard.builder()
            .cardId(0)
            .state(current.state.toFsrsState())
            .step(current.step)
            .stability(current.stability)
            .difficulty(current.difficulty)
            .due(Instant.ofEpochMilli(current.dueAt))
            .lastReview(current.lastReviewedAt?.let(Instant::ofEpochMilli))
            .build()
        val next = engine.reviewCard(card, rating.toFsrsRating(), now, null).card()
        val intervalDays = ChronoUnit.DAYS.between(now, next.due).toInt().coerceAtLeast(0)
        val lapsed = rating == Rating.AGAIN &&
            (current.state == LearningState.REVIEW || current.state == LearningState.RELEARNING)
        return SchedulerState(
            state = next.state.toAppState(),
            dueAt = next.due.toEpochMilli(),
            intervalDays = intervalDays,
            easeFactor = current.easeFactor,
            repetitions = current.repetitions + 1,
            lapses = current.lapses + if (lapsed) 1 else 0,
            step = next.step ?: 0,
            stability = next.stability,
            difficulty = next.difficulty,
            lastReviewedAt = nowMillis,
        )
    }

    private fun LearningState.toFsrsState(): FsrsState = when (this) {
        LearningState.NEW, LearningState.LEARNING -> FsrsState.LEARNING
        LearningState.REVIEW -> FsrsState.REVIEW
        LearningState.RELEARNING -> FsrsState.RELEARNING
    }

    private fun FsrsState.toAppState(): LearningState = when (this) {
        FsrsState.LEARNING -> LearningState.LEARNING
        FsrsState.REVIEW -> LearningState.REVIEW
        FsrsState.RELEARNING -> LearningState.RELEARNING
    }

    private fun Rating.toFsrsRating(): FsrsRating = when (this) {
        Rating.AGAIN -> FsrsRating.AGAIN
        Rating.HARD -> FsrsRating.HARD
        Rating.GOOD -> FsrsRating.GOOD
        Rating.EASY -> FsrsRating.EASY
    }

    companion object {
        const val TYPE = "fsrs"
    }
}
