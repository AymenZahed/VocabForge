package com.vocabforge.domain.exercise

import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PracticeCard
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Singleton
class ExerciseEngine @Inject constructor() {
    fun generate(
        type: ExerciseType,
        card: PracticeCard,
        pool: List<PracticeCard>,
        seed: Long = System.nanoTime(),
    ): Exercise {
        val random = Random(seed)
        return when (type) {
            ExerciseType.FLASHCARD -> flashcard(card)
            ExerciseType.MULTIPLE_CHOICE -> multipleChoice(
                card,
                pool,
                random,
                prompt = "Choose the word that matches this definition:\n${card.definition}",
            )
            ExerciseType.WORD_MATCHING -> wordMatching(card, pool, random)
            ExerciseType.CONTEXTUAL -> contextual(card, pool, random)
            ExerciseType.LISTENING -> listening(card, pool, random)
            ExerciseType.FILL_BLANK -> fillBlank(card)
            ExerciseType.COLLOCATION -> collocation(card)
            ExerciseType.SENTENCE_CONSTRUCTION -> sentenceConstruction(card, random)
            ExerciseType.PRONUNCIATION -> pronunciation(card)
        }
    }

    private fun flashcard(card: PracticeCard): Exercise = Exercise(
        type = ExerciseType.FLASHCARD,
        meaningId = card.meaningId,
        word = card.word,
        prompt = card.word,
        answer = card.word,
        audioPath = card.audioPath(),
        audioUrl = card.audioUrl(),
    )

    private fun listening(card: PracticeCard, pool: List<PracticeCard>, random: Random): Exercise {
        val exercise = multipleChoice(
            card,
            pool,
            random,
            prompt = "Listen and choose the word you hear.",
        )
        return exercise.copy(
            type = ExerciseType.LISTENING,
            audioPath = card.audioPath(),
            audioUrl = card.audioUrl(),
        )
    }

    private fun multipleChoice(
        card: PracticeCard,
        pool: List<PracticeCard>,
        random: Random,
        prompt: String,
    ): Exercise {
        val distractors = pool.asSequence()
            .filter { it.meaningId != card.meaningId }
            .map { it.word }
            .distinct()
            .shuffled(random)
            .take(3)
            .toList()
        val options = (distractors + card.word).distinct().shuffled(random)
        return Exercise(
            type = if (prompt.startsWith("Listen")) ExerciseType.LISTENING else ExerciseType.MULTIPLE_CHOICE,
            meaningId = card.meaningId,
            word = card.word,
            prompt = prompt,
            answer = card.word,
            options = options,
        )
    }

    private fun wordMatching(card: PracticeCard, pool: List<PracticeCard>, random: Random): Exercise {
        val pairs = (pool.filter { it.meaningId != card.meaningId }
            .distinctBy { it.definition }
            .shuffled(random)
            .take(3) + card)
            .map { MatchPair(it.word, it.definition) }
        return Exercise(
            type = ExerciseType.WORD_MATCHING,
            meaningId = card.meaningId,
            word = card.word,
            prompt = "Match each word to its meaning.",
            answer = card.definition,
            pairs = pairs.shuffled(random),
            audioPath = card.audioPath(),
            audioUrl = card.audioUrl(),
        )
    }

    private fun contextual(card: PracticeCard, pool: List<PracticeCard>, random: Random): Exercise {
        val example = card.examples.firstOrNull { it.contains(card.word, ignoreCase = true) }
        if (example != null) {
            val blanked = blankOut(example, card.word)
            val distractors = pool.asSequence()
                .filter { it.meaningId != card.meaningId }
                .map { it.word }
                .distinct()
                .shuffled(random)
                .take(3)
                .toList()
            return Exercise(
                type = ExerciseType.CONTEXTUAL,
                meaningId = card.meaningId,
                word = card.word,
                prompt = "Choose the best word for the sentence:\n$blanked",
                answer = card.word,
                options = (distractors + card.word).distinct().shuffled(random),
                example = example,
            )
        }
        return multipleChoice(
            card,
            pool,
            random,
            prompt = "Choose the word that fits this definition:\n${card.definition}",
        )
    }

    private fun collocation(card: PracticeCard): Exercise {
        val collocation = card.collocations.firstOrNull()
        if (collocation != null && collocation.isNotBlank()) {
            return Exercise(
                type = ExerciseType.COLLOCATION,
                meaningId = card.meaningId,
                word = card.word,
                prompt = "Complete the collocation: ${blankOut(collocation, card.word)}",
                answer = card.word,
                example = collocation,
                audioPath = card.audioPath(),
                audioUrl = card.audioUrl(),
            )
        }
        return fillBlank(card, collocation = true)
    }

    private fun fillBlank(card: PracticeCard, collocation: Boolean = false): Exercise {
        val example = card.examples.firstOrNull { it.contains(card.word, ignoreCase = true) }
        val prompt = if (example != null) {
            val blanked = blankOut(example, card.word)
            if (collocation) {
                "Complete the collocation:\n$blanked"
            } else {
                "Fill in the missing word:\n$blanked"
            }
        } else {
            "Type the word that means:\n${card.definition}"
        }
        return Exercise(
            type = if (collocation) ExerciseType.COLLOCATION else ExerciseType.FILL_BLANK,
            meaningId = card.meaningId,
            word = card.word,
            prompt = prompt,
            answer = card.word,
            example = example.orEmpty(),
            audioPath = card.audioPath(),
            audioUrl = card.audioUrl(),
        )
    }

    private fun sentenceConstruction(card: PracticeCard, random: Random): Exercise {
        val example = card.examples.firstOrNull { it.contains(card.word, ignoreCase = true) }
            ?: card.examples.firstOrNull()
        return Exercise(
            type = ExerciseType.SENTENCE_CONSTRUCTION,
            meaningId = card.meaningId,
            word = card.word,
            prompt = "Write your own sentence using the word: ${card.word}",
            answer = card.word,
            example = example.orEmpty(),
            audioPath = card.audioPath(),
            audioUrl = card.audioUrl(),
        )
    }

    private fun pronunciation(card: PracticeCard): Exercise = Exercise(
        type = ExerciseType.PRONUNCIATION,
        meaningId = card.meaningId,
        word = card.word,
        prompt = "Record yourself, compare with the model, then self-assess.",
        answer = card.word,
        example = card.examples.firstOrNull().orEmpty(),
        audioPath = card.audioPath(),
        audioUrl = card.audioUrl(),
    )

    private fun PracticeCard.audioPath(): String {
        val media = media.firstOrNull { it.type == MediaType.UK_AUDIO }
            ?: media.firstOrNull { it.type == MediaType.US_AUDIO }
            ?: media.firstOrNull { it.type == MediaType.TTS }
        return media?.localPath.orEmpty()
    }

    private fun PracticeCard.audioUrl(): String {
        val media = media.firstOrNull { it.type == MediaType.UK_AUDIO }
            ?: media.firstOrNull { it.type == MediaType.US_AUDIO }
            ?: media.firstOrNull { it.type == MediaType.TTS }
        return media?.remoteUrl.orEmpty()
    }

    private fun blankOut(example: String, word: String): String {
        val regex = Regex("\\b${Regex.escape(word)}\\w*", RegexOption.IGNORE_CASE)
        return example.replace(regex, "____")
    }
}
