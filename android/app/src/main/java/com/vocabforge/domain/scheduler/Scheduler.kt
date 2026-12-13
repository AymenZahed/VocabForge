package com.vocabforge.domain.scheduler

import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating

data class SchedulerState(
    val state: LearningState,
    val dueAt: Long,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val step: Int = 0,
    val stability: Double? = null,
    val difficulty: Double? = null,
    val lastReviewedAt: Long? = null,
)

interface Scheduler {
    val type: String

    fun initial(nowMillis: Long): SchedulerState

    fun review(current: SchedulerState, rating: Rating, nowMillis: Long): SchedulerState

    fun isDue(state: SchedulerState, nowMillis: Long): Boolean = state.dueAt <= nowMillis
}
