package com.clubtv.signage.album

import java.security.MessageDigest

/** A picture listed on a shared album's page. */
data class RemotePhoto(val baseUrl: String, val width: Int, val height: Int) {

    /** Stable local file name: the same picture always maps to the same file, so it is downloaded once. */
    val fileName: String = sha1Hex(baseUrl).take(16) + ".jpg"

    /** Address of a JPEG that fits inside [maxWidth] x [maxHeight]. */
    fun downloadUrl(maxWidth: Int, maxHeight: Int): String = "$baseUrl=w$maxWidth-h$maxHeight-no"

    private companion object {
        fun sha1Hex(text: String): String =
            MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
    }
}

/** What a shared album's page says: its title and its pictures, in page order. */
data class AlbumPage(val title: String?, val photos: List<RemotePhoto>)

/**
 * Reads a Google Photos shared album page.
 *
 * Google has no public API for shared albums, so this reads the page the share link opens in a browser and picks out
 * the picture addresses embedded in it. The page is not a contract: if Google changes it, no pictures are found.
 * Approach and pattern derived from tv-album-screensaver (MIT), see THIRD_PARTY_NOTICES.md.
 */
object GooglePhotosAlbum {

    private val PICTURE =
        Regex("""\["(https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_-]{20,})",(\d{2,5}),(\d{2,5})""")
    private val TITLE = Regex("<title>([^<]*)</title>")
    private const val TITLE_SUFFIX = " - Google Photos"

    /** Pictures smaller than this on either side are avatars or covers, not album pictures. */
    private const val MIN_SIDE = 200

    fun parse(html: String): AlbumPage {
        val text = html.replace("\\u003d", "=").replace("\\/", "/")
        val photos = LinkedHashMap<String, RemotePhoto>()
        for (match in PICTURE.findAll(text)) {
            val url = match.groupValues[1]
            if (url in photos) continue
            val width = match.groupValues[2].toInt()
            val height = match.groupValues[3].toInt()
            if (width < MIN_SIDE || height < MIN_SIDE) continue
            photos[url] = RemotePhoto(url, width, height)
        }
        val title = TITLE.find(html)?.groupValues?.get(1)
            ?.let(::decodeEntities)
            ?.removeSuffix(TITLE_SUFFIX)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "Google Photos" }
        return AlbumPage(title, photos.values.toList())
    }

    private fun decodeEntities(text: String): String = text
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}
