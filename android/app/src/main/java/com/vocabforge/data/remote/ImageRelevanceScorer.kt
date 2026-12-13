package com.vocabforge.data.remote

import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageRelevanceScorer @Inject constructor() {
    fun score(
        candidates: List<ImageCandidate>,
        request: ImageSearchRequest,
        query: String,
    ): List<ImageCandidate> {
        val wordTokens = ImageText.tokens(request.word).toSet()
        val queryTokens = ImageText.tokens(query)
        val definitionTokens = ImageText.tokens(request.definition)
            .filterNot { it in ImageText.negatedTokens(request.definition) }
        val visualTokens = ImageText.tokens(request.visualDescription)
            .filterNot { it in ImageText.negatedTokens(request.visualDescription) }
        val conceptTokens = ImageText.tokens(request.visualConcept)
        val synonymTokens = request.synonyms.flatMap(ImageText::tokens)
        val relatedTokens = request.relatedConcepts.flatMap(ImageText::tokens)

        val positives = LinkedHashMap<String, Double>()
        fun weight(tokens: List<String>, value: Double) {
            tokens.filterNot { it in wordTokens }.forEach {
                positives[it] = maxOf(positives[it] ?: 0.0, value)
            }
        }
        weight(queryTokens, 3.0)
        weight(conceptTokens, 3.2)
        weight(visualTokens, 2.6)
        weight(synonymTokens, 2.2)
        weight(definitionTokens, 2.0)
        weight(relatedTokens, 1.8)

        val meaningTokens = positives.keys
        if (meaningTokens.isEmpty()) {
            return candidates.map {
                it.copy(
                    query = query,
                    relevance = 0.0,
                    confidence = ImageConfidence.LOW,
                )
            }
        }

        val negated = ImageText.negatedTokens(request.definition)
        val negativeTokens = (
            request.otherDefinitions.flatMap(ImageText::tokens) + negated
            )
            .filterNot { it in wordTokens || it in positives }
            .distinct()

        return candidates.mapNotNull { candidate ->
            val title = ImageText.normalized(candidate.title)
            val tags = ImageText.normalized(candidate.tags.joinToString(" "))
            val description = ImageText.normalized(
                listOf(candidate.description, candidate.attribution, candidate.creator)
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
            )
            val titleTokens = ImageText.tokens(candidate.title).toSet()
            val tagTokens = ImageText.tokens(candidate.tags.joinToString(" ")).toSet()
            val descriptionTokens = ImageText.tokens(
                listOf(candidate.description, candidate.attribution, candidate.creator)
                    .joinToString(" "),
            ).toSet()

            var rawScore = 0.0
            var matchedMeaningTokens = 0
            positives.forEach { (token, tokenWeight) ->
                val multiplier = when {
                    matches(title, titleTokens, token) -> 1.6
                    matches(tags, tagTokens, token) -> 1.4
                    matches(description, descriptionTokens, token) -> 1.0
                    else -> 0.0
                }
                if (multiplier > 0.0) {
                    rawScore += tokenWeight * multiplier
                    matchedMeaningTokens++
                }
            }

            if (matchedMeaningTokens == 0) return@mapNotNull null

            negativeTokens.forEach { token ->
                val multiplier = when {
                    matches(title, titleTokens, token) -> 1.6
                    matches(tags, tagTokens, token) -> 1.4
                    matches(description, descriptionTokens, token) -> 1.0
                    else -> 0.0
                }
                if (multiplier > 0.0) rawScore -= 3.0 * multiplier
            }

            if (ImageText.normalized(query).isNotBlank() &&
                (title.contains(ImageText.normalized(query)) ||
                    tags.contains(ImageText.normalized(query)))
            ) {
                rawScore += 2.0
            }

            if (rawScore <= 0.0) return@mapNotNull null
            val maximum = positives.values.sum() * 1.6
            val relevance = (rawScore / maximum.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            val confidence = when {
                matchedMeaningTokens >= 2 && relevance >= 0.3 -> ImageConfidence.HIGH
                matchedMeaningTokens >= 1 && relevance >= 0.15 -> ImageConfidence.MEDIUM
                else -> ImageConfidence.LOW
            }
            candidate.copy(
                query = query,
                relevance = relevance,
                confidence = confidence,
            )
        }
    }

    private fun matches(rawText: String, tokenSet: Set<String>, token: String): Boolean =
        tokenSet.contains(token) || (token.length >= 4 && rawText.contains(token))
}
