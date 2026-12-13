package com.vocabforge.domain.adaptive

import com.vocabforge.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveEngineTest {
    private val engine = AdaptiveEngine()

    @Test
    fun newWordStartsWithRecognition() {
        assertEquals(ExerciseType.MULTIPLE_CHOICE, engine.choose(0, 0).type)
    }

    @Test
    fun lowAccuracyStaysWithRecognition() {
        assertEquals(ExerciseType.MULTIPLE_CHOICE, engine.choose(6, 2).type)
    }

    @Test
    fun mediumAccuracyMovesToContextOrFillBlank() {
        val type = engine.choose(8, 5).type
        assertEquals(true, type == ExerciseType.FILL_BLANK || type == ExerciseType.CONTEXTUAL)
    }

    @Test
    fun highAccuracyMovesToProductionAfterSeveralAttempts() {
        val type = engine.choose(8, 8, index = 0).type
        assertEquals(ExerciseType.SENTENCE_CONSTRUCTION, type)
    }

    @Test
    fun highAccuracyWithFewAttemptsUsesCollocations() {
        assertEquals(ExerciseType.COLLOCATION, engine.choose(3, 3).type)
    }
}
