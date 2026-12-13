package com.vocabforge.data.remote

import java.io.IOException

class DictionarySuggestionsException(
    val word: String,
    val suggestions: List<String>,
    val lookupWarnings: List<String> = emptyList(),
) : IOException("No dictionary entry found for \"$word\".")
