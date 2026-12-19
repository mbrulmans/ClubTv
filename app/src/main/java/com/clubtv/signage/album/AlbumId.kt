package com.clubtv.signage.album

import java.security.MessageDigest

/**
 * A Google Photos shared album, identified by the link it is read from. Two forms open an album without signing in:
 * - the short share link, `https://photos.app.goo.gl/cFLp8T9qYkMyrXzt5` (a bare `cFLp8T9qYkMyrXzt5` is accepted too);
 * - the long share link it leads to, `https://photos.google.com/share/AF1Qip…?key=…` (the `key` is required).
 * A `photos.google.com/album/…` address is the owner's private view and needs a Google sign-in: it is refused.
 */
object AlbumId {

    private const val SHORT_LINK_PREFIX = "https://photos.app.goo.gl/"
    private val SHORT_ID = Regex("^[A-Za-z0-9_-]{6,64}$")
    private val LONG_LINK = Regex("""photos\.google\.com/(?:u/\d+/)?share/([A-Za-z0-9_-]{20,})\?(?:.*&)?key=([A-Za-z0-9_-]{10,})""")

    /** Why a link was refused, in French for the settings screen; null when the link is usable. */
    fun problem(input: String): String? = when {
        normalize(input) != null -> null
        input.contains("photos.google.com") && input.contains("/album/") ->
            "lien privé de l’album : utilisez son lien de partage (Partager → Copier le lien)"
        input.contains("photos.google.com/share/") -> "lien de partage incomplet (il manque « key= »)"
        else -> "lien d’album non reconnu"
    }

    /** Returns the canonical link the album is read from, or null when [input] is not a usable album link. */
    fun normalize(input: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return null
        LONG_LINK.find(text)?.let { m ->
            return "https://photos.google.com/share/${m.groupValues[1]}?key=${m.groupValues[2]}"
        }
        if (text.contains("photos.google.com")) return null
        var id = text.substringBefore('?').substringBefore('#').trimEnd('/')
        if (id.contains('/')) id = id.substringAfterLast('/')
        return if (SHORT_ID.matches(id)) SHORT_LINK_PREFIX + id else null
    }

    /** A short, stable folder name for the album's local copy. */
    fun folderName(link: String): String =
        MessageDigest.getInstance("SHA-1").digest(link.toByteArray(Charsets.UTF_8))
            .take(8).joinToString("") { "%02x".format(it) }
}
