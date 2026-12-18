package com.vocabforge.data.remote

import java.io.IOException
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Singleton
class OpenverseImageProvider @Inject constructor(
    private val json: Json,
    private val http: ImageHttpClient,
) : ImageProvider {
    override val name: String = "Openverse"

    override suspend fun search(query: String, limit: Int): List<ImageCandidate> =
        withContext(Dispatchers.IO) {
            val params = buildString {
                append("?q=")
                append(encode(query))
                append("&page_size=")
                append(limit.coerceIn(1, 20))
                append("&mature=false")
            }
            val payload = try {
                http.getText("$OPENVERSE_IMAGES_API$params", OPENVERSE_IMAGE_USER_AGENT)
            } catch (error: IOException) {
                if (error.message?.contains("429") == true) return@withContext emptyList()
                throw error
            }
            val root = json.parseToJsonElement(payload) as? JsonObject
                ?: throw IOException("Openverse returned invalid JSON.")
            val detail = root.imageString("detail")
            if (detail.isNotBlank()) throw IOException("Openverse API: $detail")
            root.imageArray("results").mapNotNull { element ->
                val image = element as? JsonObject ?: return@mapNotNull null
                if (image.imageString("mature").equals("true", ignoreCase = true)) {
                    return@mapNotNull null
                }
                val thumb = image.imageString("thumbnail")
                if (!validImageUrl(thumb)) return@mapNotNull null
                val provider = image.imageString("provider")
                    .ifBlank { image.imageString("source") }
                    .ifBlank { name }
                val sourceLabel = image.imageString("source")
                    .ifBlank { provider }
                    .replaceFirstChar { it.titlecase(Locale.ROOT) }
                val tags = image.imageArray("tags").mapNotNull { tag ->
                    (tag as? JsonObject)?.imageString("name")?.takeIf { it.isNotBlank() }
                }
                ImageCandidate(
                    title = image.imageString("title").ifBlank { "Image from $provider" },
                    thumbUrl = thumb,
                    url = image.imageString("url").ifBlank { thumb },
                    pageUrl = image.imageString("foreign_landing_url")
                        .ifBlank { image.imageString("detail_url") },
                    license = licenseLabel(image),
                    attribution = image.imageString("attribution")
                        .ifBlank { tags.joinToString(", ") }
                        .ifBlank { "Openverse" },
                    source = sourceLabel,
                    provider = provider,
                    description = tags.joinToString(", "),
                    tags = tags,
                    creator = image.imageString("creator"),
                    creatorUrl = image.imageString("creator_url"),
                    licenseUrl = image.imageString("license_url"),
                    width = imageInt(image.imageString("width")),
                    height = imageInt(image.imageString("height")),
                )
            }
        }

    private fun licenseLabel(image: JsonObject): String {
        val license = image.imageString("license")
        val version = image.imageString("license_version")
        if (license.isBlank()) return "Openverse"
        if (license.equals("cc0", ignoreCase = true)) {
            return listOf("CC0", version).filter { it.isNotBlank() }.joinToString(" ")
        }
        return listOf("CC", license.uppercase(Locale.ROOT), version)
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
