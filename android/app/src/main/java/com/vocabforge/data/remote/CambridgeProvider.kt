package com.vocabforge.data.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Kotlin port of the Cambridge dictionary provider. Scrapes the Cambridge
 * Learner's Dictionary entry first, then falls back to the full English entry.
 * Only the primary dictionary section is read, so embedded American/Business/
 * Essential duplicates are not imported. Cambridge terms restrict automated
 * reuse; this is intended for personal, non-commercial study.
 */
@Singleton
class CambridgeProvider @Inject constructor() {
    suspend fun lookup(word: String): DictionaryLookup? = withContext(Dispatchers.IO) {
        val slug = slugify(word)
        var lastError: Exception? = null
        var runOnFallback: DictionaryLookup? = null
        for (language in DICTIONARY_LANGS) {
            try {
                val html = fetchPage(
                    entryUrl(language) + encode(slug),
                    allowNotFound = true,
                ) ?: continue
                val exact = parsePrimaryHtml(word, html, language)
                if (exact != null) return@withContext exact
                if (runOnFallback == null) {
                    runOnFallback = parseRunOnHtml(word, html, language)
                }
            } catch (error: Exception) {
                lastError = error
            }
        }
        val fallback = runOnFallback
        if (fallback != null) return@withContext fallback
        if (lastError != null) throw lastError
        null
    }

    suspend fun suggest(word: String): List<String> = withContext(Dispatchers.IO) {
        val html = fetchPage(
            "$SPELLCHECK_URL?q=${encode(slugify(word))}",
            allowNotFound = true,
        ) ?: return@withContext emptyList()
        parseSuggestions(word, html)
    }

    fun parseSuggestions(word: String, html: String): List<String> {
        val target = word.trim()
        return Jsoup.parse(html)
            .select("a[href*=\"/search/english/direct/\"]")
            .mapNotNull { link ->
                val href = link.attr("href")
                val query = href.substringAfter("?q=", "")
                    .substringBefore("&")
                    .takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                runCatching { URLDecoder.decode(query, "UTF-8") }.getOrNull()
            }
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(target, ignoreCase = true) }
            .distinct()
            .take(6)
    }

    private fun fetchPage(url: String, allowNotFound: Boolean = false): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 25_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", BROWSER_UA)
            setRequestProperty("Accept-Language", "en-GB,en;q=0.9")
            setRequestProperty("Accept", "text/html,application/xhtml+xml")
        }
        try {
            val code = connection.responseCode
            if (allowNotFound && code == 404) return null
            if (code == 429) throw IOException("Cambridge rate-limited the request. Try again shortly.")
            if (code !in 200..299) {
                throw IOException("Cambridge returned HTTP $code")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun parseHtml(
        word: String,
        html: String,
        language: String = LANG,
    ): DictionaryLookup? {
        val document = Jsoup.parse(html)
        return parsePrimary(word, document, language)
            ?: parseRunOn(word, document, language)
    }

    private fun parsePrimaryHtml(
        word: String,
        html: String,
        language: String,
    ): DictionaryLookup? = parsePrimary(word, Jsoup.parse(html), language)

    private fun parseRunOnHtml(
        word: String,
        html: String,
        language: String,
    ): DictionaryLookup? = parseRunOn(word, Jsoup.parse(html), language)

    private fun parsePrimary(
        word: String,
        document: org.jsoup.nodes.Document,
        language: String,
    ): DictionaryLookup? {
        val primaryDictionary = document.selectFirst("div.dictionary[data-id]")
        val blocks = (primaryDictionary ?: document).select(BLOCK_SELECTOR)
        if (blocks.isEmpty()) return null

        val target = normalizeHeadword(word)
        val matching = blocks.filter {
            normalizeHeadword(primaryHeadword(it)) == target
        }
        if (matching.isEmpty()) return null
        return buildLookup(word, matching, language)
    }

    private fun parseRunOn(
        word: String,
        document: org.jsoup.nodes.Document,
        language: String,
    ): DictionaryLookup? {
        val target = normalizeHeadword(word)
        if (target.isBlank()) return null
        val primaryDictionary = document.selectFirst("div.dictionary[data-id]")
        val scope = primaryDictionary ?: document
        val matching = scope.select("div.runon").filter { runOn ->
            val title = runOn.selectFirst(".runon-title .w")
                ?: runOn.selectFirst(".runon-title .dw")
                ?: runOn.selectFirst(".runon-title")
            normalizeHeadword(title?.text().orEmpty()) == target
        }
        if (matching.isEmpty()) return null
        return buildLookup(word, matching, language)
    }

    private fun primaryHeadword(block: Element): String =
        block.selectFirst(".headword")?.text().orEmpty()

    private fun buildLookup(
        word: String,
        blocks: List<Element>,
        language: String,
    ): DictionaryLookup? {
        val selected = blocks.filter { it.selectFirst(".headword") != null || it.hasClass("runon") }
        if (selected.isEmpty()) return null
        val senses = selected
            .flatMap { parseSenses(it) }
            .distinctBy { it.partOfSpeech to it.definition }
        if (senses.isEmpty()) return null

        return DictionaryLookup(
            word = word,
            phonetic = selected
                .firstNotNullOfOrNull { ipa(it).takeIf(String::isNotBlank) }
                .orEmpty(),
            senses = senses,
            audioUkUrl = selected
                .firstNotNullOfOrNull { audioUrl(it, "uk").takeIf(String::isNotBlank) }
                .orEmpty(),
            audioUsUrl = selected
                .firstNotNullOfOrNull { audioUrl(it, "us").takeIf(String::isNotBlank) }
                .orEmpty(),
            audioLicense = AUDIO_LICENSE,
            sourceName = sourceName(language),
            sourceUrl = entryUrl(language) + encode(slugify(word)),
        )
    }

    private fun parseSenses(block: Element): List<DictionarySense> =
        block.select("div.def.ddef_d").mapNotNull { definitionNode ->
            if (!owns(block, definitionNode)) return@mapNotNull null
            if (insideNestedRunOn(block, definitionNode)) return@mapNotNull null
            val definition = clean(definitionNode.text()).trimEnd(':').trim()
            if (definition.isBlank()) return@mapNotNull null
            val parent = definitionNode.parents()
                .firstOrNull { it.tagName() == "div" && it.hasClass("def-block") }
                ?: definitionNode.parent()
            val examples = parent
                ?.select(".def-body .eg, .daccord .eg")
                ?.map { clean(it.text()) }
                ?.filter(String::isNotBlank)
                ?.distinct()
                .orEmpty()
            val lexicalScope = parent?.let { defBlock ->
                defBlock.parents()
                    .firstOrNull { it.tagName() == "div" && it.hasClass("sense-body") }
                    ?.takeIf { it.selectFirst("div.def-block") === defBlock }
            }
            DictionarySense(
                partOfSpeech = partOfSpeech(block),
                definition = definition,
                example = examples.firstOrNull().orEmpty(),
                examples = examples,
                cefrLevel = cefrLevel(parent),
                synonyms = xrefWords(parent, lexicalScope, synonyms = true),
                antonyms = xrefWords(parent, lexicalScope, synonyms = false),
            )
        }

    private fun cefrLevel(parent: Element?): String {
        val node = parent?.selectFirst(".def-info .epp-xref")
            ?: parent?.selectFirst(".epp-xref")
            ?: return ""
        return clean(node.text())
            .uppercase()
            .takeIf { it in CEFR_LEVELS }
            .orEmpty()
    }

    private fun xrefWords(
        defBlock: Element?,
        senseBody: Element?,
        synonyms: Boolean,
    ): List<String> {
        fun nodesIn(scope: Element?): List<Element> = scope?.select(".xref")
            ?.filter { xref ->
                val title = xref.selectFirst(".xref-title")
                    ?.text()
                    ?.let(::clean)
                    ?.lowercase()
                    .orEmpty()
                if (synonyms) {
                    title.startsWith("synonym")
                } else {
                    title.startsWith("opposite") || title.startsWith("antonym")
                }
            }
            .orEmpty()

        val own = nodesIn(defBlock)
        val nodes = own.ifEmpty { nodesIn(senseBody) }
        return nodes
            .flatMap { xref ->
                val headwords = xref.select("a[href] .x-h")
                    .map { clean(it.text()) }
                    .filter(String::isNotBlank)
                if (headwords.isNotEmpty()) {
                    headwords
                } else {
                    xref.select("a[href]")
                        .map { clean(it.text()).substringBefore("(").trim() }
                        .filter(String::isNotBlank)
                }
            }
            .distinct()
            .take(8)
    }

    private fun owns(block: Element, node: Element): Boolean {
        var parent = node.parent()
        while (parent != null) {
            if (parent === block) return true
            if (parent.tagName() == "div" && parent.classNames().any { it in BLOCK_CLASSES }) {
                return false
            }
            parent = parent.parent()
        }
        return false
    }

    private fun insideNestedRunOn(block: Element, node: Element): Boolean =
        node.parents().any { it.hasClass("runon") && it !== block }

    private fun ipa(block: Element): String {
        for (selector in listOf("span.uk .pron .ipa", "span.uk .ipa", ".pron .ipa", ".ipa")) {
            val node = block.selectFirst(selector) ?: continue
            val text = clean(node.text())
            if (text.isNotBlank()) return text
        }
        return ""
    }

    private fun partOfSpeech(block: Element): String {
        for (selector in listOf(".pos-header .pos.dpos", ".posgram .pos", ".pos-header .pos")) {
            val node = block.selectFirst(selector) ?: continue
            val text = clean(node.text())
            if (text.isNotBlank()) return text
        }
        return ""
    }

    private fun audioUrl(block: Element, accent: String): String {
        val source = block.selectFirst(
            "span.$accent source[type='audio/mpeg'], span.$accent audio source[type='audio/mpeg']",
        ) ?: return ""
        val src = source.attr("src")
        if (src.isBlank()) return ""
        return if (src.startsWith("http://") || src.startsWith("https://")) src else BASE + src
    }

    private fun clean(text: String): String = text
        .replace(Regex("\\s+"), " ")
        .trim()
        .replace(Regex("\\s+([,.;:!?])"), "\$1")

    private fun entryUrl(language: String): String = "$BASE/dictionary/$language/"

    private fun sourceName(language: String): String =
        if (language == LANG) SOURCE_NAME else ENGLISH_SOURCE_NAME

    private fun normalizeHeadword(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun slugify(word: String): String =
        word.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private companion object {
        const val BASE = "https://dictionary.cambridge.org"
        const val LANG = "learner-english"
        const val SPELLCHECK_URL = "$BASE/spellcheck/english/"
        const val SOURCE_NAME = "Cambridge Learner's Dictionary"
        const val ENGLISH_SOURCE_NAME = "Cambridge Dictionary"
        val DICTIONARY_LANGS = listOf(LANG, "english")
        const val AUDIO_LICENSE = "© Cambridge University Press"
        const val BROWSER_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        val BLOCK_CLASSES = setOf("entry-body__el", "pv-block", "idiom-block", "phrase-block")
        val CEFR_LEVELS = setOf("A1", "A2", "B1", "B2", "C1", "C2")
        const val BLOCK_SELECTOR =
            "div.entry-body__el, div.pv-block, div.idiom-block, div.phrase-block"
    }
}
