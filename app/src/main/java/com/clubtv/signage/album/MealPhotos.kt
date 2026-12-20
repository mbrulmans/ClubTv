package com.clubtv.signage.album

import android.util.Log
import com.clubtv.signage.net.Http
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The photos of the meals sheet (SPEC 4.7): one picture per meal, from a Google Photos share link. Three forms work
 * without signing in:
 * - a shared album or a shared single photo (`photos.app.goo.gl/…` or `photos.google.com/share/…?key=…`): its first
 *   picture is used (a single shared photo is a one-picture album);
 * - one photo inside a shared album (`photos.google.com/share/<album>/photo/<photo>?key=…`): that photo is used.
 *
 * Each picture is downloaded once, sized for the meal card, and kept in [root]; pictures no meal uses any more are
 * deleted. A link that cannot be read leaves its meal without a photo, never breaks the screen.
 */
class MealPhotos(private val root: File) {

    /** The picture of [link] on the TV, or null when it has not been downloaded. */
    fun file(link: String): File? = File(root, fileName(link)).takeIf { it.isFile }

    /** Downloads the pictures of [links] that are not on the TV yet, and deletes those no longer used. */
    fun sync(links: Collection<String>) {
        root.mkdirs()
        for (link in links.toSet()) {
            if (file(link) != null) continue
            try {
                download(link)
            } catch (e: IOException) {
                Log.w(TAG, "meal photo not downloaded: $link", e)
            }
        }
        val keep = links.map(::fileName).toSet()
        root.listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    private fun download(link: String) {
        val data = Http.get(pick(link).downloadUrl(MAX_WIDTH, MAX_HEIGHT), "image/*", IMAGE_MAX_BYTES)
        val target = File(root, fileName(link))
        val part = File(root, ".${target.name}.part")
        part.writeBytes(data)
        if (!part.renameTo(target)) part.delete()
    }

    companion object {
        private const val TAG = "MealPhotos"
        /** Big enough for a meal card on the 1280×720 screen. */
        private const val MAX_WIDTH = 800
        private const val MAX_HEIGHT = 600
        private const val PAGE_MAX_BYTES = 8 * 1024 * 1024
        private const val IMAGE_MAX_BYTES = 15 * 1024 * 1024

        private val PHOTO_LINK = Regex(
            """photos\.google\.com/(?:u/\d+/)?share/([A-Za-z0-9_-]{20,})/photo/([A-Za-z0-9_-]{20,})\?(?:.*&)?key=([A-Za-z0-9_-]{10,})""",
        )

        /** The canonical link a meal photo is read from, or null when [input] is not a usable Google Photos link. */
        fun normalize(input: String): String? {
            PHOTO_LINK.find(input)?.let { m ->
                val (album, photo, key) = m.destructured
                return "https://photos.google.com/share/$album/photo/$photo?key=$key"
            }
            return AlbumId.normalize(input)
        }

        /** Why a link was refused, in French for the settings' check; null when it is usable. */
        fun problem(input: String): String? = if (normalize(input) != null) null else AlbumId.problem(input)

        /**
         * The picture [link] stands for: for a photo inside an album, the one carrying the photo's ID on the page
         * (the page also lists the album's other pictures); otherwise the first picture. Throws [IOException].
         */
        fun pick(link: String): RemotePhoto {
            val html = String(Http.get(link, "text/html", PAGE_MAX_BYTES), Charsets.UTF_8)
            val photoId = PHOTO_LINK.find(link)?.groupValues?.get(2)
            if (photoId != null) {
                val text = html.replace("\\u003d", "=").replace("\\/", "/")
                Regex("""\["${Regex.escape(photoId)}",\["(https://lh3\.googleusercontent\.com/pw/[A-Za-z0-9_-]{20,})",(\d{2,5}),(\d{2,5})""")
                    .find(text)?.let { m ->
                        return RemotePhoto(m.groupValues[1], m.groupValues[2].toInt(), m.groupValues[3].toInt())
                    }
            }
            return GooglePhotosAlbum.parse(html).photos.firstOrNull() ?: throw IOException("no picture found at $link")
        }

        private fun fileName(link: String): String =
            MessageDigest.getInstance("SHA-1").digest(link.toByteArray(Charsets.UTF_8))
                .take(10).joinToString("") { "%02x".format(it) } + ".jpg"
    }
}
