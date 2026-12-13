package com.vocabforge.data.remote

import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Singleton
class WikimediaCommonsImageProvider @Inject constructor(
    private val json: Json,
    private val http: ImageHttpClient,
) : ImageProvider {
    override val name: String = "Wikimedia Commons"

    override suspend fun search(query: String, limit: Int): List<ImageCandidate> =
        withContext(Dispatchers.IO) {
            val params = buildString {
                append("action=query&format=json&generator=search&gsrnamespace=6")
                append("&gsrwhat=text&gsrlimit=")
                append(limit.coerceIn(1, 20))
                append("&gsrsearch=")
                append(encode("filetype:bitmap $query"))
                append("&prop=imageinfo")
                append("&iiprop=url%7Cextmetadata%7Csize%7Cmime")
                append("&iiurlwidth=800")
            }
            val payload = http.getText("$COMMONS_FILES_API?$params", COMMONS_IMAGE_USER_AGENT)
            val root = json.parseToJsonElement(payload) as? JsonObject
                ?: throw IOException("Wikimedia Commons returned invalid JSON.")
            root.imageObject("error")?.let { error ->
                throw IOException(
                    "Wikimedia Commons API: ${error.imageString("info").ifBlank { "request failed" }}",
                )
            }
            val pages = root.imageObject("query")?.imageObject("pages") ?: return@withContext emptyList()
            pages.values.mapNotNull { pageElement ->
                val page = pageElement as? JsonObject ?: return@mapNotNull null
                val info = page.imageArray("imageinfo").firstOrNull() as? JsonObject
                    ?: return@mapNotNull null
                val thumb = info.imageString("thumburl").ifBlank { info.imageString("url") }
                if (!validImageUrl(thumb)) return@mapNotNull null
                val mime = info.imageString("mime")
                if (mime.isNotBlank() && !mime.startsWith("image/")) return@mapNotNull null
                val meta = info.imageObject("extmetadata") ?: JsonObject(emptyMap())
                val creator = meta.imageObject("Artist")?.imageString("value").orEmpty().stripImageHtml()
                val credit = meta.imageObject("Credit")?.imageString("value").orEmpty().stripImageHtml()
                val categories = meta.imageObject("Categories")
                    ?.imageString("value")
                    .orEmpty()
                    .split(Regex("[|\\n]"))
                    .map { it.removePrefix("Category:").trim() }
                    .filter { it.isNotBlank() }
                ImageCandidate(
                    title = page.imageString("title").removePrefix("File:"),
                    thumbUrl = thumb,
                    url = info.imageString("url").ifBlank { thumb },
                    pageUrl = info.imageString("descriptionurl"),
                    license = meta.imageObject("LicenseShortName")
                        ?.imageString("value")
                        .orEmpty()
                        .stripImageHtml()
                        .ifBlank { "Wikimedia Commons" },
                    attribution = listOf(creator, credit)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · ")
                        .ifBlank { "Wikimedia Commons" },
                    source = name,
                    provider = name,
                    description = meta.imageObject("ImageDescription")
                        ?.imageString("value")
                        .orEmpty()
                        .stripImageHtml(),
                    tags = categories,
                    creator = creator,
                    licenseUrl = meta.imageObject("LicenseUrl")
                        ?.imageString("value")
                        .orEmpty()
                        .stripImageHtml(),
                    width = imageInt(info.imageString("width")),
                    height = imageInt(info.imageString("height")),
                )
            }
        }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
