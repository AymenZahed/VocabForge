package com.vocabforge.domain.exercise

import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.PracticeCard
import com.vocabforge.domain.scheduler.SchedulerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellingTest {
    private val engine = ExerciseEngine()

    private fun card(
        word: String,
        definition: String = "existing in large quantities",
        examples: List<String> = emptyList(),
        forms: List<String> = emptyList(),
    ) = PracticeCard(
        learningItemId = 1,
        meaningId = 1,
        vocabularyId = 1,
        word = word,
        phonetic = "",
        partOfSpeech = "adjective",
        definition = definition,
        translation = "",
        cefrLevel = "B2",
        examples = examples,
        cardType = CardType.RECOGNITION,
        schedulerState = SchedulerState(LearningState.NEW, 1000L),
        wordForms = forms,
    )

    private fun spelling(card: PracticeCard, seed: Long) =
        engine.generate(ExerciseType.SPELLING, card, listOf(card), seed)

    @Test
    fun exactSpellingIsCorrectIgnoringCaseAndSpaces() {
        val exercise = spelling(card("abundant"), 1)
        assertTrue(exercise.isCorrect("  Abundant "))
        assertFalse(exercise.isCorrect("abundent"))
        assertFalse(exercise.isCorrect("abundan"))
    }

    @Test
    fun diffMarksWrongMissingAndExtraLetters() {
        val wrong = spellingDiff("abundent", "abundant")
        assertEquals(1, wrong.wrong)
        assertEquals(0, wrong.missing + wrong.extra)

        val missing = spellingDiff("abundnt", "abundant")
        assertEquals(1, missing.missing)
        assertTrue(missing.attempt.any { it.char == '_' && it.status == LetterStatus.MISSING })

        val extra = spellingDiff("abbundant", "abundant")
        assertEquals(1, extra.extra)

        assertTrue(spellingDiff("Abundant", "abundant").isExact)
    }

    @Test
    fun hintNeverContainsTheCorrectWord() {
        val exercise = spelling(card("abundant"), 1)
        val hint = exercise.errorHint("abundent").orEmpty()
        assertTrue(hint.isNotBlank())
        assertFalse(hint.contains("abundant", ignoreCase = true))
    }

    @Test
    fun blankAnswerAsksForAnAnswer() {
        val exercise = spelling(card("abundant"), 1)
        assertEquals("Add an answer before checking.", exercise.errorHint("  "))
    }

    @Test
    fun promptNeverShowsTheAnswer() {
        val card = card(
            word = "abundant",
            definition = "abundant means existing in large quantities",
            examples = listOf("Water is abundant in this region."),
            forms = listOf("abundance"),
        )
        for (seed in 1L..60L) {
            val exercise = spelling(card, seed)
            assertFalse(
                "prompt leaked the answer: ${exercise.prompt}",
                exercise.prompt.contains(exercise.answer, ignoreCase = true),
            )
        }
    }

    @Test
    fun listenModeIsAlwaysAvailableWithoutExamplesOrDefinition() {
        val exercise = spelling(card("abundant", definition = ""), 1)
        assertEquals(SpellingMode.LISTEN_WRITE, exercise.spellingMode)
    }

    @Test
    fun contextModeUsesTheFormThatAppearsInTheSentence() {
        val card = card(
            word = "decision",
            examples = listOf("She regretted the decisions she made."),
        )
        val contexts = (1L..80L).map { spelling(card, it) }
            .filter { it.spellingMode == SpellingMode.CONTEXT_TO_WORD }
        assertTrue(contexts.isNotEmpty())
        contexts.forEach {
            assertEquals("decisions", it.answer)
            assertTrue(it.prompt.contains("____"))
            assertTrue(it.isCorrect("decisions"))
            assertFalse(it.isCorrect("decision"))
        }
    }

    @Test
    fun wordFormModeOnlyAppearsWhenFormsExist() {
        val without = (1L..40L).map { spelling(card("abundant"), it) }
        assertTrue(without.none { it.spellingMode == SpellingMode.WORD_FORM })

        val withForms = (1L..80L).map { spelling(card("abundant", forms = listOf("abundance")), it) }
        val form = withForms.firstOrNull { it.spellingMode == SpellingMode.WORD_FORM }
        assertNotNull(form)
        assertEquals("abundance", form!!.answer)
        assertEquals("abundance", form.speakText)
    }
}
