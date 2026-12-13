package com.vocabforge.domain.scheduler

import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating

class Sm2Scheduler(
    private val learningStepsMinutes: List<Int> = listOf(1, 10),
    private val relearningStepsMinutes: List<Int> = listOf(10),
    private val hardLearningMinutes: Int = 5,
    private val hardMultiplier: Double = 1.2,
    private val easyBonus: Double = 1.3,
    private val minimumEase: Double = 1.3,
    private val maximumEase: Double = 3.2,
) : Scheduler {
    override val type: String = TYPE

    override fun initial(nowMillis: Long): SchedulerState = SchedulerState(
        state = LearningState.NEW,
        dueAt = nowMillis,
    )

    override fun review(current: SchedulerState, rating: Rating, nowMillis: Long): SchedulerState {
        return when (current.state) {
            LearningState.NEW, LearningState.LEARNING, LearningState.RELEARNING ->
                reviewLearning(current, rating, nowMillis)
            LearningState.REVIEW ->
                reviewGraduated(current, rating, nowMillis)
        }
    }

    private fun reviewLearning(
        current: SchedulerState,
        rating: Rating,
        nowMillis: Long,
    ): SchedulerState {
        val relearning = current.state == LearningState.RELEARNING
        val steps = if (relearning) relearningStepsMinutes else learningStepsMinutes
        val learningState = if (relearning) LearningState.RELEARNING else LearningState.LEARNING

        return when (rating) {
            Rating.AGAIN -> current.copy(
                state = learningState,
                dueAt = nowMillis + minuteMillis(steps.first()),
                step = 0,
                repetitions = 0,
            )

            Rating.HARD -> current.copy(
                state = learningState,
                dueAt = nowMillis + minuteMillis(hardLearningMinutes),
            )

            Rating.GOOD -> {
                val nextStep = current.step + 1
                if (nextStep >= steps.size) {
                    graduate(current, nowMillis, days = 1)
                } else {
                    current.copy(
                        state = learningState,
                        step = nextStep,
                        dueAt = nowMillis + minuteMillis(steps[nextStep]),
                    )
                }
            }

            Rating.EASY -> graduate(
                current.copy(easeFactor = clampEase(current.easeFactor + 0.15)),
                nowMillis,
                days = 4,
            )
        }
    }

    private fun reviewGraduated(
        current: SchedulerState,
        rating: Rating,
        nowMillis: Long,
    ): SchedulerState {
        return when (rating) {
            Rating.AGAIN -> current.copy(
                state = LearningState.RELEARNING,
                step = 0,
                repetitions = 0,
                lapses = current.lapses + 1,
                easeFactor = clampEase(current.easeFactor - 0.2),
                intervalDays = 1,
                dueAt = nowMillis + minuteMillis(relearningStepsMinutes.first()),
            )

            Rating.HARD -> {
                val interval = maxOf(1, (current.intervalDays * hardMultiplier).toInt())
                current.copy(
                    state = LearningState.REVIEW,
                    intervalDays = interval,
                    easeFactor = clampEase(current.easeFactor - 0.15),
                    repetitions = current.repetitions + 1,
                    dueAt = nowMillis + dayMillis(interval),
                )
            }

            Rating.GOOD -> {
                val interval = maxOf(1, (current.intervalDays * current.easeFactor).toInt())
                current.copy(
                    state = LearningState.REVIEW,
                    intervalDays = interval,
                    repetitions = current.repetitions + 1,
                    dueAt = nowMillis + dayMillis(interval),
                )
            }

            Rating.EASY -> {
                val ease = clampEase(current.easeFactor + 0.15)
                val interval = maxOf(1, (current.intervalDays * ease * easyBonus).toInt())
                current.copy(
                    state = LearningState.REVIEW,
                    intervalDays = interval,
                    easeFactor = ease,
                    repetitions = current.repetitions + 1,
                    dueAt = nowMillis + dayMillis(interval),
                )
            }
        }
    }

    private fun graduate(current: SchedulerState, nowMillis: Long, days: Int): SchedulerState =
        current.copy(
            state = LearningState.REVIEW,
            step = 0,
            intervalDays = days,
            repetitions = current.repetitions + 1,
            dueAt = nowMillis + dayMillis(days),
        )

    private fun clampEase(ease: Double): Double = ease.coerceIn(minimumEase, maximumEase)

    private fun minuteMillis(minutes: Int): Long = minutes * 60_000L

    private fun dayMillis(days: Int): Long = days * DAY_MILLIS

    companion object {
        const val TYPE = "sm2"
        const val DAY_MILLIS = 86_400_000L
    }
}
