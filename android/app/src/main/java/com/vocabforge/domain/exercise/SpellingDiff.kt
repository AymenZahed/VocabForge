package com.vocabforge.domain.exercise

enum class LetterStatus { CORRECT, WRONG, EXTRA, MISSING }

data class Letter(val char: Char, val status: LetterStatus)

/**
 * Letter-by-letter comparison between what the learner typed and the correct spelling.
 *
 * [attempt] is the learner's text. A missing letter appears as an underscore so the
 * learner can see where a letter is needed without being told which one.
 * [target] is the correct spelling with the letters that were wrong or missing marked.
 */
data class SpellingDiff(
    val attempt: List<Letter>,
    val target: List<Letter>,
) {
    val wrong: Int get() = attempt.count { it.status == LetterStatus.WRONG }
    val extra: Int get() = attempt.count { it.status == LetterStatus.EXTRA }
    val missing: Int get() = attempt.count { it.status == LetterStatus.MISSING }
    val problems: Int get() = wrong + extra + missing
    val isExact: Boolean get() = problems == 0

    /** A short explanation that never reveals the correct letters. */
    fun hint(targetLength: Int): String {
        if (isExact) return "Spelled correctly."
        if (problems > maxOf(2, targetLength / 2)) {
            return "That is quite far from the word. Check the prompt and try again."
        }
        val parts = buildList {
            if (wrong > 0) add(plural(wrong, "letter is", "letters are") + " wrong")
            if (missing > 0) add(plural(missing, "letter is", "letters are") + " missing")
            if (extra > 0) add(plural(extra, "extra letter", "extra letters"))
        }
        return parts.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
    }

    private fun plural(count: Int, one: String, many: String) =
        if (count == 1) "1 $one" else "$count $many"
}

fun normalizeSpelling(value: String): String = value.trim().replace(Regex("\\s+"), " ")

/** Aligns [attempt] with [target] using edit distance, ignoring letter case. */
fun spellingDiff(attempt: String, target: String): SpellingDiff {
    val a = normalizeSpelling(attempt)
    val b = normalizeSpelling(target)
    val n = a.length
    val m = b.length
    val cost = Array(n + 1) { IntArray(m + 1) }
    for (i in 0..n) cost[i][0] = i
    for (j in 0..m) cost[0][j] = j
    for (i in 1..n) {
        for (j in 1..m) {
            val same = a[i - 1].equals(b[j - 1], ignoreCase = true)
            cost[i][j] = minOf(
                cost[i - 1][j - 1] + if (same) 0 else 1,
                cost[i - 1][j] + 1,
                cost[i][j - 1] + 1,
            )
        }
    }

    val attemptLetters = ArrayDeque<Letter>()
    val targetLetters = ArrayDeque<Letter>()
    var i = n
    var j = m
    while (i > 0 || j > 0) {
        val same = i > 0 && j > 0 && a[i - 1].equals(b[j - 1], ignoreCase = true)
        when {
            i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + (if (same) 0 else 1) -> {
                val status = if (same) LetterStatus.CORRECT else LetterStatus.WRONG
                attemptLetters.addFirst(Letter(a[i - 1], status))
                targetLetters.addFirst(Letter(b[j - 1], status))
                i--
                j--
            }
            i > 0 && cost[i][j] == cost[i - 1][j] + 1 -> {
                attemptLetters.addFirst(Letter(a[i - 1], LetterStatus.EXTRA))
                i--
            }
            else -> {
                attemptLetters.addFirst(Letter('_', LetterStatus.MISSING))
                targetLetters.addFirst(Letter(b[j - 1], LetterStatus.MISSING))
                j--
            }
        }
    }
    return SpellingDiff(attemptLetters.toList(), targetLetters.toList())
}
