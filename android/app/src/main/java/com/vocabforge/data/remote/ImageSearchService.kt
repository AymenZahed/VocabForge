package com.vocabforge.data.remote

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

@Singleton
class ImageSearchService @Inject constructor(
    private val catalog: ImageProviderCatalog,
    private val queryGenerator: ImageQueryGenerator,
    private val scorer: ImageRelevanceScorer,
    private val merger: ImageResultMerger,
) {
    private val providerCache = ConcurrentHashMap<String, CachedCandidates>()

    suspend fun search(
        request: ImageSearchRequest,
        aiQueries: List<String> = emptyList(),
        maxQueries: Int = 5,
        perProviderLimit: Int = 10,
    ): ImageSearchOutcome = withContext(Dispatchers.IO) {
        val queries = queryGenerator.generate(request, aiQueries)
            .take(maxQueries.coerceIn(1, 5))
        if (queries.isEmpty()) {
            return@withContext ImageSearchOutcome(
                warnings = listOf("Add a definition before searching for images."),
            )
        }
        val limit = perProviderLimit.coerceIn(1, 20)
        val providerOutcomes = coroutineScope {
            catalog.providers.map { provider ->
                async { searchProvider(provider, request, queries, limit) }
            }.awaitAll()
        }
        val merged = merger.merge(providerOutcomes.flatMap { it.images })
        val filtered = merged
            .filter { it.confidence != ImageConfidence.LOW && it.relevance >= MIN_RELEVANCE }
            .take(MAX_RESULTS)
        val images = filtered.ifEmpty { merged.take(MAX_RESULTS) }
        val failures = providerOutcomes.flatMap { it.failures }
        val successfulProviders = providerOutcomes
            .filter { it.successful }
            .map { it.provider }
            .distinct()
        val warnings = mutableListOf<String>()
        if (failures.isNotEmpty()) {
            warnings += "Some image sources could not be reached. Results may be limited."
        }
        if (images.isEmpty()) {
            warnings += if (successfulProviders.isEmpty()) {
                "Image search is unavailable right now. Check your connection and retry."
            } else {
                "No image clearly matched this meaning. Edit the visual description or retry."
            }
        }
        ImageSearchOutcome(
            images = images,
            warnings = warnings,
            diagnostics = ImageSearchDiagnostics(
                queriesTried = providerOutcomes
                    .flatMap { it.queriesTried }
                    .distinct(),
                providerFailures = failures,
                successfulProviders = successfulProviders,
            ),
        )
    }

    private suspend fun searchProvider(
        provider: ImageProvider,
        request: ImageSearchRequest,
        queries: List<ImageSearchQuery>,
        limit: Int,
    ): ProviderOutcome = coroutineScope {
        val queryOutcomes = queries.map { query ->
            async {
                try {
                    val raw = cachedSearch(provider, query.text, limit)
                    val scored = scorer.score(raw, request, query.text)
                    QueryOutcome(query.text, scored, null)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    QueryOutcome(
                        query = query.text,
                        images = emptyList(),
                        failure = ImageProviderFailure(
                            provider = provider.name,
                            message = error.message?.take(160) ?: "request failed",
                        ),
                    )
                }
            }
        }.awaitAll()
        ProviderOutcome(
            provider = provider.name,
            images = queryOutcomes.flatMap { it.images },
            queriesTried = queryOutcomes.map { it.query },
            successful = queryOutcomes.any { it.failure == null },
            failures = queryOutcomes.mapNotNull { it.failure },
        )
    }

    private suspend fun cachedSearch(
        provider: ImageProvider,
        query: String,
        limit: Int,
    ): List<ImageCandidate> {
        val key = "${provider.name}\u0001${query.lowercase()}\u0001$limit"
        val now = System.currentTimeMillis()
        providerCache[key]?.takeIf { now - it.at < CACHE_TTL_MS }?.let { return it.images }
        val images = provider.search(query, limit)
        if (providerCache.size > 200) providerCache.clear()
        providerCache[key] = CachedCandidates(images, now)
        return images
    }

    private data class QueryOutcome(
        val query: String,
        val images: List<ImageCandidate>,
        val failure: ImageProviderFailure?,
    )

    private data class ProviderOutcome(
        val provider: String,
        val images: List<ImageCandidate>,
        val queriesTried: List<String>,
        val successful: Boolean,
        val failures: List<ImageProviderFailure>,
    )

    private data class CachedCandidates(
        val images: List<ImageCandidate>,
        val at: Long,
    )

    private companion object {
        const val MIN_RELEVANCE = 0.16
        const val MAX_RESULTS = 12
        const val CACHE_TTL_MS = 10 * 60 * 1000L
    }
}
