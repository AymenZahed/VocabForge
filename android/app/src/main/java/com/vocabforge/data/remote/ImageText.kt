package com.vocabforge.data.remote

import java.util.Locale

internal object ImageText {
    private val STOPWORDS = setOf(
        "a", "an", "the", "to", "of", "in", "on", "for", "with", "that", "this",
        "these", "those", "is", "are", "was", "were", "be", "being", "been",
        "someone", "something", "somebody", "anyone", "anything", "person", "people",
        "thing", "things", "used", "use", "using", "who", "whom", "whose", "which",
        "when", "where", "why", "how", "your", "their", "you", "it", "its", "his",
        "her", "he", "she", "they", "them", "we", "our", "i", "or", "and", "as", "at",
        "by", "from", "so", "not", "very", "also", "often", "usually", "especially",
        "mainly", "make", "makes", "made", "making", "cause", "causes", "causing",
        "become", "becomes", "becoming", "act", "action", "state", "process",
        "quality", "amount", "number", "piece", "part", "type", "kind", "sort",
        "group", "place", "area", "way", "able", "can", "could", "may", "might",
        "must", "shall", "should", "will", "would", "more", "most", "less", "least",
        "such", "than", "then", "there", "here", "into", "onto", "over", "under",
        "between", "during", "before", "after", "large", "small", "big", "little",
        "comfortable", "modern", "luxury", "good", "bad", "important", "main",
        "common", "usual", "typical", "particular", "special", "general", "real",
        "actual", "true", "false", "possible", "likely", "outer", "photo", "image",
    )

    fun tokens(text: String): List<String> = text
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s-]"), " ")
        .split(Regex("\\s+"))
        .map { it.trim('-', ' ') }
        .filter { it.length >= 3 && it !in STOPWORDS }
        .map(::stem)
        .filter { it.isNotBlank() }
        .distinct()

    fun negatedTokens(text: String): Set<String> {
        val matches = Regex("\\b(?:not|never|without)\\s+([a-z][a-z-]{2,})", RegexOption.IGNORE_CASE)
            .findAll(text)
        return matches.map { stem(it.groupValues[1].lowercase(Locale.ROOT)) }.toSet()
    }

    fun normalized(value: String): String = value
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun stem(value: String): String {
        var token = value.lowercase(Locale.ROOT)
        token = when {
            token.endsWith("ies") && token.length > 4 -> token.dropLast(3) + "y"
            token.endsWith("ing") && token.length > 5 -> {
                val base = token.dropLast(3)
                if (base.length > 3 && base.last() == base[base.length - 2]) {
                    base.dropLast(1)
                } else {
                    base
                }
            }
            token.endsWith("ed") && token.length > 4 -> token.dropLast(2)
            token.endsWith("ses") && token.length > 4 -> token.dropLast(2)
            token.endsWith("ches") && token.length > 5 -> token.dropLast(2)
            token.endsWith("shes") && token.length > 5 -> token.dropLast(2)
            token.endsWith("xes") && token.length > 4 -> token.dropLast(2)
            token.endsWith("zes") && token.length > 4 -> token.dropLast(2)
            token.endsWith("s") && !token.endsWith("ss") && token.length >= 4 -> token.dropLast(1)
            else -> token
        }
        return token
    }
}
