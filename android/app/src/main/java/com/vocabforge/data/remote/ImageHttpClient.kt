package com.vocabforge.data.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageHttpClient @Inject constructor() {
    fun getText(url: String, userAgent: String): String {
        var lastError: IOException? = null
        repeat(2) { attempt ->
            try {
                return getOnce(url, userAgent)
            } catch (error: IOException) {
                lastError = error
                if (attempt == 0 && error.message?.contains("HTTP 429") == true) {
                    Thread.sleep(1_200)
                } else {
                    throw error
                }
            }
        }
        throw lastError ?: IOException("Image request failed.")
    }

    private fun getOnce(url: String, userAgent: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = connection.responseCode
            if (code == 429) {
                throw IOException("HTTP 429: rate-limited. Try again in a minute.")
            }
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw IOException("HTTP $code${detail?.let { ": ${it.take(160)}" } ?: ""}")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (error: SocketTimeoutException) {
            throw IOException("Request timed out.")
        } finally {
            connection.disconnect()
        }
    }
}
