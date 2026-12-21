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
 * Oxford Advanced Learner's Dictionary provider. Searches through the English
 * dictionary search endpoint so words with homographs (for example can, close
 * and well) resolve to their canonical entry. Falls back to Oxford's spellcheck
 * suggestions when no entry is returned.
 */
@Singleton
class OxfordProvider @Inject constructor() {
    suspend fun lookup(word: String): DictionaryLookup? = withContext(Dispatchers.IO) {
        val query = cleanQuery(word)
        if (query.isBlank()) return@withContext null
        val html = fetchPage("$SEARCH_URL?q=${encode(query)}", allowNotFound = true)
            ?: return@withContext null
        parseHtml(query, html)
    }

    suspend fun suggest(word: String): List<String> = withContext(Dispatchers.IO) {
        val query = cleanQuery(word)
        if (query.isBlank()) return@withContext emptyList()
        val html = fetchPage("$SPELLCHECK_URL?q=${encode(query)}", allowNotFound = true)
            ?: return@withContext emptyList()
        parseSuggestions(query, html)
    }

    fun parseSuggestions(word: String, html: String): List<String> {
        val target = normalizeHeadword(word)
        return Jsoup.parse(html)
            .select("a.dym-link[href]")
            .mapNotNull { link ->
                val href = link.attr("href")
                if (!href.contains("/search/english/")) return@mapNotNull null
                val query = href.substringAfter("?q=", "")
                    .substringBefore("&")
                    .takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                runCatching { URLDecoder.decode(query, "UTF-8") }.getOrNull()
            }
            .map(::clean)
            .filter { it.isNotBlank() && normalizeHeadword(it) != target }
            .distinct()
            .take(6)
    }

    fun parseHtml(
        word: String,
        html: String,
    ): DictionaryLookup? {
        val document = Jsoup.parse(html)
        val entry = document.selectFirst("div.entry") ?: return null
        val displayWord = cleanQuery(word)
        val headword = extractHeadword(entry)
        if (headword.isNotBlank() && displayWord.isNotBlank() &&
            normalizeHeadword(headword) != normalizeHeadword(displayWord)
        ) {
            return null
        }

        val topContainer = entry.selectFirst("div.top-container") ?: entry
        val mainWebtop = topContainer.selectFirst("div.webtop") ?: entry.selectFirst("div.webtop")
        val partOfSpeech = clean(mainWebtop?.selectFirst(".pos")?.text().orEmpty())

        val senseLists = entry.select("ol")
            .filter { ol ->
                ol.selectFirst("li.sense") != null && ol.parents().none(::isExcludedFromSenses)
            }
        val senses = senseLists
            .flatMap { it.select("li.sense") }
            .mapNotNull { parseSense(it, partOfSpeech) }
            .distinctBy { it.partOfSpeech to it.definition }
        if (senses.isEmpty()) return null

        return DictionaryLookup(
            word = displayWord,
            phonetic = phonetic(mainWebtop),
            senses = senses,
            audioUkUrl = audioUrl(topContainer, "uk"),
            audioUsUrl = audioUrl(topContainer, "us"),
            audioLicense = AUDIO_LICENSE,
            sourceName = SOURCE_NAME,
            sourceUrl = sourceUrl(document, displayWord),
        )
    }

    private fun parseSense(sense: Element, partOfSpeech: String): DictionarySense? {
        val definition = clean(sense.selectFirst("span.def")?.text().orEmpty())
            .trimEnd(':')
            .trim()
        if (definition.isBlank()) return null

        val examples = sense.select("ul.examples span.x")
            .filter { node -> node.parents().none { it.hasClass("collapse") } }
            .map { clean(it.text()) }
            .filter(String::isNotBlank)
            .distinct()

        return DictionarySense(
            partOfSpeech = partOfSpeech,
            definition = definition,
            example = examples.firstOrNull().orEmpty(),
            examples = examples,
            cefrLevel = cefrLevel(sense),
            synonyms = xrefWords(sense, synonyms = true),
            antonyms = xrefWords(sense, synonyms = false),
        )
    }

    private fun cefrLevel(sense: Element): String {
        val attribute = sense.attr("cefr").trim().uppercase()
        if (attribute in CEFR_LEVELS) return attribute
        return sense.select("[class]")
            .firstNotNullOfOrNull { element ->
                element.classNames()
                    .firstOrNull { it.startsWith("ox3ksym_") }
                    ?.removePrefix("ox3ksym_")
                    ?.uppercase()
                    ?.takeIf { it in CEFR_LEVELS }
            }
            .orEmpty()
    }

    private fun xrefWords(sense: Element, synonyms: Boolean): List<String> {
        val kinds = if (synonyms) SYNOPSIS_XREFS else ANTONYM_XREFS
        return sense.select(".xrefs[xt]")
            .filter { it.attr("xt").lowercase() in kinds }
            .flatMap { xref ->
                val headwords = xref.select(".xh")
                    .map { clean(it.text()) }
                    .filter(String::isNotBlank)
                if (headwords.isNotEmpty()) {
                    headwords
                } else {
                    xref.select("a.Ref")
                        .map { clean(it.text()).substringBefore("(").trim() }
                        .filter(String::isNotBlank)
                }
            }
            .distinct()
            .take(8)
    }

    private fun isExcludedFromSenses(element: Element): Boolean =
        element.tagName() == "aside" ||
            element.id() == "rightcolumn" ||
            element.hasClass("idioms") ||
            element.hasClass("collapse") ||
            element.hasClass("phrasal_verb_links") ||
            element.hasClass("wotd-box") ||
            element.hasClass("unbox")

    private fun extractHeadword(entry: Element): String {
        val node = entry.selectFirst("h1.headword")
            ?: entry.selectFirst(".top-container .headword")
            ?: return ""
        val copy = node.clone()
        copy.select(".hm").remove()
        return clean(copy.text())
    }

    private fun phonetic(webtop: Element?): String {
        if (webtop == null) return ""
        val node = webtop.selectFirst(".phons_br .phon")
            ?: webtop.selectFirst(".phons_n_am .phon")
            ?: webtop.selectFirst(".phon")
            ?: return ""
        return clean(node.text()).trim('/').trim()
    }

    private fun audioUrl(container: Element, accent: String): String {
        val selector = when (accent) {
            "uk" -> ".phons_br .sound"
            else -> ".phons_n_am .sound"
        }
        val sound = container.selectFirst(selector) ?: return ""
        val src = sound.attr("data-src-mp3").ifBlank {
            sound.attr("data-src-ogg")
        }
        return absoluteUrl(src)
    }

    private fun sourceUrl(document: org.jsoup.nodes.Document, word: String): String {
        val canonical = document.selectFirst("link[rel=canonical]")?.attr("href").orEmpty().trim()
        return when {
            canonical.startsWith("http://") || canonical.startsWith("https://") -> canonical
            canonical.startsWith("/") -> BASE + canonical
            else -> "$BASE/definition/english/${slugify(word)}"
        }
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
            if (code == 429) throw IOException("Oxford rate-limited the request. Try again shortly.")
            if (code !in 200..299) {
                throw IOException("Oxford returned HTTP $code")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun absoluteUrl(raw: String): String {
        val value = raw.trim()
        return when {
            value.isBlank() -> ""
            value.startsWith("http://") || value.startsWith("https://") -> value
            value.startsWith("//") -> "https:$value"
            value.startsWith("/") -> BASE + value
            else -> "$BASE/$value"
        }
    }

    private fun cleanQuery(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")

    private fun clean(text: String): String = text
        .replace(Regex("\\s+"), " ")
        .trim()
        .replace(Regex("\\s+([,.;:!?])"), "\$1")

    private fun normalizeHeadword(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun slugify(word: String): String =
        word.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private companion object {
        const val BASE = "https://www.oxfordlearnersdictionaries.co.uk"
        const val SEARCH_URL = "$BASE/search/english/"
        const val SPELLCHECK_URL = "$BASE/spellcheck/english/"
        const val SOURCE_NAME = "Oxford Advanced Learner's Dictionary"
        const val AUDIO_LICENSE = "© Oxford University Press"
        const val BROWSER_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        val CEFR_LEVELS = setOf("A1", "A2", "B1", "B2", "C1", "C2")
        val SYNOPSIS_XREFS = setOf("syn", "nsyn")
        val ANTONYM_XREFS = setOf("opp", "ant", "nant")
    }
}
