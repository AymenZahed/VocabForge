package com.vocabforge.data.media

import com.vocabforge.data.local.dao.MediaDao
import com.vocabforge.data.local.entity.MediaEntity
import com.vocabforge.domain.model.DownloadState
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class MediaDownloader @Inject constructor(
    private val mediaDao: MediaDao,
    private val storage: MediaStorage,
) {
    suspend fun downloadForVocabulary(vocabularyId: Long): Int = withContext(Dispatchers.IO) {
        val items = mediaDao.getByVocabulary(vocabularyId)
        var downloaded = 0
        items.forEach { item ->
            if (item.downloadState == DownloadState.REMOTE && item.remoteUrl.isNotBlank()) {
                if (download(item)) downloaded++
            }
        }
        downloaded
    }

    suspend fun download(item: MediaEntity): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(item.remoteUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    if (item.remoteUrl.contains("wikimedia.org")) COMMONS_USER_AGENT else USER_AGENT,
                )
                if (item.remoteUrl.contains("cambridge.org")) {
                    setRequestProperty("Referer", "https://dictionary.cambridge.org/")
                }
            }
            try {
                if (connection.responseCode !in 200..299) {
                    throw IOException("HTTP ${connection.responseCode}")
                }
                val bytes = connection.inputStream.use { it.readBytes() }
                val urlPath = item.remoteUrl.substringBefore('?').substringBefore('#')
                val urlExtension = urlPath.substringAfterLast('/').substringAfterLast('.', "")
                val extension = when {
                    urlExtension.isNotBlank() -> urlExtension
                    connection.contentType?.contains("png") == true -> "png"
                    connection.contentType?.contains("webp") == true -> "webp"
                    connection.contentType?.contains("gif") == true -> "gif"
                    connection.contentType?.contains("wav") == true -> "wav"
                    connection.contentType?.contains("ogg") == true -> "ogg"
                    else -> "jpg"
                }.take(5)
                val fileName = "${item.type.name.lowercase()}_${item.vocabularyId}_${item.id}.$extension"
                val file = storage.save(item.type, fileName, bytes)
                mediaDao.updateLocal(item.id, file.absolutePath, DownloadState.LOCAL)
                true
            } finally {
                connection.disconnect()
            }
        }.getOrDefault(false)
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
        const val COMMONS_USER_AGENT =
            "VocabForge/1.0 (Android vocabulary study app)"
    }
}
