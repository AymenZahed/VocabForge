package com.vocabforge.domain.exercise

import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.scheduler.SchedulerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseEngineTest {
    private val engine = ExerciseEngine()
    private val now = 1000L

    private fun card(word: String, definition: String, example: String = ""): PracticeCard = PracticeCard(
        learningItemId = word.hashCode().toLong(),
        meaningId = word.hashCode().toLong(),
        vocabularyId = word.hashCode().toLong(),
        word = word,
        phonetic = "",
        partOfSpeech = "noun",
        definition = definition,
        translation = "",
        cefrLevel = "B1",
        examples = if (example.isBlank()) emptyList() else listOf(example),
        cardType = CardType.RECOGNITION,
        schedulerState = SchedulerState(LearningState.NEW, now),
    )

    private val pool = listOf(
        card("abundant", "existing in large quantities", "Water is abundant in this region."),
        card("scarce", "not enough to meet demand"),
        card("diligent", "showing careful effort"),
        card("reluctant", "unwilling to do something"),
    )

    @Test
    fun multipleChoiceContainsCorrectAnswerAndFourOptions() {
        val exercise = engine.generate(ExerciseType.MULTIPLE_CHOICE, pool[0], pool, seed = 1)
        assertTrue(exercise.options.contains("abundant"))
        assertEquals(4, exercise.options.size)
        assertEquals("abundant", exercise.answer)
    }

    @Test
    fun fillBlankReplacesWordInExample() {
        val exercise = engine.generate(ExerciseType.FILL_BLANK, pool[0], pool, seed = 2)
        assertTrue(exercise.prompt.contains("____"))
        assertEquals("abundant", exercise.answer)
    }

    @Test
    fun sentenceConstructionAcceptsFreeSentenceUsingTargetWord() {
        val exercise = engine.generate(ExerciseType.SENTENCE_CONSTRUCTION, pool[0], pool, seed = 3)
        assertEquals("abundant", exercise.answer)
        assertEquals("Water is abundant in this region.", exercise.example)
        assertTrue(exercise.isCorrect("Water is abundant in this region"))
        assertTrue(!exercise.isCorrect("Water is everywhere in this region"))
    }

    @Test
    fun answerMatchingIsCaseInsensitive() {
        val exercise = engine.generate(ExerciseType.FILL_BLANK, pool[0], pool, seed = 4)
        assertTrue(exercise.isCorrect("  ABUNDANT "))
        assertTrue(!exercise.isCorrect("scarce"))
    }

    @Test
    fun wordMatchingBuildsClickablePairs() {
        val exercise = engine.generate(ExerciseType.WORD_MATCHING, pool[1], pool, seed = 5)
        assertEquals(4, exercise.pairs.size)
        assertEquals("not enough to meet demand", exercise.answer)
        val selected = exercise.pairs.associate { it.word to it.definition }
        assertTrue(exercise.matchingCorrect(selected))
        assertTrue(!exercise.matchingCorrect(selected - exercise.word))
    }

    @Test
    fun spellingSlipGetsASpellingHint() {
        val exercise = engine.generate(ExerciseType.FILL_BLANK, pool[0], pool, seed = 4)
        val hint = exercise.errorHint("abundent")
        assertTrue(hint.orEmpty().contains("spelling", ignoreCase = true))
    }
}
