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

data class ImageMeaningInterpretation(
    val meaning: ImageMeaning,
    val aiUsed: Boolean,
    val warning: String? = null,
)

/**
 * Turns the selected dictionary meaning into a visual concept and search queries.
 * The AI is asked to reason about the meaning, not to copy the definition into a
 * search box. A deterministic fallback keeps image search usable without AI.
 */
@Singleton
class ImageMeaningInterpreter @Inject constructor(
    private val ai: AiEnrichmentService,
    private val fallbackQueries: ImageQueryGenerator,
) {
    private val cache = ConcurrentHashMap<String, ImageMeaning>()

    suspend fun interpret(
        request: ImageSearchRequest,
        settings: AppSettings,
        visualDescriptionOverride: String = "",
    ): ImageMeaningInterpretation = withContext(Dispatchers.IO) {
        val override = visualDescriptionOverride.trim()
        val fallback = fallbackMeaning(request, override)
        if (!settings.aiConfigured) {
            return@withContext ImageMeaningInterpretation(fallback, aiUsed = false)
        }

        val cacheKey = if (override.isBlank()) cacheKey(request) else ""
        if (cacheKey.isNotBlank()) {
            cache[cacheKey]?.let {
                return@withContext ImageMeaningInterpretation(it, aiUsed = true)
            }
        }

        runCatching {
            val root = ai.askJson(
                settings = settings,
                systemPrompt = SYSTEM_PROMPT,
                userPrompt = buildPrompt(request, override),
                temperature = 0.2,
            ).getOrThrow()
            parseMeaning(root, request, override)
        }.fold(
            onSuccess = { meaning ->
                if (cacheKey.isNotBlank()) {
                    if (cache.size > 200) cache.clear()
                    cache[cacheKey] = meaning
                }
                ImageMeaningInterpretation(meaning, aiUsed = true)
            },
            onFailure = {
                ImageMeaningInterpretation(
                    meaning = fallback,
                    aiUsed = false,
                    warning = "AI meaning analysis is unavailable right now. Using local visual search.",
                )
            },
        )
    }

    internal fun parseMeaning(
        root: JsonObject,
        request: ImageSearchRequest,
        visualDescriptionOverride: String = "",
    ): ImageMeaning {
        val fallback = fallbackMeaning(request, visualDescriptionOverride)
        val hasOverride = visualDescriptionOverride.isNotBlank()
        val selected = if (hasOverride) {
            request.definition.ifBlank { visualDescriptionOverride }
        } else {
            root.str("selected_meaning").ifBlank { request.definition }
        }
        val description = if (hasOverride) {
            visualDescriptionOverride
        } else {
            root.str("visual_description").ifBlank { selected }
        }
        val concept = if (hasOverride) {
            fallback.visualConcept
        } else {
            root.str("visual_concept").ifBlank { description }
        }
        val category = ImageWordCategory.from(root.str("word_category"))
            ?: fallback.wordCategory
        val isAbstract = root.bool("is_abstract", category == ImageWordCategory.ABSTRACT_CONCEPT) ||
            category == ImageWordCategory.ABSTRACT_CONCEPT
        val queries = cleanQueries(
            values = if (hasOverride) emptyList() else root.stringList("search_queries"),
            word = request.word,
            fallback = fallback.searchQueries,
        )
        return ImageMeaning(
            word = root.str("word").ifBlank { request.word },
            selectedMeaning = selected,
            wordCategory = category,
            visualConcept = concept,
            visualDescription = description,
            searchQueries = queries,
            imageStyle = root.str("image_style").ifBlank { "photograph" },
            isAbstract = isAbstract,
            illustrationPrompt = root.str("illustration_prompt").ifBlank {
                fallback.illustrationPrompt
            },
        )
    }

    private fun fallbackMeaning(
        request: ImageSearchRequest,
        visualDescriptionOverride: String,
    ): ImageMeaning {
        val description = visualDescriptionOverride.ifBlank {
            request.visualDescription.ifBlank { request.definition }
        }
        val category = request.wordCategory ?: inferCategory(request)
        val queries = fallbackQueries.generateForDescription(request, description)
            .map { it.text }
            .distinct()
            .take(5)
            .ifEmpty {
                listOf(
                    "${request.word} ${categoryLabel(category)}",
                    "${request.word} photo",
                    "${request.word} illustration",
                )
            }
        return ImageMeaning(
            word = request.word,
            selectedMeaning = request.definition.ifBlank { description },
            wordCategory = category,
            visualConcept = request.visualConcept.ifBlank { description },
            visualDescription = description,
            searchQueries = queries,
            imageStyle = "photograph",
            isAbstract = category == ImageWordCategory.ABSTRACT_CONCEPT,
            illustrationPrompt = "A clean, simple educational illustration showing " +
                "${description.ifBlank { request.definition }}. No text, clear composition.",
        )
    }

    private fun cleanQueries(
        values: List<String>,
        word: String,
        fallback: List<String>,
    ): List<String> {
        val normalizedWord = ImageText.normalized(word)
        val result = LinkedHashMap<String, String>()
        (values + fallback).forEach { raw ->
            val text = raw
                .replace(Regex("^[-*•\\d.)\\s]+"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .trim('"', '\'', ',', '.', ';', ':')
            if (text.isBlank() || text.length > 80) return@forEach
            val normalized = ImageText.normalized(text)
            if (normalized.isBlank() || normalized == normalizedWord) return@forEach
            val keywordCount = normalized.split(' ').count { it.isNotBlank() }
            if (keywordCount !in 2..8) return@forEach
            if (!result.containsKey(normalized)) result[normalized] = text
        }
        return result.values.take(5)
    }

    private fun inferCategory(request: ImageSearchRequest): ImageWordCategory {
        val text = "${request.partOfSpeech} ${request.definition}".lowercase(Locale.ROOT)
        return when {
            request.partOfSpeech.contains("verb", ignoreCase = true) -> ImageWordCategory.ACTION
            text.containsAny(
                "person", "someone", "people", "role", "job", "profession", "manager",
                "teacher", "employer", "employee", "leader", "worker",
            ) -> ImageWordCategory.PERSON_OR_ROLE
            text.containsAny(
                "temporary", "idea", "feeling", "quality", "state", "situation", "concept",
                "unwilling", "reluctant", "hesitant", "abstract", "period",
            ) -> ImageWordCategory.ABSTRACT_CONCEPT
            else -> ImageWordCategory.CONCRETE_OBJECT
        }
    }

    private fun categoryLabel(category: ImageWordCategory): String = when (category) {
        ImageWordCategory.CONCRETE_OBJECT -> "object"
        ImageWordCategory.PERSON_OR_ROLE -> "person"
        ImageWordCategory.ACTION -> "action"
        ImageWordCategory.SITUATION -> "scene"
        ImageWordCategory.ABSTRACT_CONCEPT -> "concept"
        ImageWordCategory.MULTIPLE_SENSES -> "meaning"
    }

    private fun String.containsAny(vararg values: String): Boolean =
        values.any { contains(it, ignoreCase = true) }

    private fun cacheKey(request: ImageSearchRequest): String = listOf(
        request.word,
        request.partOfSpeech,
        request.definition,
        request.synonyms.joinToString(","),
        request.otherDefinitions.joinToString("|"),
    ).joinToString("\u0001").lowercase(Locale.ROOT)

    private fun buildPrompt(request: ImageSearchRequest, visualOverride: String): String =
        """
        Interpret this English vocabulary meaning for image search.

        Word: "${request.word}"
        Part of speech: ${request.partOfSpeech.ifBlank { "unknown" }}
        Selected dictionary meaning (primary source): ${request.definition}
        Examples: ${request.examples.take(2).filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "none" }}
        Synonyms for this meaning: ${request.synonyms.take(6).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "none" }}
        Other meanings to avoid: ${request.otherDefinitions.filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "none" }}
        User-edited visual description (must follow it exactly): ${visualOverride.ifBlank { "none" }}

        Return one JSON object only:
        {
          "word": "${request.word}",
          "selected_meaning": "the selected meaning in one short sentence",
          "word_category": "concrete_object | person_or_role | action | situation | abstract_concept | multiple_senses",
          "visual_concept": "the clearest visual idea for this meaning",
          "visual_description": "one concrete scene or subject that a photograph could show",
          "search_queries": ["3 to 5 concise English image-search queries"],
          "image_style": "photograph | illustration",
          "is_abstract": false,
          "illustration_prompt": "an optional clean educational illustration prompt without text"
        }

        Rules:
        - Understand the selected meaning; never fall back to the spelling of the word.
        - Do not mix in the other meanings.
        - Queries must describe visible objects, people, actions, situations or a clear visual metaphor.
        - Use 2 to 7 English keywords per query and make the queries genuinely different.
        - For abstract words, choose a concrete situation that communicates the meaning.
        - Do not put dictionary definitions, labels, quotes or the original word alone in a query.
        - Do not include any text in illustration prompts.
        """.trimIndent()

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()

    private fun JsonObject.bool(key: String, default: Boolean): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull ?: default

    private fun JsonObject.stringList(key: String): List<String> =
        (this[key] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

    private companion object {
        const val SYSTEM_PROMPT =
            "You are an expert at turning dictionary meanings into precise visual concepts " +
                "for image search. Reply with one JSON object only: no markdown, no commentary. " +
                "Reason about the selected meaning, not the spelling of the word."
    }
}
