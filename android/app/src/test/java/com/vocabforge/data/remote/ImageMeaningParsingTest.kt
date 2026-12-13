package com.vocabforge.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageMeaningParsingTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val ai = AiEnrichmentService(json)
    private val interpreter = ImageMeaningInterpreter(ai, ImageQueryGenerator())
    private val evaluator = AiImageRelevanceEvaluator(ai)

    @Test
    fun parsesStructuredMeaningAndKeepsQueriesSemantic() {
        val request = ImageSearchRequest(
            word = "coach",
            partOfSpeech = "noun",
            definition = "a comfortable bus used for long distances",
            otherDefinitions = listOf("a person who trains a sports team"),
        )
        val root = json.parseToJsonElement(
            """
            {
              "word": "coach",
              "selected_meaning": "a long-distance bus",
              "word_category": "concrete_object",
              "visual_concept": "long-distance bus",
              "visual_description": "a modern coach bus on a highway",
              "search_queries": ["coach bus highway", "long distance bus travel"],
              "image_style": "photograph",
              "is_abstract": false,
              "illustration_prompt": "A clean illustration of a coach bus."
            }
            """.trimIndent(),
        ).jsonObject

        val meaning = interpreter.parseMeaning(root, request)

        assertEquals(ImageWordCategory.CONCRETE_OBJECT, meaning.wordCategory)
        assertEquals("long-distance bus", meaning.visualConcept)
        assertEquals("a modern coach bus on a highway", meaning.visualDescription)
        assertEquals("coach bus highway", meaning.searchQueries.first())
        assertTrue(meaning.searchQueries.size in 2..5)
        assertFalse(meaning.isAbstract)
    }

    @Test
    fun userVisualOverrideWinsAndForcesLocalQueries() {
        val request = ImageSearchRequest(
            word = "spring",
            partOfSpeech = "noun",
            definition = "the season after winter",
        )
        val root = json.parseToJsonElement(
            """
            {
              "word_category": "concrete_object",
              "visual_concept": "coiled metal",
              "visual_description": "a metal coil",
              "search_queries": ["metal coil closeup"]
            }
            """.trimIndent(),
        ).jsonObject

        val meaning = interpreter.parseMeaning(
            root = root,
            request = request,
            visualDescriptionOverride = "a flower meadow in early spring",
        )

        assertEquals("a flower meadow in early spring", meaning.visualDescription)
        assertTrue(meaning.searchQueries.first().contains("spring flower meadow"))
        assertTrue(meaning.searchQueries.none { it.contains("coil") })
    }

    @Test
    fun abstractCategoryAlwaysMarksMeaningAbstract() {
        val request = ImageSearchRequest(
            word = "reluctant",
            partOfSpeech = "adjective",
            definition = "not willing to do something",
        )
        val root = json.parseToJsonElement(
            """
            {
              "word_category": "abstract_concept",
              "is_abstract": false,
              "visual_description": "a person hesitating before a door"
            }
            """.trimIndent(),
        ).jsonObject

        val meaning = interpreter.parseMeaning(root, request)

        assertEquals(ImageWordCategory.ABSTRACT_CONCEPT, meaning.wordCategory)
        assertTrue(meaning.isAbstract)
    }

    @Test
    fun parsesAiVeridctsAndDerivesRelevanceFromScore() {
        val root = json.parseToJsonElement(
            """
            {
              "evaluations": [
                {"id": 1, "relevant": true, "score": 0.91, "reason": "clear bus"},
                {"id": 2, "relevant": false, "score": 0.12, "reason": "wrong sense"},
                {"id": 3, "score": 0.62, "reason": "probably relevant"},
                {"id": 4, "relevant": false, "score": 0.2},
                {"id": 4, "relevant": true, "score": 0.99}
              ]
            }
            """.trimIndent(),
        ).jsonObject

        val verdicts = evaluator.parseVerdicts(root)

        assertEquals(4, verdicts.size)
        assertEquals(listOf(1, 2, 3, 4), verdicts.map { it.index })
        assertTrue(verdicts[0].relevant)
        assertFalse(verdicts[1].relevant)
        assertTrue(verdicts[2].relevant)
        assertEquals(0.62, verdicts[2].score, 0.001)
        assertFalse(verdicts[3].relevant)
    }

    @Test
    fun malformedVerdictsAreIgnored() {
        val root = json.parseToJsonElement(
            """
            {
              "evaluations": [
                {"id": 0, "relevant": true, "score": 0.9},
                {"id": "x", "relevant": true, "score": 0.9},
                {"relevant": true, "score": 0.9}
              ]
            }
            """.trimIndent(),
        ).jsonObject

        assertTrue(evaluator.parseVerdicts(root).isEmpty())
    }
}
