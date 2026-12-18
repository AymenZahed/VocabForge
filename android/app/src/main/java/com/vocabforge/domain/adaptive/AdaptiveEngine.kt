package com.vocabforge.domain.adaptive

import com.vocabforge.domain.model.ExerciseType
import javax.inject.Inject
import javax.inject.Singleton

data class AdaptiveChoice(
    val type: ExerciseType,
    val reason: String,
)

data class SkillSignal(
    val skill: com.vocabforge.domain.model.SkillType,
    val attempts: Int,
    val correct: Int,
)

@Singleton
class AdaptiveEngine @Inject constructor() {
    fun chooseFromSkills(signals: List<SkillSignal>, index: Int = 0): AdaptiveChoice {
        // A learner who recognises a word but has not practised writing it should spell it.
        val known = signals.filter {
            it.skill in setOf(
                com.vocabforge.domain.model.SkillType.RECOGNITION,
                com.vocabforge.domain.model.SkillType.RECALL,
                com.vocabforge.domain.model.SkillType.LISTENING,
            )
        }
        val knownAttempts = known.sumOf { it.attempts }
        val knownAccuracy = if (knownAttempts == 0) 0.0 else known.sumOf { it.correct }.toDouble() / knownAttempts
        val spelling = signals.firstOrNull { it.skill == com.vocabforge.domain.model.SkillType.SPELLING }
        val spellingAccuracy = spelling?.takeIf { it.attempts > 0 }?.let { it.correct.toDouble() / it.attempts }
        if (knownAttempts >= 2 && knownAccuracy >= 0.75 && (spellingAccuracy == null || spellingAccuracy < 0.75)) {
            return AdaptiveChoice(ExerciseType.SPELLING, "You recognise this word. Practise writing it.")
        }

        val weak = signals.filter { it.attempts > 0 }
            .minByOrNull { it.correct.toDouble() / it.attempts.toDouble() }
        if (weak == null) {
            return choose(0, 0, index)
        }
        val accuracy = weak.correct.toDouble() / weak.attempts.toDouble()
        val type = when {
            accuracy < 0.5 -> when (weak.skill) {
                com.vocabforge.domain.model.SkillType.LISTENING -> ExerciseType.LISTENING
                com.vocabforge.domain.model.SkillType.PRODUCTION -> ExerciseType.SENTENCE_CONSTRUCTION
                com.vocabforge.domain.model.SkillType.PRONUNCIATION -> ExerciseType.PRONUNCIATION
                com.vocabforge.domain.model.SkillType.RECALL -> ExerciseType.FILL_BLANK
                com.vocabforge.domain.model.SkillType.RECOGNITION -> ExerciseType.MULTIPLE_CHOICE
                com.vocabforge.domain.model.SkillType.SPELLING -> ExerciseType.SPELLING
            }
            accuracy < 0.75 -> when (weak.skill) {
                com.vocabforge.domain.model.SkillType.LISTENING -> ExerciseType.LISTENING
                com.vocabforge.domain.model.SkillType.PRODUCTION -> ExerciseType.COLLOCATION
                com.vocabforge.domain.model.SkillType.PRONUNCIATION -> ExerciseType.PRONUNCIATION
                com.vocabforge.domain.model.SkillType.RECALL -> ExerciseType.CONTEXTUAL
                com.vocabforge.domain.model.SkillType.RECOGNITION -> ExerciseType.WORD_MATCHING
                com.vocabforge.domain.model.SkillType.SPELLING -> ExerciseType.SPELLING
            }
            else -> choose(weak.attempts, weak.correct, index).type
        }
        return AdaptiveChoice(type, "Targets your weakest skill: ${weak.skill.name.lowercase()}")
    }

    fun choose(attempts: Int, correct: Int, index: Int = 0): AdaptiveChoice {
        if (attempts == 0) {
            return AdaptiveChoice(ExerciseType.MULTIPLE_CHOICE, "Start with recognition")
        }
        val accuracy = correct.toDouble() / attempts.toDouble()
        return when {
            accuracy < 0.5 -> AdaptiveChoice(
                ExerciseType.MULTIPLE_CHOICE,
                "Build recognition before recall",
            )
            accuracy < 0.75 -> AdaptiveChoice(
                if (index % 2 == 0) ExerciseType.FILL_BLANK else ExerciseType.CONTEXTUAL,
                "Strengthen recall in context",
            )
            accuracy < 0.9 -> AdaptiveChoice(
                if (index % 2 == 0) ExerciseType.LISTENING else ExerciseType.WORD_MATCHING,
                "Broaden retrieval conditions",
            )
            attempts < 5 -> AdaptiveChoice(
                ExerciseType.COLLOCATION,
                "Practice usage and collocations",
            )
            else -> AdaptiveChoice(
                if (index % 2 == 0) ExerciseType.SENTENCE_CONSTRUCTION else ExerciseType.PRONUNCIATION,
                "Move to production and pronunciation",
            )
        }
    }
}
