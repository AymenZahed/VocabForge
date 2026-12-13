package com.vocabforge.data.remote

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSearchTest {
    private val generator = ImageQueryGenerator()
    private val scorer = ImageRelevanceScorer()
    private val merger = ImageResultMerger()

    @Test
    fun generatedQueriesSeparateAmbiguousMeanings() {
        val cases = listOf(
            Triple("coach", "a comfortable bus used for long distances", "bus"),
            Triple("coach", "a person who trains a sports team", "train"),
            Triple("bank", "a financial institution that keeps money", "financial"),
            Triple("bank", "the land along a river", "river"),
            Triple("bat", "a small animal that flies at night", "animal"),
            Triple("bat", "a piece of wood used to hit a ball in baseball", "baseball"),
            Triple("bark", "the outer covering of a tree", "tree"),
            Triple("bark", "the sound a dog makes", "dog"),
            Triple("light", "the brightness that makes things visible", "brightness"),
            Triple("light", "not heavy; easy to carry", "carry"),
            Triple("spring", "the season after winter", "season"),
            Triple("spring", "a metal coil that stores energy", "coil"),
        )
        cases.forEach { (word, definition, expected) ->
            val queries = generator.generate(
                ImageSearchRequest(
                    word = word,
                    partOfSpeech = "noun",
                    definition = definition,
                ),
            )
            assertTrue("$word should produce queries", queries.isNotEmpty())
            assertTrue(queries.size <= 5)
            assertTrue(
                "Expected '$expected' in ${queries.map { it.text }} for $word / $definition",
                queries.any { it.text.contains(expected) },
            )
        }
    }

    @Test
    fun aiQueriesComeFirstAndAiCanProvideUpToFiveQueries() {
        val queries = generator.generate(
            ImageSearchRequest(
                word = "bank",
                definition = "a financial institution that keeps money",
            ),
            aiQueries = listOf(
                "bank building interior",
                "teller counter money",
                "savings account",
                "atm machine",
                "extra query",
            ),
        )
        assertEquals(5, queries.size)
        assertEquals("bank building interior", queries.first().text)
        assertEquals(ImageQueryKind.PRIMARY, queries.first().kind)
    }

    @Test
    fun busMeaningRejectsSportsCoachImage() {
        val request = ImageSearchRequest(
            word = "coach",
            partOfSpeech = "noun",
            definition = "a comfortable bus used for long distances",
            otherDefinitions = listOf("a person who trains a sports team"),
        )
        val scored = scorer.score(
            candidates = listOf(
                candidate(
                    title = "Long distance coach bus on the road",
                    tags = listOf("bus", "coach", "travel"),
                    description = "A coach bus travelling between cities.",
                ),
                candidate(
                    title = "Sports coach training a team",
                    tags = listOf("sports", "coach", "team"),
                    description = "A coach instructs players at practice.",
                ),
            ),
            request = request,
            query = "coach long distance bus",
        )
        assertTrue(scored.any { it.title.contains("bus", ignoreCase = true) })
        assertFalse(scored.any { it.title.contains("training", ignoreCase = true) })
    }

    @Test
    fun riverBankMeaningRejectsFinancialBankImage() {
        val request = ImageSearchRequest(
            word = "bank",
            partOfSpeech = "noun",
            definition = "the land along a river",
            otherDefinitions = listOf("a financial institution that keeps money"),
        )
        val scored = scorer.score(
            candidates = listOf(
                candidate(
                    title = "Bank building with money and cash machine",
                    tags = listOf("bank", "money", "finance"),
                    description = "A financial bank on a city street.",
                ),
                candidate(
                    title = "River bank with grass and trees",
                    tags = listOf("riverbank", "river", "shore"),
                    description = "The land along a river.",
                ),
            ),
            request = request,
            query = "bank riverbank river shore",
        )
        assertTrue(scored.any { it.title.contains("River bank", ignoreCase = true) })
        assertFalse(scored.any { it.title.contains("financial", ignoreCase = true) })
    }

    @Test
    fun lightNotHeavyRejectsHeavyObject() {
        val scored = scorer.score(
            candidates = listOf(
                candidate(
                    title = "Heavy metal object",
                    tags = listOf("heavy", "metal", "object"),
                    description = "A large heavy metal block.",
                ),
                candidate(
                    title = "Lightweight object held in one hand",
                    tags = listOf("lightweight", "object"),
                    description = "An object that is easy to carry.",
                ),
            ),
            request = ImageSearchRequest(
                word = "light",
                partOfSpeech = "adjective",
                definition = "not heavy; easy to carry",
            ),
            query = "light lightweight object",
        )
        assertTrue(scored.any { it.title.contains("Lightweight", ignoreCase = true) })
        assertFalse(scored.any { it.title.contains("Heavy metal", ignoreCase = true) })
    }

    @Test
    fun mergerDeduplicatesAndKeepsBestRankedCandidate() {
        val base = candidate(
            title = "River bank",
            thumbUrl = "https://upload.wikimedia.org/example/river.jpg?width=800",
            url = "https://upload.wikimedia.org/example/river.jpg?width=1600",
        )
        val merged = merger.merge(
            listOf(
                base.copy(confidence = ImageConfidence.LOW, relevance = 0.2),
                base.copy(
                    provider = "Openverse",
                    confidence = ImageConfidence.HIGH,
                    relevance = 0.9,
                ),
            ),
        )
        assertEquals(1, merged.size)
        assertEquals(ImageConfidence.HIGH, merged.first().confidence)
        assertEquals("Openverse", merged.first().provider)
    }

    @Test
    fun providerFailureDoesNotHideAnotherProvidersResults() = runBlocking {
        val broken = FakeProvider("Broken") { throw IOException("timed out") }
        val working = FakeProvider("Working") {
            listOf(
                candidate(
                    title = "River bank with grass",
                    tags = listOf("riverbank", "river", "shore"),
                    description = "The land along a river.",
                    provider = "Working",
                ),
                candidate(
                    title = "River shore and water",
                    tags = listOf("river", "shore", "water"),
                    description = "Land beside a river.",
                    provider = "Working",
                ),
                candidate(
                    title = "Grassy riverbank",
                    tags = listOf("riverbank", "grass", "land"),
                    description = "A river bank covered in grass.",
                    provider = "Working",
                ),
            )
        }
        val service = service(broken, working)
        val outcome = service.search(
            ImageSearchRequest(
                word = "bank",
                partOfSpeech = "noun",
                definition = "the land along a river",
                otherDefinitions = listOf("a financial institution"),
            ),
        )
        assertTrue(outcome.images.isNotEmpty())
        assertTrue(outcome.diagnostics.successfulProviders.contains("Working"))
        assertTrue(outcome.diagnostics.providerFailures.any { it.provider == "Broken" })
        assertTrue(outcome.warnings.any { it.contains("Some image sources") })
        assertFalse(outcome.warnings.any { it.contains("timed out") })
    }

    @Test
    fun allProvidersFailingIsReportedAsUnavailable() = runBlocking {
        val service = service(
            FakeProvider("Commons") { throw IOException("HTTP 502") },
            FakeProvider("Openverse") { throw IOException("HTTP 503") },
        )
        val outcome = service.search(
            ImageSearchRequest(
                word = "spring",
                partOfSpeech = "noun",
                definition = "the season after winter",
            ),
        )
        assertTrue(outcome.images.isEmpty())
        assertTrue(outcome.warnings.any { it.contains("Image search is unavailable") })
        assertFalse(outcome.warnings.any { it.contains("HTTP") })
        assertEquals(
            setOf("Commons", "Openverse"),
            outcome.diagnostics.providerFailures.map { it.provider }.toSet(),
        )
    }

    private fun service(vararg providers: ImageProvider) = ImageSearchService(
        catalog = ImageProviderCatalog(providers.toList()),
        queryGenerator = generator,
        scorer = scorer,
        merger = merger,
    )

    private fun candidate(
        title: String,
        tags: List<String> = emptyList(),
        description: String = "",
        thumbUrl: String = "https://upload.wikimedia.org/example/${title.hashCode()}.jpg",
        url: String = thumbUrl,
        provider: String = "Wikimedia Commons",
    ) = ImageCandidate(
        title = title,
        thumbUrl = thumbUrl,
        url = url,
        pageUrl = "https://commons.wikimedia.org/wiki/File:Example.jpg",
        license = "CC BY-SA 4.0",
        attribution = "Example",
        provider = provider,
        source = provider,
        description = description,
        tags = tags,
    )

    private class FakeProvider(
        override val name: String,
        private val block: suspend (String) -> List<ImageCandidate>,
    ) : ImageProvider {
        override suspend fun search(query: String, limit: Int): List<ImageCandidate> = block(query)
    }
}
