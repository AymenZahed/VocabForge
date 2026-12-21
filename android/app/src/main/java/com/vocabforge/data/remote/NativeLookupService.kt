package com.vocabforge.data.remote

import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.DictionarySource
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.NewMediaInput
import com.vocabforge.domain.model.NewWordInput
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * On-device port of the optional Python backend: Cambridge Learner's Dictionary
 * first and Wikimedia audio fallback. Images are
 * chosen per meaning in Create Word, after the user selects the definition.
 */
@Singleton
class NativeLookupService @Inject constructor(
    private val json: Json,
    private val cambridge: CambridgeProvider,
    private val oxford: OxfordProvider,
) {
    suspend fun lookup(
        word: String,
        source: DictionarySource = DictionarySource.CAMBRIDGE,
    ): Result<BackendLookup> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = normalize(word)
                val warnings = mutableListOf<String>()
                val lookup = lookupEntry(normalized, source, warnings)
                val input = buildInput(lookup, warnings)
                BackendLookup(
                    input = input,
                    warnings = warnings,
                    origin = ContentOrigin.DICTIONARY,
                )
            }
        }

    private suspend fun lookupEntry(
        word: String,
        source: DictionarySource,
        warnings: MutableList<String>,
    ): DictionaryLookup {
        val label = when (source) {
            DictionarySource.CAMBRIDGE -> "Cambridge"
            DictionarySource.OXFORD -> "Oxford"
        }
        val entry = try {
            when (source) {
                DictionarySource.CAMBRIDGE -> cambridge.lookup(word)
                DictionarySource.OXFORD -> oxford.lookup(word)
            }
        } catch (error: Exception) {
            warnings += "$label: ${error.message}"
            null
        }
        if (entry != null) return entry

        val suggestions = try {
            when (source) {
                DictionarySource.CAMBRIDGE -> cambridge.suggest(word)
                DictionarySource.OXFORD -> oxford.suggest(word)
            }
        } catch (error: Exception) {
            warnings += "$label suggestions: ${error.message}"
            emptyList()
        }
        if (suggestions.isNotEmpty()) {
            throw DictionarySuggestionsException(word, suggestions, warnings.toList())
        }
        throw IOException("No $label dictionary entry found for \"$word\".")
    }

    private suspend fun buildInput(
        lookup: DictionaryLookup,
        warnings: MutableList<String>,
    ): NewWordInput {
        val origin = ContentOrigin.DICTIONARY
        val meanings = lookup.senses
            .distinctBy { it.partOfSpeech to it.definition }
            .map { sense ->
                val examples = sense.examples.ifEmpty {
                    sense.example.takeIf { it.isNotBlank() }?.let(::listOf).orEmpty()
                }
                NewMeaningInput(
                    partOfSpeech = sense.partOfSpeech,
                    definition = sense.definition,
                    cefrLevel = sense.cefrLevel,
                    examples = examples,
                    exampleDetails = examples.map {
                        NewExampleInput(text = it, origin = origin)
                    },
                    source = lookup.sourceName,
                    sourceUrl = lookup.sourceUrl,
                    synonyms = sense.synonyms.distinct().take(8),
                    antonyms = sense.antonyms.distinct().take(8),
                    origin = origin,
                )
            }

        val media = mutableListOf<NewMediaInput>()
        fun addAudio(accent: MediaType, url: String, license: String, attribution: String) {
            if (url.isBlank()) return
            media += NewMediaInput(
                type = accent,
                remoteUrl = url,
                attribution = attribution,
                license = license,
                origin = origin,
            )
        }
        addAudio(MediaType.UK_AUDIO, lookup.audioUkUrl, lookup.audioLicense, lookup.sourceName)
        addAudio(MediaType.US_AUDIO, lookup.audioUsUrl, lookup.audioLicense, lookup.sourceName)

        if (lookup.audioUkUrl.isBlank() || lookup.audioUsUrl.isBlank()) {
            val commons = runCatching { findCommonsAudio(lookup.word) }.getOrDefault(emptyMap())
            if (lookup.audioUkUrl.isBlank()) {
                addAudio(MediaType.UK_AUDIO, commons["uk"].orEmpty(), "CC", "Wikimedia Commons")
            }
            if (lookup.audioUsUrl.isBlank()) {
                addAudio(MediaType.US_AUDIO, commons["us"].orEmpty(), "CC", "Wikimedia Commons")
            }
        }

        return NewWordInput(
            word = lookup.word,
            phonetic = lookup.phonetic,
            meanings = meanings,
            media = media,
        )
    }

    private fun findCommonsAudio(word: String): Map<String, String> {
        val titles = "File:En-uk-$word.ogg|File:En-us-$word.ogg"
        val params = buildString {
            append("action=query&format=json&titles=")
            append(encode(titles))
            append("&prop=imageinfo&iiprop=url")
        }
        val payload = fetch("$COMMONS_API?$params")
        val root = json.parseToJsonElement(payload) as? JsonObject ?: return emptyMap()
        val pages = root.objectOrNull("query")?.objectOrNull("pages") ?: return emptyMap()
        val result = mutableMapOf<String, String>()
        pages.values.forEach { pageElement ->
            val page = pageElement as? JsonObject ?: return@forEach
            val title = page.string("title").lowercase()
            val url = (page.array("imageinfo").firstOrNull() as? JsonObject)
                ?.string("url").orEmpty()
            if (url.isBlank()) return@forEach
            when {
                "en-uk-" in title -> result["uk"] = url
                "en-us-" in title -> result["us"] = url
            }
        }
        return result
    }

    private fun fetch(url: String): String {
        var lastError: IOException? = null
        repeat(2) { attempt ->
            try {
                return fetchOnce(url)
            } catch (error: IOException) {
                lastError = error
                if (attempt == 0 && error.message?.contains("HTTP 429") == true) {
                    Thread.sleep(1_200)
                } else {
                    throw error
                }
            }
        }
        throw lastError ?: IOException("Request failed.")
    }

    private fun fetchOnce(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                if (url.contains("wikimedia.org")) COMMONS_USER_AGENT else USER_AGENT,
            )
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code == 404) throw IOException("No dictionary entry found.")
            if (code == 429) {
                throw IOException("HTTP 429: rate-limited. Try again in a minute.")
            }
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IOException("Request returned HTTP $code${detail?.let { ": ${it.take(160)}" } ?: ""}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun normalize(raw: String): String {
        val word = raw.trim().replace(Regex("\\s+"), " ")
        if (!WORD_RE.matches(word)) {
            throw IOException("Enter a single English word (letters, apostrophe, hyphen).")
        }
        return word.lowercase()
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.array(key: String): List<JsonElement> =
        (this[key] as? JsonArray)?.toList().orEmpty()

    private fun JsonObject.stringList(key: String): List<String> =
        array(key).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.filter { it.isNotBlank() }

    private fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

    private fun String.stripHtml(): String = replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private companion object {
        const val COMMONS_API = "https://commons.wikimedia.org/w/api.php"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
        const val COMMONS_USER_AGENT =
            "VocabForge/1.0 (Android vocabulary study app)"
        val WORD_RE = Regex("^[A-Za-z][A-Za-z' -]{0,40}$")
    }
}

