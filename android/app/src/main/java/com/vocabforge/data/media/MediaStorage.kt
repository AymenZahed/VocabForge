package com.vocabforge.data.media

import android.content.Context
import com.vocabforge.domain.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun directory(type: MediaType): File {
        val name = when (type) {
            MediaType.IMAGE -> "images"
            else -> "audio"
        }
        return File(context.filesDir, "media/$name").apply { mkdirs() }
    }

    fun cacheDirectory(): File = File(context.cacheDir, "media").apply { mkdirs() }

    fun save(type: MediaType, fileName: String, bytes: ByteArray): File {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
        val file = File(directory(type), safeName)
        file.writeBytes(bytes)
        return file
    }

    fun resolve(path: String): File? {
        if (path.isBlank()) return null
        val file = File(path)
        return file.takeIf { it.exists() }
    }
}
