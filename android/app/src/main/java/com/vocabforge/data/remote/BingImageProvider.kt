package com.vocabforge.data.remote

import java.net.URI
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Bing image search fallback. Bing serves static HTML with per-result JSON
 * metadata, so it works without an API key and keeps image search usable when
 * Google returns a script-only page or Openverse is rate-limited.
 */
@Singleton
class BingImageProvider @Inject constructor(
    private val json: Json,
    private val http: ImageHttpClient,
) : ImageProvider {
    override val name: String = "Bing"

    override suspend fun search(query: String, limit: Int): List<ImageCandidate> =
        withContext(Dispatchers.IO) {
            val count = limit.coerceIn(1, 20)
            val url = "$BING_IMAGES_API?q=${encode(query)}&count=$count&first=0&adlt=strict&qft=+filterui:imagesize-medium"
            val html = http.getText(url, OPENVERSE_IMAGE_USER_AGENT)
            val results = LinkedHashMap<String, ImageCandidate>()
            Regex("""m="([^"]+)"""").findAll(html).forEach { match ->
                if (results.size >= count) return@forEach
                val decoded = match.groupValues[1].unescapeBingHtml()
                val item = runCatching { json.parseToJsonElement(decoded) as? JsonObject }
                    .getOrNull()
                    ?: return@forEach
                val fullUrl = item.imageString("murl")
                val thumb = item.imageString("turl").ifBlank { fullUrl }
                if (!validImageUrl(fullUrl) || !validImageUrl(thumb)) return@forEach
                if (results.containsKey(fullUrl)) return@forEach
                val pageUrl = item.imageString("purl")
                val title = item.imageString("t")
                    .ifBlank { hostOf(pageUrl) }
                    .ifBlank { "Image from Bing" }
                results[fullUrl] = ImageCandidate(
                    title = title,
                    thumbUrl = thumb,
                    url = fullUrl,
                    pageUrl = pageUrl,
                    license = "Bing Images",
                    attribution = hostOf(pageUrl).ifBlank { "Bing Images" },
                    source = name,
                    provider = name,
                    description = item.imageString("desc").ifBlank { title },
                    tags = title.split(Regex("\\s+")).filter { it.length > 2 }.take(10),
                    creator = hostOf(pageUrl),
                    creatorUrl = pageUrl,
                )
            }
            results.values.take(count)
        }

    private fun String.unescapeBingHtml(): String = replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")

    private fun hostOf(url: String): String = runCatching {
        URI(url).host.orEmpty().removePrefix("www.")
    }.getOrDefault("")

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
