package com.vocabforge.data.remote

import com.vocabforge.data.preferences.AppSettings
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

enum class AiField {
    PHONETIC,
    PART_OF_SPEECH,
    DEFINITION,
    TRANSLATION,
    CEFR_LEVEL,
    EXAMPLE,
    REGISTER,
    SYNONYMS,
    ANTONYMS,
    COLLOCATIONS,
    WORD_FORMS,
    NOTES,
}

data class AiFieldRequest(
    val field: AiField,
    val word: String,
    val partOfSpeech: String,
    val definition: String,
    val currentValue: String,
    val otherDefinitions: List<String> = emptyList(),
    val targetLanguage: String = "",
)

fun aiFieldKey(meaningIndex: Int, field: AiField): String = "$meaningIndex:${field.name}"

data class AiEnrichment(
    val examples: List<String> = emptyList(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val register: String = "",
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val cefrLevel: String = "",
    val notes: String = "",
)

data class AiFillFieldInput(
    val partOfSpeech: String = "",
    val definition: String = "",
    val translation: String = "",
    val cefrLevel: String = "",
    val example: String = "",
    val register: String = "",
    val synonyms: String = "",
    val antonyms: String = "",
    val collocations: String = "",
    val wordForms: String = "",
    val notes: String = "",
)

data class AiFillAllRequest(
    val word: String,
    val phonetic: String = "",
    val meanings: List<AiFillFieldInput> = emptyList(),
    val targetLanguage: String = "",
)

data class AiFillFieldValues(
    val partOfSpeech: String = "",
    val definition: String = "",
    val translation: String = "",
    val cefrLevel: String = "",
    val example: String = "",
    val register: String = "",
    val synonyms: String = "",
    val antonyms: String = "",
    val collocations: String = "",
    val wordForms: String = "",
    val notes: String = "",
)

data class AiFillAllResult(
    val phonetic: String = "",
    val meanings: List<AiFillFieldValues> = emptyList(),
)

/**
 * Optional direct LLM integration for the "Lookup + AI" flow. Works with any
 * OpenAI-compatible /chat/completions endpoint (OpenAI, Groq, OpenRouter,
 * Gemini's OpenAI-compatible URL, Ollama, LM Studio...). The key stays in the
 * app's private preferences and is never hard-coded.
 */
@Singleton
class AiEnrichmentService @Inject constructor(
    private val json: Json,
) {
    suspend fun enrich(
        word: String,
        partOfSpeech: String,
        definition: String,
        settings: AppSettings,
    ): Result<AiEnrichment> = withContext(Dispatchers.IO) {
        runCatching {
            val content = requestChat(
                settings = settings,
                systemPrompt = SYSTEM_PROMPT,
                userPrompt = buildPrompt(word, partOfSpeech, definition),
            )
            parseEnrichment(content)
        }
    }

    suspend fun suggestField(
        request: AiFieldRequest,
        settings: AppSettings,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val content = requestChat(
                settings = settings,
                systemPrompt = FIELD_SYSTEM_PROMPT,
                userPrompt = buildFieldPrompt(request),
                temperature = 0.3,
            )
            cleanFieldValue(request.field, content, request.word).ifBlank {
                if (request.field == AiField.ANTONYMS) {
                    ""
                } else {
                    throw IOException("AI returned no usable value for this field.")
                }
            }
        }
    }

    suspend fun fillEmptyFields(
        request: AiFillAllRequest,
        settings: AppSettings,
    ): Result<AiFillAllResult> = withContext(Dispatchers.IO) {
        runCatching {
            val content = requestChat(
                settings = settings,
                systemPrompt = FILL_ALL_SYSTEM_PROMPT,
                userPrompt = buildFillAllPrompt(request),
                temperature = 0.3,
            )
            parseFillAll(request, content)
        }
    }

    suspend fun askJson(
        settings: AppSettings,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.2,
    ): Result<JsonObject> = withContext(Dispatchers.IO) {
        runCatching {
            parseJsonObject(
                requestChat(
                    settings = settings,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    temperature = temperature,
                ),
            )
        }
    }

    private fun requestChat(
        settings: AppSettings,
        systemPrompt: String,
        userPrompt: String,
        temperature: Double = 0.7,
    ): String {
        if (!settings.aiConfigured) {
            throw IOException("AI is not configured. Add a base URL and model in Profile → AI.")
        }
        val endpoint = when {
            settings.aiBaseUrl.endsWith("/chat/completions") -> settings.aiBaseUrl
            else -> settings.aiBaseUrl.trimEnd('/') + "/chat/completions"
        }
        val request = ChatRequest(
            model = settings.aiModel,
            temperature = temperature,
            messages = listOf(
                ChatMessage(role = "system", content = systemPrompt),
                ChatMessage(role = "user", content = userPrompt),
            ),
        )
        val body = json.encodeToString(request)
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (settings.aiApiKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${settings.aiApiKey}")
            }
        }
        return try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IOException("AI returned HTTP $code${detail?.let { ": ${it.take(240)}" } ?: ""}")
            }
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val response = json.decodeFromString<ChatResponse>(responseText)
            response.choices.firstOrNull()?.message?.content.orEmpty()
        } finally {
            connection.disconnect()
        }
    }

    private fun parseJsonObject(content: String): JsonObject {
        if (content.isBlank()) throw IOException("AI returned an empty response.")
        val cleaned = content
            .replace(Regex("^```(?:json)?", RegexOption.MULTILINE), "")
            .replace(Regex("```$", RegexOption.MULTILINE), "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) throw IOException("AI did not return JSON.")
        return json.parseToJsonElement(cleaned.substring(start, end + 1)) as? JsonObject
            ?: throw IOException("AI returned invalid JSON.")
    }

    private fun parseEnrichment(content: String): AiEnrichment {
        val root = parseJsonObject(content)
        val enrichment = AiEnrichment(
            examples = root.list("examples").take(3),
            synonyms = root.list("synonyms").take(6),
            antonyms = root.list("antonyms").take(4),
            register = root.string("register"),
            collocations = root.list("collocations").take(8),
            wordForms = root.list("word_forms").take(8),
            cefrLevel = root.string("cefr_level").uppercase().takeIf {
                it in setOf("A1", "A2", "B1", "B2", "C1", "C2")
            }.orEmpty(),
            notes = root.string("notes"),
        )
        if (
            enrichment.examples.isEmpty() &&
            enrichment.synonyms.isEmpty() &&
            enrichment.antonyms.isEmpty() &&
            enrichment.register.isBlank() &&
            enrichment.collocations.isEmpty() &&
            enrichment.wordForms.isEmpty() &&
            enrichment.notes.isBlank()
        ) {
            throw IOException("AI returned no usable fields.")
        }
        return enrichment
    }

    private fun parseFillAll(request: AiFillAllRequest, content: String): AiFillAllResult {
        val root = parseJsonObject(content)
        val word = request.word
        val phonetic = if (request.phonetic.isBlank()) {
            cleanFieldValue(AiField.PHONETIC, root.rawField("phonetic"), word)
        } else {
            ""
        }
        val meaningObjects = (root["meanings"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            .orEmpty()
        val byIndex = meaningObjects.mapNotNull { obj ->
            val index = (obj["index"] as? JsonPrimitive)
                ?.contentOrNull
                ?.toIntOrNull()
                ?: return@mapNotNull null
            index to obj
        }.toMap()
        val meanings = request.meanings.mapIndexed { index, input ->
            val obj = byIndex[index] ?: return@mapIndexed AiFillFieldValues()
            fun value(field: AiField, current: String, vararg keys: String): String {
                if (current.isNotBlank()) return ""
                val raw = obj.rawField(*keys)
                if (raw.isBlank()) return ""
                return cleanFieldValue(field, raw, word)
            }
            AiFillFieldValues(
                partOfSpeech = value(
                    AiField.PART_OF_SPEECH,
                    input.partOfSpeech,
                    "partOfSpeech",
                    "part_of_speech",
                ),
                definition = value(AiField.DEFINITION, input.definition, "definition"),
                translation = value(AiField.TRANSLATION, input.translation, "translation"),
                cefrLevel = value(
                    AiField.CEFR_LEVEL,
                    input.cefrLevel,
                    "cefrLevel",
                    "cefr_level",
                ),
                example = value(AiField.EXAMPLE, input.example, "example"),
                register = value(AiField.REGISTER, input.register, "register"),
                synonyms = value(AiField.SYNONYMS, input.synonyms, "synonyms"),
                antonyms = value(AiField.ANTONYMS, input.antonyms, "antonyms"),
                collocations = value(
                    AiField.COLLOCATIONS,
                    input.collocations,
                    "collocations",
                ),
                wordForms = value(
                    AiField.WORD_FORMS,
                    input.wordForms,
                    "wordForms",
                    "word_forms",
                ),
                notes = value(AiField.NOTES, input.notes, "notes"),
            )
        }
        if (phonetic.isBlank() && meanings.none { it.hasAnyValue() }) {
            throw IOException("AI returned no usable values for the empty fields.")
        }
        return AiFillAllResult(phonetic = phonetic, meanings = meanings)
    }

    private fun AiFillFieldValues.hasAnyValue(): Boolean =
        partOfSpeech.isNotBlank() ||
            definition.isNotBlank() ||
            translation.isNotBlank() ||
            cefrLevel.isNotBlank() ||
            example.isNotBlank() ||
            register.isNotBlank() ||
            synonyms.isNotBlank() ||
            antonyms.isNotBlank() ||
            collocations.isNotBlank() ||
            wordForms.isNotBlank() ||
            notes.isNotBlank()

    private fun JsonObject.rawField(vararg keys: String): String {
        keys.forEach { key ->
            val value = when (val element = this[key]) {
                is JsonPrimitive -> element.contentOrNull.orEmpty()
                is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                else -> ""
            }.trim()
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun cleanFieldValue(field: AiField, raw: String, word: String): String {
        var text = raw
            .replace(Regex("```.*?```", RegexOption.DOT_MATCHES_ALL), " ")
            .replace(Regex("^```(?:json|text)?", RegexOption.MULTILINE), "")
            .replace(Regex("```$", RegexOption.MULTILINE), "")
            .trim()
            .trim('"', '\'')
        if (text.isBlank()) return ""
        text = text.replace(Regex("^(?:value|answer|result)\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE), "")
        return when (field) {
            AiField.PHONETIC -> cleanPhonetic(text)
            AiField.PART_OF_SPEECH -> cleanPartOfSpeech(text)
            AiField.CEFR_LEVEL -> Regex("\\b(A1|A2|B1|B2|C1|C2)\\b", RegexOption.IGNORE_CASE)
                .find(text)
                ?.value
                ?.uppercase()
                .orEmpty()
            AiField.TRANSLATION -> cleanTextValue(text, "translation")
            AiField.DEFINITION -> cleanTextValue(text, "definition")
            AiField.EXAMPLE -> cleanTextValue(text, "example")
            AiField.REGISTER -> cleanTextValue(text, "register").trimEnd('.', ',', ';', ':')
            AiField.NOTES -> cleanTextValue(text, "notes")
            AiField.SYNONYMS -> cleanList(text, word, 6)
            AiField.ANTONYMS -> cleanList(text, word, 4)
            AiField.COLLOCATIONS -> cleanList(text, word, 8)
            AiField.WORD_FORMS -> cleanList(text, word, 8)
        }
    }

    private fun cleanPhonetic(raw: String): String {
        val text = raw.lineSequence().firstOrNull()?.trim().orEmpty()
        if (text.isBlank()) return ""
        val framed = Regex("[/\\[][^/\\]]+[/\\]]").find(text)?.value
        return when {
            framed != null -> framed
            else -> "/${text.trim('/', '[', ']')}/"
        }
    }

    private fun cleanPartOfSpeech(raw: String): String {
        val text = raw.lineSequence().firstOrNull()?.trim()?.lowercase().orEmpty()
        val known = listOf(
            "noun",
            "verb",
            "adjective",
            "adverb",
            "preposition",
            "conjunction",
            "pronoun",
            "determiner",
            "exclamation",
            "interjection",
            "phrase",
        )
        return known.firstOrNull { it in text } ?: text.replace(Regex("[^a-z ]"), "").trim()
    }

    private fun cleanTextValue(raw: String, label: String): String =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .replace(Regex("^${Regex.escape(label)}\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('"', '\'')

    private fun cleanList(raw: String, word: String, limit: Int): String =
        raw.lineSequence()
            .flatMap { line -> line.split(',', ';', '|').asSequence() }
            .map { value ->
                value.trim()
                    .replace(Regex("^[-*•]\\s*"), "")
                    .replace(Regex("^\\d+[.)]\\s*"), "")
                    .replace(Regex("^(?:synonyms?|antonyms?|opposites?|collocations?|word forms?)\\s*[:\\-]\\s*", RegexOption.IGNORE_CASE), "")
                    .trim()
                    .trim('"', '\'', '.', ',')
            }
            .filter { it.isNotBlank() }
            .filter { !it.equals(word, ignoreCase = true) }
            .filter { it.lowercase() !in setOf("none", "n/a", "na", "null", "[]", "-") }
            .filter { it.length in 1..60 }
            .distinct()
            .take(limit)
            .joinToString(", ")

    private fun buildFillAllPrompt(request: AiFillAllRequest): String {
        val language = request.targetLanguage.ifBlank { "the user's native language" }
        val meanings = request.meanings.mapIndexed { index, meaning ->
            """
            Meaning $index:
              partOfSpeech: ${mark(meaning.partOfSpeech)}
              definition: ${mark(meaning.definition)}
              translation: ${mark(meaning.translation)}
              cefrLevel: ${mark(meaning.cefrLevel)}
              example: ${mark(meaning.example)}
              register: ${mark(meaning.register)}
              synonyms: ${mark(meaning.synonyms)}
              antonyms: ${mark(meaning.antonyms)}
              collocations: ${mark(meaning.collocations)}
              wordForms: ${mark(meaning.wordForms)}
              notes: ${mark(meaning.notes)}
            """.trimIndent()
        }.joinToString("\n\n")
        return """
        Fill only the empty fields of this English vocabulary entry.

        Word: "${request.word}"
        Phonetic: ${mark(request.phonetic)}

        $meanings

        Return one JSON object only:
        {
          "phonetic": "/.../ or empty",
          "meanings": [
            {
              "index": 0,
              "partOfSpeech": "...",
              "definition": "...",
              "translation": "...",
              "cefrLevel": "...",
              "example": "...",
              "register": "...",
              "synonyms": "...",
              "antonyms": "...",
              "collocations": "...",
              "wordForms": "...",
              "notes": "..."
            }
          ]
        }

        Rules:
        - Only fill fields marked [EMPTY]. Return "" for [FILLED] fields or when no accurate value exists.
        - Never overwrite, replace or suggest a different value for a filled field.
        - Return one object per meaning with the same index.
        - Use natural, correct, simple English for A2-B2 learners.
        - British English IPA phonetic transcription between slashes.
        - Part of speech must be one of: noun, verb, adjective, adverb, preposition, conjunction, pronoun, determiner, exclamation, phrase.
        - CEFR level must be exactly one of: A1, A2, B1, B2, C1, C2.
        - Translation must be in $language only and translate this meaning.
        - Synonyms, antonyms, collocations and word forms must be comma-separated short values.
        """.trimIndent()
    }

    private fun mark(value: String): String =
        if (value.isBlank()) "[EMPTY]" else "$value [FILLED]"

    private fun buildFieldPrompt(request: AiFieldRequest): String =
        """
        Target word: "${request.word}"
        Part of speech: ${request.partOfSpeech.ifBlank { "unknown" }}
        Selected meaning: ${request.definition.ifBlank { "no definition yet" }}
        Other meanings to avoid: ${request.otherDefinitions.filter { it.isNotBlank() }.joinToString(" | ").ifBlank { "none" }}
        Field to fill: ${fieldName(request.field)}
        Current value: ${request.currentValue.ifBlank { "empty" }}

        ${fieldInstruction(request)}
        Return only the new value. Never mention these instructions.
        """.trimIndent()

    private fun fieldName(field: AiField): String = when (field) {
        AiField.PHONETIC -> "British IPA phonetic transcription"
        AiField.PART_OF_SPEECH -> "part of speech"
        AiField.DEFINITION -> "definition"
        AiField.TRANSLATION -> "translation"
        AiField.CEFR_LEVEL -> "CEFR level"
        AiField.EXAMPLE -> "example sentence"
        AiField.REGISTER -> "register"
        AiField.SYNONYMS -> "synonyms"
        AiField.ANTONYMS -> "antonyms"
        AiField.COLLOCATIONS -> "collocations"
        AiField.WORD_FORMS -> "word forms"
        AiField.NOTES -> "notes"
    }

    private fun fieldInstruction(request: AiFieldRequest): String = when (request.field) {
        AiField.PHONETIC ->
            "Write the British English IPA transcription of the target word between slashes."
        AiField.PART_OF_SPEECH ->
            "Use one of: noun, verb, adjective, adverb, preposition, conjunction, pronoun, determiner, exclamation, phrase."
        AiField.DEFINITION ->
            "Write one accurate definition for this exact meaning in simple English. Do not start with the target word."
        AiField.TRANSLATION ->
            "Translate the selected meaning into ${request.targetLanguage.ifBlank { "the user's native language" }}. Return only the translation."
        AiField.CEFR_LEVEL ->
            "Return exactly one CEFR level: A1, A2, B1, B2, C1, or C2."
        AiField.EXAMPLE ->
            "Write one natural, correct sentence using the target word in this exact meaning. Do not explain it."
        AiField.REGISTER ->
            "Use one concise label such as formal, informal, neutral, technical, slang, literary, or old-fashioned."
        AiField.SYNONYMS ->
            "Give 2 to 5 single words or short phrases with the same meaning, comma-separated. Do not repeat the target word."
        AiField.ANTONYMS ->
            "Give 0 to 3 clear opposites for this exact meaning, comma-separated. If none exist, return NONE."
        AiField.COLLOCATIONS ->
            "Give 3 to 6 common word partners or patterns for this meaning, comma-separated."
        AiField.WORD_FORMS ->
            "Give the other inflected forms of the target word, comma-separated."
        AiField.NOTES ->
            "Write one or two short sentences about usage, register, or common mistakes."
    }

    private fun buildPrompt(word: String, partOfSpeech: String, definition: String): String =
        """
        Target word: "$word" (${partOfSpeech.ifBlank { "unknown" }}). Meaning: $definition

        Return exactly one JSON object for an A2-B2 English learner:
        {
          "examples": ["exactly 3 natural, correct sentences using the word or an inflection"],
          "synonyms": ["2-5 single words or short phrases with the same sense"],
          "antonyms": ["0-3 clear opposites, or []"],
          "register": "formal | informal | neutral | technical | slang | ...",
          "collocations": ["3-6 common word partners / patterns"],
          "word_forms": ["other inflected forms: plural, past, -ing, etc."],
          "cefr_level": "A1 | A2 | B1 | B2 | C1 | C2",
          "notes": "one or two short sentences about usage, register or common mistakes"
        }
        Use simple, correct English. Do not copy or imitate dictionary definitions. Use [] when a list is empty.
        """.trimIndent()

    private fun JsonObject.string(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()

    private fun JsonObject.list(key: String): List<String> =
        (this[key] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

    @Serializable
    private data class ChatMessage(val role: String, val content: String)

    @Serializable
    private data class ChatRequest(
        val model: String,
        val temperature: Double = 0.7,
        val messages: List<ChatMessage>,
    )

    @Serializable
    private data class ChatChoice(val message: ChatMessage = ChatMessage("", ""))

    @Serializable
    private data class ChatResponse(val choices: List<ChatChoice> = emptyList())

    private companion object {
        const val SYSTEM_PROMPT =
            "You are an assistant for English learners (levels A2-B2). Reply with a single JSON " +
                "object only: no markdown, no commentary. Use natural, correct English and simple " +
                "vocabulary. Never write or imitate dictionary definitions."
        const val FIELD_SYSTEM_PROMPT =
            "You fill a single field in an English vocabulary card. Reply with the raw value only: " +
                "no markdown, no quotes, no labels, no explanation. Use natural, correct English " +
                "and stay strictly within the selected meaning."
        const val FILL_ALL_SYSTEM_PROMPT =
            "You complete only the empty fields of an English vocabulary card. Reply with one JSON " +
                "object only: no markdown, no commentary. Never change filled fields. Use natural, " +
                "correct, simple English and keep each meaning distinct."
    }
}
