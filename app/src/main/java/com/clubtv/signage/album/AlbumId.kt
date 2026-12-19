package com.clubtv.signage.album

/**
 * The ID of a Google Photos shared album: the last segment of its short share link,
 * e.g. `cFLp8T9qYkMyrXzt5` for `https://photos.app.goo.gl/cFLp8T9qYkMyrXzt5`.
 */
object AlbumId {

    const val SHORT_LINK_PREFIX = "https://photos.app.goo.gl/"

    private val VALID = Regex("^[A-Za-z0-9_-]{6,64}$")

    /**
     * Returns the album ID from what the user typed, or null when it is not one.
     * A whole short link pasted by mistake is accepted and reduced to its last segment.
     * A long `photos.google.com/share/...` link is refused: it needs its `key` parameter, so its last segment alone
     * does not open the album.
     */
    fun normalize(input: String): String? {
        var text = input.trim()
        if (text.isEmpty() || text.contains("photos.google.com")) return null
        text = text.substringBefore('?').substringBefore('#').trimEnd('/')
        if (text.contains('/')) text = text.substringAfterLast('/')
        return if (VALID.matches(text)) text else null
    }

    /** The share link the album is read from. */
    fun url(id: String): String = SHORT_LINK_PREFIX + id
}
