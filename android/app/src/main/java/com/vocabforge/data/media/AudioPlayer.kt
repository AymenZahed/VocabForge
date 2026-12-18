package com.vocabforge.data.media

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Singleton
class AudioPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: MediaStorage,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: String? = null

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val languageResult = tts?.setLanguage(Locale.UK)
                    ?: TextToSpeech.LANG_NOT_SUPPORTED
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.language = Locale.ENGLISH
                }
                ttsReady = true
                pendingSpeak?.let { text ->
                    pendingSpeak = null
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vocabforge")
                }
            }
        }
    }

    /** Returns true when playback actually started. */
    fun playFile(path: String, onComplete: () -> Unit = {}): Boolean {
        val file = storage.resolve(path) ?: return false
        return playPrepared(file, onComplete)
    }

    fun playRemote(url: String, fallbackText: String? = null, onComplete: () -> Unit = {}) {
        if (url.isBlank()) {
            fallbackText?.let { speak(it) }
            return
        }
        scope.launch {
            val file = downloadToCache(url)
            scope.launch(Dispatchers.Main) {
                val started = file != null && playPrepared(file, onComplete)
                if (!started) fallbackText?.let { speak(it) }
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vocabforge")
        } else {
            // TTS initializes asynchronously; queue instead of dropping the request.
            pendingSpeak = text
        }
    }

    fun stop() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        pendingSpeak = null
        tts?.stop()
    }

    private fun playPrepared(file: File, onComplete: () -> Unit): Boolean {
        stop()
        return runCatching {
            val player = MediaPlayer()
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener {
                onComplete()
                it.release()
                if (mediaPlayer === it) mediaPlayer = null
            }
            player.prepare()
            player.start()
            mediaPlayer = player
            true
        }.getOrDefault(false)
    }

    private fun downloadToCache(url: String): File? = runCatching {
        val name = url.hashCode().toString() + "." + url.substringAfterLast('.', "mp3").take(4)
        val file = File(storage.cacheDirectory(), name)
        if (file.exists() && file.length() > 0) return file
        if (file.exists()) file.delete()
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36",
        )
        if (url.contains("cambridge.org")) {
            connection.setRequestProperty("Referer", "https://dictionary.cambridge.org/")
        }
        try {
            if (connection.responseCode !in 200..299) return null
            file.writeBytes(connection.inputStream.use { it.readBytes() })
            file
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
