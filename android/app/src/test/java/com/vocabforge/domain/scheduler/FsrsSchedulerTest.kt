package com.vocabforge.domain.scheduler

import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsSchedulerTest {
    private val scheduler = FsrsScheduler(desiredRetention = 0.9)
    private val now = 1_700_000_000_000L

    @Test
    fun newCardStartsNewAndDueNow() {
        val state = scheduler.initial(now)
        assertEquals(LearningState.NEW, state.state)
        assertEquals(now, state.dueAt)
        assertTrue(scheduler.isDue(state, now))
    }

    @Test
    fun goodReviewAdvancesAndStoresFsrsMemoryState() {
        val next = scheduler.review(scheduler.initial(now), Rating.GOOD, now)
        assertTrue(next.state != LearningState.NEW)
        assertTrue(next.dueAt > now)
        assertTrue((next.stability ?: 0.0) > 0.0)
        assertTrue((next.difficulty ?: 0.0) > 0.0)
        assertEquals(now, next.lastReviewedAt)
        assertEquals(1, next.repetitions)
    }

    @Test
    fun easySchedulesFurtherOutThanAgain() {
        val card = SchedulerState(
            state = LearningState.REVIEW,
            dueAt = now,
            intervalDays = 10,
            stability = 10.0,
            difficulty = 5.0,
            repetitions = 5,
            lastReviewedAt = now - 10L * 86_400_000L,
        )
        val again = scheduler.review(card, Rating.AGAIN, now)
        val easy = scheduler.review(card, Rating.EASY, now)
        assertTrue(easy.dueAt > again.dueAt)
        assertEquals(1, again.lapses)
        assertEquals(LearningState.RELEARNING, again.state)
    }
}
