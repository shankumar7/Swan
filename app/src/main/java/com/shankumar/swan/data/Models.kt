package com.shankumar.swan.data

enum class MediaKind { IMAGE, VIDEO }

data class MediaItem(
    val kind: MediaKind,
    val url: String,
    val thumb: String,
    val fileName: String,
    val width: Int,
    val height: Int,
    /** Video length in seconds, when Instagram reports it. */
    val durationSec: Int? = null,
)

enum class LinkKind(val label: String) { POST("Post"), REEL("Reel"), STORY("Story") }

data class FetchResult(
    val kind: LinkKind,
    val owner: String,
    val caption: String,
    val items: List<MediaItem>,
    val verified: Boolean = false,
)

/** A failure with a message that can be shown to the user as-is. */
class SwanException(message: String, val needsLogin: Boolean = false) : Exception(message)

sealed interface ParsedLink {
    data class Post(val shortcode: String, val isReel: Boolean) : ParsedLink
    data class Story(val username: String, val storyId: String?) : ParsedLink
    data class Share(val url: String) : ParsedLink
}

object LinkParser {
    private val post = Regex("""instagram\.com/(?:[\w.]+/)?(p|reel|reels|tv)/([\w-]+)""", RegexOption.IGNORE_CASE)
    private val story = Regex("""instagram\.com/stories/([\w.]+)(?:/(\d+))?""", RegexOption.IGNORE_CASE)
    private val share = Regex("""https?://(?:www\.)?instagram\.com/share/\S+""", RegexOption.IGNORE_CASE)
    private val profile = Regex("""instagram\.com/([\w.]+)/?(?:\?|$)""", RegexOption.IGNORE_CASE)
    private val username = Regex("""@?([\w.]{1,30})""")
    private val anyUrl = Regex("""https?://\S+""")

    /** Pull the first Instagram link out of shared text such as "Check this out https://…". */
    fun extractLink(text: String): String =
        anyUrl.findAll(text).map { it.value }.firstOrNull { "instagram.com" in it || "instagr.am" in it } ?: text.trim()

    fun parse(input: String): ParsedLink {
        val text = input.trim()
        if (text.isEmpty()) throw SwanException("Paste an Instagram link first.")
        // Share links ("/share/reel/<code>") carry a share code, not a post code: resolve them first.
        share.find(text)?.let { return ParsedLink.Share(it.value) }
        post.find(text)?.let { m ->
            val type = m.groupValues[1].lowercase()
            return ParsedLink.Post(m.groupValues[2], isReel = type != "p")
        }
        story.find(text)?.let { m ->
            return ParsedLink.Story(m.groupValues[1], m.groupValues[2].ifEmpty { null })
        }
        username.matchEntire(text)?.let { return ParsedLink.Story(it.groupValues[1], null) }
        profile.find(text)?.let { m ->
            val name = m.groupValues[1]
            if (name !in setOf("p", "reel", "reels", "stories", "explore", "accounts")) return ParsedLink.Story(name, null)
        }
        throw SwanException("That doesn't look like an Instagram post, reel, story link or username.")
    }

    /** Best guess while typing, for highlighting the matching chip. */
    fun detect(input: String): LinkKind? = runCatching {
        when (val p = parse(input)) {
            is ParsedLink.Post -> if (p.isReel) LinkKind.REEL else LinkKind.POST
            is ParsedLink.Story -> LinkKind.STORY
            is ParsedLink.Share -> when {
                "/reel" in input -> LinkKind.REEL
                "/p/" in input -> LinkKind.POST
                else -> null
            }
        }
    }.getOrNull()
}
