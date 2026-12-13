package com.vocabforge.data.remote

enum class ImageWordCategory {
    CONCRETE_OBJECT,
    PERSON_OR_ROLE,
    ACTION,
    SITUATION,
    ABSTRACT_CONCEPT,
    MULTIPLE_SENSES,
    ;

    companion object {
        fun from(value: String): ImageWordCategory? = entries.firstOrNull {
            it.name.equals(value.trim().replace('-', '_'), ignoreCase = true)
        }
    }
}

data class ImageMeaning(
    val word: String,
    val selectedMeaning: String,
    val wordCategory: ImageWordCategory,
    val visualConcept: String,
    val visualDescription: String,
    val searchQueries: List<String>,
    val imageStyle: String = "photograph",
    val isAbstract: Boolean = false,
    val illustrationPrompt: String = "",
)

data class MeaningImageSearchOutcome(
    val meaning: ImageMeaning,
    val images: List<ImageCandidate> = emptyList(),
    val warnings: List<String> = emptyList(),
    val diagnostics: ImageSearchDiagnostics = ImageSearchDiagnostics(),
)

data class ImageAiVerdict(
    val index: Int,
    val relevant: Boolean,
    val score: Double,
    val reason: String = "",
)

data class ImageEvaluationResult(
    val images: List<ImageCandidate> = emptyList(),
    val aiUsed: Boolean = false,
    val warning: String? = null,
)
