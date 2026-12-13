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
        val evaluation = if (outcome.images.isNotEmpty()) {
            relevanceEvaluator.evaluate(meaning, outcome.images, settings)
        } else {
            ImageEvaluationResult(images = emptyList())
        }
        val warnings = buildList {
            interpretation.warning?.let(::add)
            addAll(outcome.warnings)
            evaluation.warning?.let(::add)
            if (outcome.images.isNotEmpty() && evaluation.images.isEmpty()) {
                add("No image clearly matched this meaning after AI review. Edit the visual description and retry.")
            }
        }.distinct()
        return MeaningImageSearchOutcome(
            meaning = meaning,
            images = evaluation.images,
            warnings = warnings,
            diagnostics = outcome.diagnostics,
        )
    }
}
