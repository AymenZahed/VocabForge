package com.vocabforge.data.remote

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Direct Google Images search for one word. Google sometimes serves a
 * JavaScript-only page to non-browser clients, so Bing is used as a transparent
 * fallback when no direct Google image links can be extracted.
 */
@Singleton
class GoogleImageSearchService @Inject constructor(
    private val google: GoogleImageProvider,
    private val bing: BingImageProvider,
) {
    suspend fun search(word: String, limit: Int = 40): ImageSearchOutcome = withContext(Dispatchers.IO) {
        val query = word.trim()
        if (query.isBlank()) {
            return@withContext ImageSearchOutcome(
                warnings = listOf("Enter a word before searching Google Images."),
            )
        }
        val capped = limit.coerceIn(1, 60)
        val failures = mutableListOf<ImageProviderFailure>()
        var googleSucceeded = false
        val googleImages = runCatching { google.search(query, capped) }
            .onSuccess { googleSucceeded = true }
            .onFailure {
                failures += ImageProviderFailure(
                    provider = google.name,
                    message = it.message?.take(160) ?: "request failed",
                )
            }
            .getOrDefault(emptyList())
        if (googleImages.isNotEmpty()) {
            return@withContext ImageSearchOutcome(
                images = googleImages,
                diagnostics = ImageSearchDiagnostics(
                    queriesTried = listOf(query),
                    successfulProviders = listOf(google.name),
                ),
            )
        }
        var bingSucceeded = false
        val bingImages = runCatching { bing.search(query, capped) }
            .onSuccess { bingSucceeded = true }
            .onFailure {
                failures += ImageProviderFailure(
                    provider = bing.name,
                    message = it.message?.take(160) ?: "request failed",
                )
            }
            .getOrDefault(emptyList())
        val warnings = buildList {
            if (bingImages.isNotEmpty()) {
                add("Google Images returned no direct links for \"$query\". Showing other image results.")
            } else if (googleImages.isEmpty()) {
                add("No images were found for \"$query\".")
            }
            if (failures.isNotEmpty() && bingImages.isEmpty()) {
                add("Some image sources could not be reached. Try again in a moment.")
            }
        }
        ImageSearchOutcome(
            images = bingImages,
            warnings = warnings,
            diagnostics = ImageSearchDiagnostics(
                queriesTried = listOf(query),
                providerFailures = failures,
                successfulProviders = buildList {
                    if (googleSucceeded) add(google.name)
                    if (bingSucceeded) add(bing.name)
                },
            ),
        )
    }
}
