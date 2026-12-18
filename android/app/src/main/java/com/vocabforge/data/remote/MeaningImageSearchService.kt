package com.vocabforge.data.remote

import com.vocabforge.data.preferences.AppSettings
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Full meaning-aware image flow: interpret the selected definition, search with
 * visual queries, then verify the top metadata candidates against the meaning.
 */
@Singleton
class MeaningImageSearchService @Inject constructor(
    private val interpreter: ImageMeaningInterpreter,
    private val searchService: ImageSearchService,
    private val relevanceEvaluator: AiImageRelevanceEvaluator,
) {
    suspend fun search(
        request: ImageSearchRequest,
        settings: AppSettings,
        visualDescriptionOverride: String = "",
    ): MeaningImageSearchOutcome {
        val interpretation = interpreter.interpret(
            request = request,
            settings = settings,
            visualDescriptionOverride = visualDescriptionOverride,
        )
        val meaning = interpretation.meaning
        val effectiveRequest = request.copy(
            visualConcept = meaning.visualConcept,
            visualDescription = meaning.visualDescription,
            wordCategory = meaning.wordCategory,
            isAbstract = meaning.isAbstract,
        )
        val outcome = searchService.search(
            request = effectiveRequest,
            aiQueries = meaning.searchQueries,
            maxQueries = 5,
            perProviderLimit = 10,
        )
        val localRetry = if (outcome.images.isEmpty()) {
            searchService.search(
                request = effectiveRequest,
                aiQueries = emptyList(),
                maxQueries = 5,
                perProviderLimit = 10,
            )
        } else {
            null
        }
        val candidates = outcome.images.ifEmpty { localRetry?.images.orEmpty() }
        val evaluation = if (candidates.isNotEmpty()) {
            relevanceEvaluator.evaluate(meaning, candidates, settings)
        } else {
            ImageEvaluationResult(images = emptyList())
        }
        val finalImages = evaluation.images.ifEmpty { candidates }
        val warnings = buildList {
            interpretation.warning?.let(::add)
            addAll(outcome.warnings)
            localRetry?.warnings?.let(::addAll)
            evaluation.warning?.let(::add)
            if (candidates.isNotEmpty() && evaluation.images.isEmpty()) {
                add("AI could not verify the image matches. Showing the closest results.")
            }
        }.distinct()
        return MeaningImageSearchOutcome(
            meaning = meaning,
            images = finalImages,
            warnings = warnings,
            diagnostics = outcome.diagnostics,
        )
    }
}
