package com.rusty.sofa.music

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Decodes album art from wherever a player exposes it - raw bytes (the
 * laptop daemon inlines local `file://` art since the Echo Show can't reach
 * the laptop's filesystem) or an http(s) URL (Spotify etc.). Always
 * downscaled: the Now card never shows it bigger than ~280dp, and full-size
 * covers are several MB of bitmap for a device with little RAM.
 */
object ArtLoader {
    private const val MAX_SIDE = 512
    private const val MAX_DOWNLOAD_BYTES = 2_000_000

    fun decodeBytes(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_SIDE && bounds.outHeight / (sample * 2) >= MAX_SIDE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun decodeBase64(data: String): Bitmap? =
        runCatching { decodeBytes(Base64.decode(data, Base64.DEFAULT)) }.getOrNull()

    suspend fun fetch(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext null
        var conn: HttpURLConnection? = null
        runCatching {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
            }
            if (conn!!.responseCode !in 200..299) return@runCatching null
            val bytes = conn!!.inputStream.use { it.readNBytesCapped(MAX_DOWNLOAD_BYTES) }
            decodeBytes(bytes)
        }.getOrNull().also { conn?.disconnect() }
    }

    private fun java.io.InputStream.readNBytesCapped(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > limit) throw java.io.IOException("art too large")
        }
        return out.toByteArray()
    }
}
