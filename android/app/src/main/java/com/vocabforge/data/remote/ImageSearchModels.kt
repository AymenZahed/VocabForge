package com.vocabforge.data.remote

enum class ImageQueryKind {
    PRIMARY,
    ALTERNATIVE,
    RELATED,
    BROAD,
}

enum class ImageConfidence {
    HIGH,
    MEDIUM,
    LOW,
}

data class ImageSearchRequest(
    val word: String,
    val partOfSpeech: String = "",
    val definition: String = "",
    val synonyms: List<String> = emptyList(),
    val relatedConcepts: List<String> = emptyList(),
    val otherDefinitions: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val visualConcept: String = "",
    val visualDescription: String = "",
    val wordCategory: ImageWordCategory? = null,
    val isAbstract: Boolean = false,
)

data class ImageSearchQuery(
    val text: String,
    val kind: ImageQueryKind,
)

data class ImageProviderFailure(
    val provider: String,
    val message: String,
)

data class ImageSearchDiagnostics(
    val queriesTried: List<String> = emptyList(),
    val providerFailures: List<ImageProviderFailure> = emptyList(),
    val successfulProviders: List<String> = emptyList(),
)

data class ImageSearchOutcome(
    val images: List<ImageCandidate> = emptyList(),
    val warnings: List<String> = emptyList(),
    val diagnostics: ImageSearchDiagnostics = ImageSearchDiagnostics(),
)

data class ImageCandidate(
    val title: String,
    val thumbUrl: String,
    val url: String = thumbUrl,
    val pageUrl: String,
    val license: String,
    val attribution: String,
    val source: String = "Wikimedia Commons",
    val provider: String = source,
    val description: String = "",
    val tags: List<String> = emptyList(),
    val creator: String = "",
    val creatorUrl: String = "",
    val licenseUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val query: String = "",
    val relevance: Double = 0.0,
    val confidence: ImageConfidence = ImageConfidence.LOW,
    val aiRelevant: Boolean? = null,
    val aiScore: Double = 0.0,
    val aiReason: String = "",
)
