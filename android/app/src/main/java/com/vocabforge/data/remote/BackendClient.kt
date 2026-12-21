package com.vocabforge.data.remote

import com.vocabforge.data.export.AnkiExporter
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.NewMediaInput
import com.vocabforge.domain.model.NewWordInput
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class LookupRequest(
    val word: String,
    @SerialName("generate_ai") val generateAi: Boolean = false,
    @SerialName("include_image") val includeImage: Boolean = false,
    @SerialName("dictionary_source") val dictionarySource: String = "cambridge",
)

@Serializable
private data class BackendMedia(
    @SerialName("audio_uk") val audioUk: String = "",
    @SerialName("audio_us") val audioUs: String = "",
    @SerialName("audio_tts") val audioTts: String = "",
    val image: String = "",
)

@Serializable
private data class BackendMeaning(
    @SerialName("part_of_speech") val partOfSpeech: String = "",
    val definition: String = "",
    val examples: List<String> = emptyList(),
    @SerialName("cefr_level") val cefrLevel: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    @SerialName("word_forms") val wordForms: List<String> = emptyList(),
    val register: String = "",
    @SerialName("source_name") val sourceName: String = "",
    @SerialName("source_url") val sourceUrl: String = "",
)

@Serializable
private data class BackendWordResponse(
    val word: String = "",
    val phonetic: String = "",
    @SerialName("part_of_speech") val partOfSpeech: String = "",
    val definition: String = "",
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    @SerialName("word_forms") val wordForms: List<String> = emptyList(),
    val register: String = "",
    val meanings: List<BackendMeaning> = emptyList(),
    @SerialName("definition_language") val definitionLanguage: String = "en",
    @SerialName("source_name") val sourceName: String = "",
    @SerialName("source_url") val sourceUrl: String = "",
    val media: BackendMedia = BackendMedia(),
    @SerialName("image_source") val imageSource: String = "",
    @SerialName("image_license") val imageLicense: String = "",
    @SerialName("image_attribution") val imageAttribution: String = "",
    val explanation: String = "",
    val warnings: List<String> = emptyList(),
)

data class BackendLookup(
    val input: NewWordInput,
    val warnings: List<String>,
    val origin: ContentOrigin = ContentOrigin.BACKEND,
)

data class AnkiExportWord(
    val word: String,
    val phonetic: String = "",
    val partOfSpeech: String = "",
    val definition: String = "",
    val translation: String = "",
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val register: String = "",
    val cefrLevel: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val audioUkPath: String = "",
    val audioUsPath: String = "",
    val audioTtsPath: String = "",
    val imagePath: String = "",
    val imageAttribution: String = "",
    val imageLicense: String = "",
    val imageSource: String = "",
)

@Serializable
private data class AnkiWordDto(
    val word: String,
    val phonetic: String = "",
    @SerialName("part_of_speech") val partOfSpeech: String = "",
    val definition: String = "",
    val translation: String = "",
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    @SerialName("word_forms") val wordForms: List<String> = emptyList(),
    val register: String = "",
    @SerialName("cefr_level") val cefrLevel: String = "",
    @SerialName("source_name") val sourceName: String = "",
    @SerialName("source_url") val sourceUrl: String = "",
)

@Serializable
private data class AnkiExportRequest(
    val words: List<AnkiWordDto>,
    @SerialName("deck_name") val deckName: String = "VocabForge",
)

@Singleton
class BackendClient @Inject constructor(
    private val json: Json,
    private val nativeLookup: NativeLookupService,
    private val ankiExporter: AnkiExporter,
) {
    suspend fun exportAnki(
        baseUrl: String,
        words: List<AnkiExportWord>,
        deckName: String = "VocabForge",
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext ankiExporter.export(words, deckName)
        }
        exportAnkiRemote(baseUrl, words, deckName).recoverCatching { remoteError ->
            ankiExporter.export(words, deckName).getOrElse { nativeError ->
                throw IOException(
                    "Backend export failed (${remoteError.message}); " +
                        "on-device export failed (${nativeError.message})",
                )
            }
        }
    }

    private suspend fun exportAnkiRemote(
        baseUrl: String,
        words: List<AnkiExportWord>,
        deckName: String,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = baseUrl.trimEnd('/') + "/api/v1/export/anki"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                val body = json.encodeToString(
                    AnkiExportRequest(
                        words = words.map {
                            AnkiWordDto(
                                word = it.word,
                                phonetic = it.phonetic,
                                partOfSpeech = it.partOfSpeech,
                                definition = it.definition,
                                translation = it.translation,
                                examples = it.examples,
                                synonyms = it.synonyms,
                                antonyms = it.antonyms,
                                collocations = it.collocations,
                                wordForms = it.wordForms,
                                register = it.register,
                                cefrLevel = it.cefrLevel,
                                sourceName = it.sourceName,
                                sourceUrl = it.sourceUrl,
                            )
                        },
                        deckName = deckName,
                    ),
                )
                connection.outputStream.use { it.write(body.toByteArray()) }
                if (connection.responseCode !in 200..299) {
                    val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                        ?: "HTTP ${connection.responseCode}"
                    throw IOException(error.take(300))
                }
                connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun lookup(
        baseUrl: String,
        word: String,
        generateAi: Boolean,
        source: DictionarySource = DictionarySource.CAMBRIDGE,
    ): Result<BackendLookup> = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            return@withContext nativeLookup.lookup(word, source)
        }
        lookupRemote(baseUrl, word, generateAi, source).recoverCatching { remoteError ->
            val native = nativeLookup.lookup(word, source)
            native.getOrElse { nativeError ->
                if (nativeError is DictionarySuggestionsException) throw nativeError
                throw remoteError
            }.let { result ->
                if (result.warnings.any { it.startsWith("Backend") }) {
                    result
                } else {
                    result.copy(
                        warnings = result.warnings + "Backend unavailable: ${remoteError.message}",
                    )
                }
            }
        }.mapCatching { result ->
            val definition = result.input.meanings.firstOrNull()?.definition.orEmpty()
            if (definition.isNotBlank()) {
                result
            } else {
                nativeLookup.lookup(word, source).getOrThrow()
            }
        }
    }

    private suspend fun lookupRemote(
        baseUrl: String,
        word: String,
        generateAi: Boolean,
        source: DictionarySource,
    ): Result<BackendLookup> = withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = baseUrl.trimEnd('/') + "/api/v1/lookup"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                val body = json.encodeToString(
                    LookupRequest(
                        word = word,
                        generateAi = generateAi,
                        dictionarySource = source.name.lowercase(),
                    ),
                )
                connection.outputStream.use { it.write(body.toByteArray()) }
                if (connection.responseCode !in 200..299) {
                    val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                        ?: "HTTP ${connection.responseCode}"
                    throw IOException(error.take(300))
                }
                val text = connection.inputStream.bufferedReader().use { it.readText() }
                val response = json.decodeFromString<BackendWordResponse>(text)
                val base = baseUrl.trimEnd('/')
                fun absolute(path: String): String = when {
                    path.isBlank() -> ""
                    path.startsWith("http://") || path.startsWith("https://") -> path
                    path.startsWith("/") -> base + path
                    else -> "$base/$path"
                }
                val origin = if (generateAi) ContentOrigin.AI else ContentOrigin.DICTIONARY
                val media = buildList {
                    response.media.audioUk.takeIf { it.isNotBlank() }?.let {
                        add(NewMediaInput(MediaType.UK_AUDIO, remoteUrl = absolute(it), origin = origin))
                    }
                    response.media.audioUs.takeIf { it.isNotBlank() }?.let {
                        add(NewMediaInput(MediaType.US_AUDIO, remoteUrl = absolute(it), origin = origin))
                    }
                    response.media.audioTts.takeIf { it.isNotBlank() }?.let {
                        add(NewMediaInput(MediaType.TTS, remoteUrl = absolute(it), origin = origin))
                    }
                    response.media.image.takeIf { it.isNotBlank() }?.let {
                        add(
                            NewMediaInput(
                                type = MediaType.IMAGE,
                                remoteUrl = absolute(it),
                                attribution = response.imageAttribution,
                                license = response.imageLicense,
                                origin = origin,
                            ),
                        )
                    }
                }
                val definition = response.definition.ifBlank {
                    response.explanation.ifBlank { "" }
                }
                val meanings = response.meanings.mapNotNull { meaning ->
                    val text = meaning.definition.trim()
                    if (text.isBlank()) return@mapNotNull null
                    NewMeaningInput(
                        partOfSpeech = meaning.partOfSpeech,
                        definition = text,
                        examples = meaning.examples,
                        exampleDetails = meaning.examples.map {
                            NewExampleInput(text = it, origin = origin)
                        },
                        cefrLevel = meaning.cefrLevel,
                        register = meaning.register,
                        definitionLanguage = response.definitionLanguage,
                        source = meaning.sourceName.ifBlank { response.sourceName },
                        sourceUrl = meaning.sourceUrl.ifBlank { response.sourceUrl },
                        synonyms = meaning.synonyms,
                        antonyms = meaning.antonyms,
                        collocations = meaning.collocations,
                        wordForms = meaning.wordForms,
                        origin = origin,
                    )
                }.ifEmpty {
                    listOf(
                        NewMeaningInput(
                            partOfSpeech = response.partOfSpeech,
                            definition = definition,
                            examples = response.examples,
                            exampleDetails = response.examples.map {
                                NewExampleInput(text = it, origin = origin)
                            },
                            notes = response.explanation.takeIf {
                                it.isNotBlank() && it != definition
                            }.orEmpty(),
                            register = response.register,
                            definitionLanguage = response.definitionLanguage,
                            source = response.sourceName,
                            sourceUrl = response.sourceUrl,
                            synonyms = response.synonyms,
                            antonyms = response.antonyms,
                            collocations = response.collocations,
                            wordForms = response.wordForms,
                            origin = origin,
                        ),
                    )
                }
                BackendLookup(
                    input = NewWordInput(
                        word = response.word.ifBlank { word },
                        phonetic = response.phonetic,
                        meanings = meanings,
                        media = media,
                    ),
                    warnings = response.warnings,
                    origin = origin,
                )
            } finally {
                connection.disconnect()
            }
        }
    }
}
