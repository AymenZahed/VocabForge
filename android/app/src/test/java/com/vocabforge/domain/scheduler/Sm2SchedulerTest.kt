package com.vocabforge.domain.scheduler

import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {
    private val scheduler = Sm2Scheduler()
    private val now = 1_000_000_000L

    @Test
    fun newCardIsDueImmediately() {
        val state = scheduler.initial(now)
        assertEquals(LearningState.NEW, state.state)
        assertEquals(now, state.dueAt)
        assertTrue(scheduler.isDue(state, now))
    }

    @Test
    fun goodMovesThroughLearningSteps() {
        val first = scheduler.review(scheduler.initial(now), Rating.GOOD, now)
        assertEquals(LearningState.LEARNING, first.state)
        assertEquals(1, first.step)
        assertEquals(now + 10 * 60_000L, first.dueAt)

        val second = scheduler.review(first, Rating.GOOD, first.dueAt)
        assertEquals(LearningState.REVIEW, second.state)
        assertEquals(1, second.intervalDays)
        assertEquals(second.dueAt, first.dueAt + Sm2Scheduler.DAY_MILLIS)
    }

    @Test
    fun easyGraduatesImmediately() {
        val state = scheduler.review(scheduler.initial(now), Rating.EASY, now)
        assertEquals(LearningState.REVIEW, state.state)
        assertEquals(4, state.intervalDays)
        assertTrue(state.easeFactor > 2.5)
    }

    @Test
    fun againInLearningResetsStep() {
        val learning = scheduler.review(scheduler.initial(now), Rating.GOOD, now)
        val again = scheduler.review(learning, Rating.AGAIN, now)
        assertEquals(LearningState.LEARNING, again.state)
        assertEquals(0, again.step)
        assertEquals(now + 60_000L, again.dueAt)
    }

    @Test
    fun goodReviewGrowsIntervalByEase() {
        val review = SchedulerState(
            state = LearningState.REVIEW,
            dueAt = now,
            intervalDays = 10,
            easeFactor = 2.5,
            repetitions = 3,
        )
        val next = scheduler.review(review, Rating.GOOD, now)
        assertEquals(25, next.intervalDays)
        assertEquals(now + 25 * Sm2Scheduler.DAY_MILLIS, next.dueAt)
    }

    @Test
    fun againInReviewEntersRelearningAndCountsLapse() {
        val review = SchedulerState(
            state = LearningState.REVIEW,
            dueAt = now,
            intervalDays = 10,
            easeFactor = 2.5,
            repetitions = 3,
        )
        val next = scheduler.review(review, Rating.AGAIN, now)
        assertEquals(LearningState.RELEARNING, next.state)
        assertEquals(1, next.lapses)
        assertEquals(2.3, next.easeFactor, 0.0001)
        assertEquals(now + 10 * 60_000L, next.dueAt)
    }

    @Test
    fun easeNeverDropsBelowMinimum() {
        var state = SchedulerState(
            state = LearningState.REVIEW,
            dueAt = now,
            intervalDays = 10,
            easeFactor = 1.3,
            repetitions = 3,
        )
        repeat(5) { state = scheduler.review(state, Rating.AGAIN, now) }
        assertTrue(state.easeFactor >= 1.3)
    }
}
