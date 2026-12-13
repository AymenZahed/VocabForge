package com.vocabforge.data.remote

import com.vocabforge.data.preferences.AppSettings
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Cheap candidates are already filtered by [ImageRelevanceScorer]. This second
 * stage asks the existing text LLM to judge the top metadata records in one batch,
 * so relevance costs one request rather than one request per image.
 */
@Singleton
class AiImageRelevanceEvaluator @Inject constructor(
    private val ai: AiEnrichmentService,
) {
    private val cache = ConcurrentHashMap<String, ImageAiVerdict>()

    suspend fun evaluate(
        meaning: ImageMeaning,
        candidates: List<ImageCandidate>,
        settings: AppSettings,
    ): ImageEvaluationResult = withContext(Dispatchers.IO) {
        if (!settings.aiConfigured || candidates.isEmpty()) {
            return@withContext ImageEvaluationResult(candidates)
        }
        val targets = candidates.take(MAX_EVALUATED)
        val missing = targets.filter { cache[cacheKey(meaning, it)] == null }
        if (missing.isNotEmpty()) {
            val root = ai.askJson(
                settings = settings,
                systemPrompt = SYSTEM_PROMPT,
                userPrompt = buildPrompt(meaning, targets),
                temperature = 0.0,
            ).getOrElse {
                return@withContext ImageEvaluationResult(
                    images = candidates,
                    aiUsed = false,
                    warning = "AI relevance check is unavailable. Showing the best dictionary matches.",
                )
            }
            val verdicts = parseVerdicts(root)
            if (verdicts.isEmpty()) {
                return@withContext ImageEvaluationResult(
                    images = candidates,
                    aiUsed = false,
                    warning = "AI relevance check returned no usable result.",
                )
            }
            if (cache.size > 500) cache.clear()
            verdicts.forEach { verdict ->
                targets.getOrNull(verdict.index - 1)?.let { candidate ->
                    cache[cacheKey(meaning, candidate)] = verdict
                }
            }
        }

        val evaluatedKeys = targets.mapTo(HashSet()) { cacheKey(meaning, it) }
        val accepted = candidates.mapNotNull { candidate ->
            val key = cacheKey(meaning, candidate)
            val verdict = cache[key]
                ?: return@mapNotNull if (key in evaluatedKeys) null else candidate
            if (!verdict.relevant || verdict.score < MIN_AI_SCORE) return@mapNotNull null
            val combined = (candidate.relevance * 0.35 + verdict.score * 0.65)
                .coerceIn(0.0, 1.0)
            candidate.copy(
                relevance = combined,
                confidence = when {
                    verdict.score >= 0.75 -> ImageConfidence.HIGH
                    verdict.score >= 0.45 -> ImageConfidence.MEDIUM
                    else -> ImageConfidence.LOW
                },
                aiRelevant = true,
                aiScore = verdict.score,
                aiReason = verdict.reason,
            )
        }.sortedWith(
            compareByDescending<ImageCandidate> { it.confidence.rank() }
                .thenByDescending { it.relevance },
        )
        ImageEvaluationResult(images = accepted, aiUsed = true)
    }

    internal fun parseVerdicts(root: JsonObject): List<ImageAiVerdict> {
        val evaluations = root["evaluations"] as? JsonArray ?: return emptyList()
        return evaluations.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val index = (item["id"] as? JsonPrimitive)
                ?.contentOrNull
                ?.toIntOrNull()
                ?: return@mapNotNull null
            if (index <= 0) return@mapNotNull null
            val relevant = (item["relevant"] as? JsonPrimitive)?.booleanOrNull
                ?: (item["score"] as? JsonPrimitive)
                    ?.contentOrNull
                    ?.toDoubleOrNull()
                    ?.let { it >= MIN_AI_SCORE }
                ?: false
            val score = (item["score"] as? JsonPrimitive)
                ?.contentOrNull
                ?.toDoubleOrNull()
                ?.coerceIn(0.0, 1.0)
                ?: if (relevant) 0.5 else 0.0
            ImageAiVerdict(
                index = index,
                relevant = relevant,
                score = score,
                reason = (item["reason"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(160),
            )
        }.distinctBy { it.index }
    }

    private fun buildPrompt(
        meaning: ImageMeaning,
        candidates: List<ImageCandidate>,
    ): String {
        val listing = candidates.mapIndexed { index, candidate ->
            """
            Candidate ${index + 1}
            title: ${candidate.title}
            description: ${candidate.description.take(280)}
            tags: ${candidate.tags.take(12).joinToString(", ")}
            provider: ${candidate.provider}
            """.trimIndent()
        }.joinToString("\n\n")
        return """
        Judge whether each image candidate represents the selected vocabulary meaning.

        Word: "${meaning.word}"
        Selected meaning: ${meaning.selectedMeaning}
        Visual concept: ${meaning.visualConcept}
        Visual description: ${meaning.visualDescription}
        Word category: ${meaning.wordCategory.name.lowercase(Locale.ROOT)}
        Abstract meaning: ${meaning.isAbstract}

        $listing

        Return JSON only:
        {"evaluations":[{"id":1,"relevant":true,"score":0.0,"reason":"short reason"}]}

        Rules:
        - Use the selected meaning, not the spelling of the word.
        - Reject candidates that clearly show another meaning, a different object, or a misleading metaphor.
        - If the title/description is too vague to support the selected meaning, set relevant to false.
        - Score 0.0 to 1.0. 1.0 means the image clearly and directly represents this meaning.
        - Return one evaluation for every candidate id.
        """.trimIndent()
    }

    private fun cacheKey(meaning: ImageMeaning, candidate: ImageCandidate): String =
        "${ImageText.normalized(meaning.visualDescription)}|${candidate.url.ifBlank { candidate.thumbUrl }}"

    private fun ImageConfidence.rank(): Int = when (this) {
        ImageConfidence.HIGH -> 3
        ImageConfidence.MEDIUM -> 2
        ImageConfidence.LOW -> 1
    }

    private companion object {
        const val MAX_EVALUATED = 10
        const val MIN_AI_SCORE = 0.35
        const val SYSTEM_PROMPT =
            "You verify image-search results against one dictionary meaning. " +
                "Reply with one JSON object only: no markdown, no prose."
    }
}
