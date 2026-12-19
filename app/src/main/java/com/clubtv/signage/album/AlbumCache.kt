package com.clubtv.signage.album

import android.util.Log
import com.clubtv.signage.net.Http
import java.io.File
import java.io.IOException

/**
 * Local copy of one Google Photos shared album, so the TV keeps showing pictures when the internet is down.
 * Pictures already on the TV are not downloaded again; pictures that left the album are deleted only after the new
 * ones have arrived, so a failed sync never leaves the screen empty.
 */
/** [link] is a canonical album link from [AlbumId.normalize]. */
class AlbumCache(root: File, val link: String, private val maxWidth: Int, private val maxHeight: Int) {

    private val dir = File(root, AlbumId.folderName(link))
    private val index = File(dir, ".index")

    /** The album's title as Google shows it, once synced. */
    fun title(): String? = readIndex()?.firstOrNull()?.takeIf { it.isNotEmpty() }

    /** The pictures on the TV, in album order. */
    fun files(): List<File> = readIndex()?.drop(1)?.map { File(dir, it) }?.filter { it.isFile }.orEmpty()

    /** Reads the album page only, without downloading pictures (used by the settings' check). */
    fun fetchPage(): AlbumPage {
        val html = String(Http.get(link, "text/html", PAGE_MAX_BYTES), Charsets.UTF_8)
        val page = GooglePhotosAlbum.parse(html)
        if (page.photos.isEmpty()) throw IOException("no pictures found in album $link")
        return page
    }

    /** Downloads new pictures and removes those that left the album. Returns the number of pictures on the TV. */
    fun sync(): Int {
        val page = fetchPage()
        val wanted = page.photos.take(MAX_PHOTOS)
        dir.mkdirs()
        var failed = 0
        for (photo in wanted) {
            val target = File(dir, photo.fileName)
            if (target.isFile) continue
            try {
                val data = Http.get(photo.downloadUrl(maxWidth, maxHeight), "image/*", IMAGE_MAX_BYTES)
                val part = File(dir, ".${target.name}.part")
                part.writeBytes(data)
                if (!part.renameTo(target)) part.delete()
            } catch (e: IOException) {
                failed++
                Log.w(TAG, "download failed: ${photo.fileName}", e)
            }
        }
        if (failed == wanted.size) throw IOException("no picture could be downloaded from album $link")
        val present = wanted.map { it.fileName }.filter { File(dir, it).isFile }
        index.writeText((listOf(page.title.orEmpty()) + present).joinToString("\n"))
        val keep = present.toSet()
        dir.listFiles()?.forEach { if (!it.name.startsWith(".") && it.name !in keep) it.delete() }
        return present.size
    }

    private fun readIndex(): List<String>? = if (index.isFile) index.readLines() else null

    companion object {
        private const val TAG = "AlbumCache"
        private const val MAX_PHOTOS = 200
        private const val PAGE_MAX_BYTES = 8 * 1024 * 1024
        private const val IMAGE_MAX_BYTES = 15 * 1024 * 1024
    }
}
