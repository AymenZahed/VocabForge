package com.vocabforge.data.remote

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds ordered visual search queries from dictionary data. AI-supplied queries
 * are authoritative; these rules only fill gaps or provide a local fallback.
 * No word-specific mappings are used, so every vocabulary item follows the same
 * generic definition-to-visuals path.
 */
@Singleton
class ImageQueryGenerator @Inject constructor() {
    fun generate(
        request: ImageSearchRequest,
        aiQueries: List<String> = emptyList(),
    ): List<ImageSearchQuery> {
        val word = request.word.trim()
        if (word.isBlank()) return emptyList()

        val wordTokens = ImageText.tokens(word).toSet()
        val description = request.visualDescription.ifBlank { request.definition }
        val negated = ImageText.negatedTokens(description) +
            ImageText.negatedTokens(request.definition)
        val visualTokens = ImageText.tokens(request.visualConcept)
            .filterNot { it in wordTokens || it in negated }
        val definitionTokens = ImageText.tokens(description)
            .filterNot { it in wordTokens || it in negated }
        val synonymTokens = request.synonyms
            .flatMap(ImageText::tokens)
            .filterNot { it in wordTokens || it in negated }
        val relatedTokens = request.relatedConcepts
            .flatMap(ImageText::tokens)
            .filterNot { it in wordTokens || it in negated }
        val conceptTokens = (visualTokens + definitionTokens + synonymTokens + relatedTokens)
            .distinct()

        val queries = LinkedHashMap<String, ImageSearchQuery>()
        fun add(raw: String, kind: ImageQueryKind) {
            val cleaned = raw.replace(Regex("\\s+"), " ").trim()
            if (cleaned.isBlank()) return
            val normalized = ImageText.normalized(cleaned)
            if (normalized.isBlank() || normalized == ImageText.normalized(word)) return
            if (!queries.containsKey(normalized)) {
                queries[normalized] = ImageSearchQuery(cleaned, kind)
            }
        }

        aiQueries.take(5).forEachIndexed { index, query ->
            add(query, index.toKind())
        }

        if (conceptTokens.isEmpty()) {
            val descriptor = categoryDescriptor(request)
            add("$word $descriptor", ImageQueryKind.PRIMARY)
            add("$word photo", ImageQueryKind.ALTERNATIVE)
            add("$word illustration", ImageQueryKind.BROAD)
            return queries.values.take(5)
        }

        val primaryTokens = (visualTokens.ifEmpty { definitionTokens }).take(3)
        add(
            (listOf(word) + primaryTokens).joinToString(" "),
            ImageQueryKind.PRIMARY,
        )
        add(
            (primaryTokens + synonymTokens.take(2)).distinct().take(4).joinToString(" "),
            ImageQueryKind.ALTERNATIVE,
        )
        val related = synonymTokens.take(3).ifEmpty {
            (visualTokens + definitionTokens).distinct().take(3)
        }
        add(related.joinToString(" "), ImageQueryKind.RELATED)
        add(
            conceptTokens.takeLast(3).joinToString(" "),
            ImageQueryKind.BROAD,
        )
        add(
            (listOf(word) + conceptTokens.takeLast(2)).distinct().joinToString(" "),
            ImageQueryKind.BROAD,
        )
        return queries.values.take(5)
    }

    fun generateForDescription(
        request: ImageSearchRequest,
        description: String,
    ): List<ImageSearchQuery> = generate(
        request.copy(
            definition = description.ifBlank { request.definition },
            visualDescription = description.ifBlank { request.visualDescription },
            visualConcept = "",
        ),
    )

    private fun categoryDescriptor(request: ImageSearchRequest): String =
        when (request.wordCategory ?: inferCategory(request)) {
            ImageWordCategory.CONCRETE_OBJECT -> "object"
            ImageWordCategory.PERSON_OR_ROLE -> "person"
            ImageWordCategory.ACTION -> "action"
            ImageWordCategory.SITUATION -> "scene"
            ImageWordCategory.ABSTRACT_CONCEPT -> "concept"
            ImageWordCategory.MULTIPLE_SENSES -> "meaning"
        }

    private fun inferCategory(request: ImageSearchRequest): ImageWordCategory {
        val text = "${request.partOfSpeech} ${request.definition}".lowercase()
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

    private fun String.containsAny(vararg values: String): Boolean =
        values.any { contains(it, ignoreCase = true) }

    private fun Int.toKind(): ImageQueryKind = when (this) {
        0 -> ImageQueryKind.PRIMARY
        1 -> ImageQueryKind.ALTERNATIVE
        2 -> ImageQueryKind.RELATED
        else -> ImageQueryKind.BROAD
    }
}
