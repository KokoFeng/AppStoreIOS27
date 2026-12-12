package dev.feng.catalog

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** HTTP minimal. User-Agent jujur: mengidentifikasi Feng App Store, bukan klien lain. */
object Http {
    const val UA = "FengAppStore/27.3.1 (Android)"

    fun get(url: String, accept: String? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 20000
        c.setRequestProperty("User-Agent", UA)
        if (accept != null) c.setRequestProperty("Accept", accept)
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    fun head(url: String): Long = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", UA)
        val n = c.contentLengthLong
        c.disconnect()
        n.coerceAtLeast(0)
    } catch (e: Exception) {
        0L
    }
}
