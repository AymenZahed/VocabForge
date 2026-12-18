package com.vocabforge.domain.adaptive

import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.SkillType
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

    @Test
    fun recognisedWordWithoutSpellingPracticeGoesToSpelling() {
        val signals = listOf(
            SkillSignal(SkillType.RECOGNITION, attempts = 3, correct = 3),
            SkillSignal(SkillType.RECALL, attempts = 2, correct = 2),
        )
        assertEquals(ExerciseType.SPELLING, engine.chooseFromSkills(signals).type)
    }

    @Test
    fun strongSpellingDoesNotRepeatSpelling() {
        val signals = listOf(
            SkillSignal(SkillType.RECOGNITION, attempts = 3, correct = 3),
            SkillSignal(SkillType.SPELLING, attempts = 4, correct = 4),
        )
        assertEquals(false, engine.chooseFromSkills(signals).type == ExerciseType.SPELLING)
    }

    @Test
    fun weakRecognitionIsNotReplacedBySpelling() {
        val signals = listOf(SkillSignal(SkillType.RECOGNITION, attempts = 4, correct = 1))
        assertEquals(ExerciseType.MULTIPLE_CHOICE, engine.chooseFromSkills(signals).type)
    }
}
