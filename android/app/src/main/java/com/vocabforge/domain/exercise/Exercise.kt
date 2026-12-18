package com.vocabforge.domain.exercise

import com.vocabforge.domain.model.ExerciseType

data class MatchPair(
    val word: String,
    val definition: String,
)

/** The four ways a Spelling exercise can ask for a word. */
enum class SpellingMode(val label: String) {
    LISTEN_WRITE("Listen and write"),
    MEANING_TO_WORD("Meaning to word"),
    CONTEXT_TO_WORD("Context to word"),
    WORD_FORM("Word form"),
}

data class Exercise(
    val type: ExerciseType,
    val meaningId: Long,
    val word: String,
    val prompt: String,
    val answer: String,
    val options: List<String> = emptyList(),
    val tokens: List<String> = emptyList(),
    val example: String = "",
    val pairs: List<MatchPair> = emptyList(),
    val audioPath: String = "",
    val audioUrl: String = "",
    val contextLabel: String = "",
    /** Set only for Spelling exercises. */
    val spellingMode: SpellingMode? = null,
    /** Text read aloud by text-to-speech instead of the word's own audio. */
    val speakText: String = "",
    /** A hint that does not reveal the answer, for example "8 letters". */
    val letterHint: String = "",
)

fun Exercise.isCorrect(input: String): Boolean {
    val clean = input.trim()
    return when (type) {
        ExerciseType.SENTENCE_CONSTRUCTION -> sentenceContainsWord(clean, word)
        ExerciseType.WORD_MATCHING -> clean.equals(answer.trim(), ignoreCase = true)
        // Spelling is exact: no autocorrect, no fuzzy matching. Only case and extra spaces are ignored.
        ExerciseType.SPELLING -> normalizeSpelling(clean).equals(normalizeSpelling(answer), ignoreCase = true)
        else -> clean.equals(answer.trim(), ignoreCase = true)
    }
}

fun Exercise.matchingCorrect(selected: Map<String, String>): Boolean =
    pairs.isNotEmpty() && selected.size == pairs.size &&
        pairs.all { selected[it.word] == it.definition }

fun Exercise.errorHint(input: String): String? {
    if (isCorrect(input)) return null
    val clean = input.trim()
    if (clean.isBlank()) return "Add an answer before checking."
    if (type == ExerciseType.SPELLING) {
        // Describes the problem without giving the correct letters away.
        return spellingDiff(clean, answer).hint(answer.length)
    }
    if (type == ExerciseType.SENTENCE_CONSTRUCTION) {
        return if (!sentenceContainsWord(clean, word)) {
            "Use the target word in your sentence."
        } else {
            "Add a little more context to make a complete sentence."
        }
    }
    if (type in setOf(ExerciseType.FILL_BLANK, ExerciseType.COLLOCATION)) {
        val distance = levenshtein(clean.lowercase(), answer.lowercase())
        if (distance in 1..maxOf(1, answer.length / 3)) {
            return "This looks like a spelling slip. Check the letters."
        }
        return "This looks like a meaning mix-up. Compare the definition."
    }
    return null
}

private fun sentenceContainsWord(value: String, word: String): Boolean {
    val normalized = value.trim().replace(Regex("\\s+"), " ").lowercase()
    return normalized.split(Regex("[^\\p{L}\\p{N}']+")).count { it.isNotBlank() } >= 4 &&
        normalized.contains(word.lowercase())
}

private fun levenshtein(a: String, b: String): Int {
    val previous = IntArray(b.length + 1) { it }
    val current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
        }
        previous.indices.forEach { previous[it] = current[it] }
    }
    return previous[b.length]
}
