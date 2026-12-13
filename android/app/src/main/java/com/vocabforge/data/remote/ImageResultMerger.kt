package com.vocabforge.data.remote

import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageResultMerger @Inject constructor() {
    fun merge(images: List<ImageCandidate>): List<ImageCandidate> {
        val bestByKey = LinkedHashMap<String, ImageCandidate>()
        images.forEach { image ->
            if (!isUsable(image)) return@forEach
            val key = keyOf(image)
            val existing = bestByKey[key]
            if (existing == null || image.rank() > existing.rank()) {
                bestByKey[key] = image
            }
        }
        return bestByKey.values.sortedWith(
            compareByDescending<ImageCandidate> { it.confidence.rank() }
                .thenByDescending { it.relevance }
                .thenBy { it.title.lowercase() },
        )
    }

    private fun isUsable(image: ImageCandidate): Boolean =
        image.thumbUrl.isNotBlank() &&
            (image.thumbUrl.startsWith("https://") || image.thumbUrl.startsWith("http://")) &&
            image.title.isNotBlank()

    private fun keyOf(image: ImageCandidate): String {
        val url = normalizeUrl(image.url).ifBlank { normalizeUrl(image.thumbUrl) }
        return url.ifBlank { image.title.lowercase().trim() }
    }

    private fun normalizeUrl(value: String): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return ""
        return runCatching {
            val uri = URI(trimmed)
            "${uri.scheme ?: ""}://${uri.host ?: ""}${uri.path.orEmpty()}"
                .trimEnd('/')
                .lowercase()
        }.getOrElse {
            trimmed.substringBefore('?').substringBefore('#').trimEnd('/').lowercase()
        }
    }

    private fun ImageCandidate.rank(): Int =
        confidence.rank() * 1_000 + (relevance * 100).toInt()

    private fun ImageConfidence.rank(): Int = when (this) {
        ImageConfidence.HIGH -> 3
        ImageConfidence.MEDIUM -> 2
        ImageConfidence.LOW -> 1
    }
}
