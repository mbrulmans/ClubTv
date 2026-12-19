package com.clubtv.signage.net

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Minimal HTTP GET with redirects followed by hand (the share link goes through several). */
object Http {

    class StatusException(val code: Int) : IOException("HTTP $code")

    private const val AGENT =
        "Mozilla/5.0 (Linux; Android 12; Smart TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36"
    private const val TIMEOUT_MS = 20_000
    private const val MAX_REDIRECTS = 6

    fun get(address: String, accept: String, maxBytes: Int): ByteArray {
        var current = URL(address)
        repeat(MAX_REDIRECTS) {
            val connection = current.openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.setRequestProperty("User-Agent", AGENT)
                connection.setRequestProperty("Accept", accept)
                connection.setRequestProperty("Accept-Language", "en")
                val code = connection.responseCode
                if (code in 300..399) {
                    val target = connection.getHeaderField("Location") ?: throw IOException("redirect without a target")
                    current = URL(current, target)
                    return@repeat
                }
                if (code != 200) throw StatusException(code)
                connection.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        if (out.size() > maxBytes) throw IOException("answer too large")
                    }
                    return out.toByteArray()
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("too many redirects")
    }
}
