package com.vocabforge.data.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

interface ImageProvider {
    val name: String

    suspend fun search(query: String, limit: Int): List<ImageCandidate>
}

data class ImageProviderCatalog(val providers: List<ImageProvider>)

internal const val COMMONS_FILES_API = "https://commons.wikimedia.org/w/api.php"
internal const val OPENVERSE_IMAGES_API = "https://api.openverse.org/v1/images/"
internal const val BING_IMAGES_API = "https://www.bing.com/images/async"
internal const val COMMONS_IMAGE_USER_AGENT = "VocabForge/1.0 (Android vocabulary study app)"
internal const val OPENVERSE_IMAGE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

internal fun JsonObject.imageString(key: String): String =
    (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

internal fun JsonObject.imageArray(key: String): List<JsonElement> =
    (this[key] as? JsonArray)?.toList().orEmpty()

internal fun JsonObject.imageObject(key: String): JsonObject? = this[key] as? JsonObject

internal fun String.stripImageHtml(): String = replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .replace(Regex("\\s+"), " ")
    .trim()

internal fun imageInt(value: String): Int = value.toIntOrNull() ?: 0

internal fun validImageUrl(value: String): Boolean =
    value.startsWith("https://") || value.startsWith("http://")
