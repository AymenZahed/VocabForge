package com.vocabforge.data.remote

import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Google Images provider. Google's image HTML is JavaScript-heavy, so this
 * parses every static URL shape it exposes (image result payloads, imgurl
 * links and direct image sources) and degrades to an empty result instead of
 * failing the whole search when Google returns a script-only page.
 */
@Singleton
class GoogleImageProvider @Inject constructor(
    private val http: ImageHttpClient,
) : ImageProvider {
    override val name: String = "Google"

    override suspend fun search(query: String, limit: Int): List<ImageCandidate> =
        withContext(Dispatchers.IO) {
            val count = limit.coerceIn(1, 20)
            val encoded = encode(query)
            val endpoints = listOf(
                "https://www.google.com/search?tbm=isch&q=$encoded&hl=en&safe=active",
                "https://www.google.com/search?udm=2&q=$encoded&hl=en&safe=active",
            )
            var succeeded = false
            var lastError: IOException? = null
            endpoints.forEach { endpoint ->
                try {
                    val html = http.getText(endpoint, OPENVERSE_IMAGE_USER_AGENT)
                    succeeded = true
                    val images = parse(html, query, count)
                    if (images.isNotEmpty()) return@withContext images
                } catch (error: IOException) {
                    lastError = error
                }
            }
            if (!succeeded && lastError != null) throw lastError
            emptyList()
        }

    private fun parse(html: String, query: String, limit: Int): List<ImageCandidate> {
        val unescaped = html
            .replace("\\u003d", "=")
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .replace("&amp;", "&")
        val found = LinkedHashMap<String, ImageCandidate>()

        fun add(rawUrl: String, rawTitle: String = "") {
            if (found.size >= limit) return
            val url = rawUrl.trim().trim('"', '\'', '\\')
            if (!validImageUrl(url) || !IMAGE_URL.containsMatchIn(url)) return
            if (url.contains("gstatic.com", ignoreCase = true) ||
                url.contains("googleusercontent.com", ignoreCase = true)
            ) {
                return
            }
            if (found.containsKey(url)) return
            val title = rawTitle.trim().ifBlank { titleFromUrl(url) }
            found[url] = ImageCandidate(
                title = title.ifBlank { "Image from Google" },
                thumbUrl = url,
                url = url,
                pageUrl = "https://www.google.com/search?tbm=isch&q=${encode(query)}",
                license = "Google Images",
                attribution = "Google Images",
                source = name,
                provider = name,
                description = title.ifBlank { query },
                tags = title.split(Regex("\\s+")).filter { it.length > 2 }.take(10),
            )
        }

        Regex("\"ou\"\\s*:\\s*\"(https?://[^\"]+)\"").findAll(unescaped).forEach { match ->
            add(match.groupValues[1])
        }
        Regex("[?&](?:imgurl|url)=([^&\"']+)").findAll(unescaped).forEach { match ->
            val decoded = runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }
                .getOrNull()
                .orEmpty()
            add(decoded)
        }
        Regex("(?:src|data-src)=\"(https?://[^\"]+)\"").findAll(unescaped).forEach { match ->
            add(match.groupValues[1])
        }
        Regex("https?://[^\"'\\\\<>\\s]+").findAll(unescaped).forEach { match ->
            val url = match.value.trimEnd(',', ')', ']', ';')
            if (IMAGE_URL.containsMatchIn(url)) add(url)
        }
        return found.values.take(limit)
    }

    private fun titleFromUrl(url: String): String = runCatching {
        val path = URI(url).path.orEmpty()
        val name = path.substringAfterLast('/').substringBeforeLast('.')
        name.replace('-', ' ').replace('_', ' ').trim().take(70)
    }.getOrDefault("")

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private companion object {
        val IMAGE_URL = Regex("(?i)\\.(jpg|jpeg|png|webp)(\\?|$)")
    }
}
