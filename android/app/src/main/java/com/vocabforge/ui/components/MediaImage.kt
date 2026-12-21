package com.vocabforge.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

@Composable
fun MediaImage(
    localPath: String,
    remoteUrl: String,
    fallbackText: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    /**
     * Fade the image in once it is decoded. Off for small, dense rows: a fast scroll
     * can put a dozen of them on screen at once, and an animation per row is exactly
     * what made the word list feel heavy.
     */
    animateIn: Boolean = true,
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
            // Keep simultaneous decodes (and remote fetches) small so scrolling never
            // queues up dozens of them at once.
            decodeSlots.withPermit {
                runCatching { loadBitmap(context, localPath, remoteUrl, requestedHeight) }.getOrNull()
            }
        }?.also { memoryCache.put(cacheKey, it) }
    }

    val image = bitmap
    if (image == null) {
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
        return
    }

    val imageModifier = modifier
        .fillMaxWidth()
        .height(height)
        .clip(shape)

    if (!animateIn) {
        Image(
            bitmap = image,
            contentDescription = fallbackText,
            contentScale = ContentScale.Crop,
            modifier = imageModifier,
        )
        return
    }

    var fadeTarget by remember(image) { mutableFloatStateOf(0f) }
    LaunchedEffect(image) { fadeTarget = 1f }
    val fade = animateFloatAsState(
        targetValue = fadeTarget,
        animationSpec = tween(durationMillis = 180),
        label = "mediaImageFade",
    )
    Image(
        bitmap = image,
        contentDescription = fallbackText,
        contentScale = ContentScale.Crop,
        // Read inside the layer block so the fade never recomposes the caller.
        modifier = imageModifier.graphicsLayer { alpha = fade.value },
    )
}

/**
 * Decodes at a bounded concurrency. A long list can compose many rows in one frame.
 */
private val decodeSlots = Semaphore(permits = 3)

private fun loadBitmap(
    context: Context,
    localPath: String,
    remoteUrl: String,
    requestedHeight: Int,
): ImageBitmap? {
    val target = requestedHeight * 2
    if (localPath.isNotBlank()) {
        val file = File(localPath)
        if (file.isFile) {
            // Decode straight from the file. Reading a multi-megabyte camera photo
            // into a ByteArray first was the most expensive part of a list row.
            return decodeSampledFile(file, target, requestedHeight)?.asImageBitmap()
        }
    }
    if (remoteUrl.isBlank()) return null
    val bytes = readRemoteCached(context, remoteUrl) ?: return null
    return decodeSampledBytes(bytes, target, requestedHeight)?.asImageBitmap()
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

private fun decodeSampledFile(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeFile(file.path, options)
}

private fun decodeSampledBytes(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private fun sampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
    var sampleSize = 1
    if (width > 0 && height > 0) {
        while (
            width / (sampleSize * 2) >= reqWidth &&
            height / (sampleSize * 2) >= reqHeight
        ) {
            sampleSize *= 2
        }
    }
    return sampleSize
}

private val memoryCache = object : LruCache<String, ImageBitmap>(
    (Runtime.getRuntime().maxMemory() / 10).coerceAtMost(48L * 1024 * 1024).toInt(),
) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}
