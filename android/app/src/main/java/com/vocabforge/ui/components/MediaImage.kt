package com.vocabforge.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MediaImage(
    localPath: String,
    remoteUrl: String,
    fallbackText: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val requestedHeight = with(density) { height.roundToPx() }.coerceAtLeast(1)
    val cacheKey = remember(localPath, remoteUrl, requestedHeight) {
        val source = if (localPath.isNotBlank()) "file:$localPath" else "url:$remoteUrl"
        "$source@$requestedHeight"
    }
    var bitmap by remember(cacheKey) { mutableStateOf(memoryCache.get(cacheKey)) }
    LaunchedEffect(cacheKey) {
        if (bitmap != null || (localPath.isBlank() && remoteUrl.isBlank())) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            runCatching { loadBitmap(context, localPath, remoteUrl, requestedHeight) }.getOrNull()
        }?.also { memoryCache.put(cacheKey, it) }
    }
    // Fade from the letter tile to the real image instead of popping it in, which
    // used to make scrolling lists and detail pages feel jumpy.
    Crossfade(
        targetState = bitmap,
        animationSpec = tween(durationMillis = 180),
        label = "mediaImageFade",
    ) { image ->
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = modifier.fillMaxWidth().height(height).clip(shape),
            )
        } else {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = fallbackText.take(1).uppercase(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun loadBitmap(
    context: Context,
    localPath: String,
    remoteUrl: String,
    requestedHeight: Int,
): ImageBitmap? {
    val bytes = when {
        localPath.isNotBlank() && File(localPath).exists() -> File(localPath).readBytes()
        remoteUrl.isNotBlank() -> readRemoteCached(context, remoteUrl)
        else -> null
    } ?: return null
    return decodeSampled(bytes, requestedHeight * 2, requestedHeight)?.asImageBitmap()
}

private fun readRemoteCached(context: Context, remoteUrl: String): ByteArray? {
    val cacheDir = File(context.cacheDir, "image_previews").apply { mkdirs() }
    val cacheFile = File(cacheDir, "img_${remoteUrl.hashCode()}.bin")
    if (cacheFile.exists() && cacheFile.length() > 0) {
        runCatching { return cacheFile.readBytes() }
    }
    val connection = (URL(remoteUrl).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty(
            "User-Agent",
            if (remoteUrl.contains("wikimedia.org")) {
                "VocabForge/1.0 (Android vocabulary study app)"
            } else {
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
            },
        )
    }
    return try {
        if (connection.responseCode !in 200..299) return null
        val bytes = connection.inputStream.use { it.readBytes() }
        runCatching { cacheFile.writeBytes(bytes) }
        bytes
    } finally {
        connection.disconnect()
    }
}

private fun decodeSampled(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sampleSize = 1
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        while (
            bounds.outWidth / (sampleSize * 2) >= reqWidth &&
            bounds.outHeight / (sampleSize * 2) >= reqHeight
        ) {
            sampleSize *= 2
        }
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private val memoryCache = object : LruCache<String, ImageBitmap>(
    (Runtime.getRuntime().maxMemory() / 10).coerceAtMost(48L * 1024 * 1024).toInt(),
) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}
