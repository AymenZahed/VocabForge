package com.vocabforge.data.remote

/** Normalized dictionary data shared by the Cambridge and Free Dictionary providers. */
data class DictionarySense(
    val partOfSpeech: String,
    val definition: String,
    val example: String = "",
    val examples: List<String> = emptyList(),
    val cefrLevel: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

data class DictionaryLookup(
    val word: String,
    val phonetic: String = "",
    val senses: List<DictionarySense>,
    val audioUkUrl: String = "",
    val audioUsUrl: String = "",
    val audioLicense: String = "",
    val sourceName: String,
    val sourceUrl: String,
)
