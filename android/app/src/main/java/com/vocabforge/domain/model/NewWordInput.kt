package com.vocabforge.domain.model

import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.ExampleContext

data class NewExampleInput(
    val text: String,
    val translation: String = "",
    val contextType: ExampleContext = ExampleContext.GENERAL,
    val origin: ContentOrigin = ContentOrigin.USER,
)

data class NewMeaningInput(
    val partOfSpeech: String = "",
    val definition: String,
    val translation: String = "",
    val cefrLevel: String = "",
    val notes: String = "",
    val examples: List<String> = emptyList(),
    val exampleDetails: List<NewExampleInput> = emptyList(),
    val register: String = "",
    val definitionLanguage: String = "en",
    val source: String = "",
    val sourceUrl: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val origin: ContentOrigin = ContentOrigin.USER,
    val image: NewMediaInput? = null,
)

data class NewMediaInput(
    val type: MediaType,
    val remoteUrl: String = "",
    val localPath: String = "",
    val attribution: String = "",
    val license: String = "",
    val altText: String = "",
    val origin: ContentOrigin = ContentOrigin.BACKEND,
)

data class NewWordInput(
    val word: String,
    val phonetic: String = "",
    val meanings: List<NewMeaningInput>,
    val collectionId: Long? = null,
    val difficulty: Int = 0,
    val media: List<NewMediaInput> = emptyList(),
    val cardTypes: List<CardType> = listOf(CardType.RECOGNITION, CardType.PRODUCTION),
)

sealed interface AddWordResult {
    data class Added(
        val vocabularyId: Long,
        val createdVocabulary: Boolean,
        val addedMeanings: Int,
    ) : AddWordResult

    data class Invalid(val reason: String) : AddWordResult
}
