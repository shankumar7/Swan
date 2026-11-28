package com.shankumar.swan

import com.shankumar.swan.data.Instagram
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.ParsedLink
import com.shankumar.swan.data.SwanException
import com.shankumar.swan.data.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun parsesPostsReelsStoriesAndUsernames() {
        assertEquals(ParsedLink.Post("C9xYz12AbC", isReel = true), LinkParser.parse("https://www.instagram.com/reel/C9xYz12AbC/?igsh=abc"))
        assertEquals(ParsedLink.Post("ABC_-1", isReel = false), LinkParser.parse("instagram.com/p/ABC_-1/"))
        assertEquals(ParsedLink.Post("XYZ", isReel = false), LinkParser.parse("https://www.instagram.com/someone/p/XYZ/"))
        assertEquals(ParsedLink.Story("natgeo", "3456789"), LinkParser.parse("https://instagram.com/stories/natgeo/3456789/"))
        assertEquals(ParsedLink.Story("natgeo", null), LinkParser.parse("@natgeo"))
        assertEquals(ParsedLink.Story("natgeo", null), LinkParser.parse("https://www.instagram.com/natgeo/"))
        assertTrue(LinkParser.parse("https://www.instagram.com/share/reel/BAxyz") is ParsedLink.Share)
    }

    @Test fun rejectsNonInstagramInput() {
        listOf("", "https://youtube.com/watch?v=1", "hello world!!", "https://www.instagram.com/explore/").forEach {
            try { LinkParser.parse(it); throw AssertionError("accepted: $it") } catch (_: SwanException) {}
        }
    }

    @Test fun extractsLinkFromSharedText() {
        assertEquals(
            "https://www.instagram.com/reel/abc/?igsh=1",
            LinkParser.extractLink("Check this out https://www.instagram.com/reel/abc/?igsh=1 lol"),
        )
        assertEquals(LinkKind.REEL, LinkParser.detect("https://www.instagram.com/reel/abc/"))
        assertNull(LinkParser.detect("not a link!!"))
    }

    @Test fun onlyInstagramCdnUrlsAreAccepted() {
        assertTrue(Instagram.isCdnUrl("https://scontent-lhr8-1.cdninstagram.com/v/t51/abc.jpg?x=1"))
        assertTrue(Instagram.isCdnUrl("https://video.fbcdn.net/v/abc.mp4"))
        assertFalse(Instagram.isCdnUrl("http://scontent.cdninstagram.com/abc.jpg"))        // no plain http
        assertFalse(Instagram.isCdnUrl("https://cdninstagram.com.evil.com/abc.jpg"))       // look-alike host
        assertFalse(Instagram.isCdnUrl("https://evil.com/?u=cdninstagram.com"))
        assertFalse(Instagram.isCdnUrl("file:///data/data/com.shankumar.swan/x"))
        assertFalse(Instagram.isCdnUrl("javascript:alert(1)"))
    }

    @Test fun decodesShortcodeToMediaId() {
        assertEquals("1", Instagram.mediaId("B"))
        assertEquals("64", Instagram.mediaId("BA"))
        // Known pair from Instagram: shortcode "Bxyz" style codes are big-endian base64.
        assertEquals((1L * 64 * 64 * 64 + 49L * 64 * 64 + 50L * 64 + 51L).toString(), Instagram.mediaId("Bxyz"))
    }

    @Test fun comparesVersionsNumerically() {
        assertTrue(Updater.isNewer("2.10.0", "2.9.9"))
        assertTrue(Updater.isNewer("3", "2.9"))
        assertTrue(Updater.isNewer("2.2.1", "2.2.0"))
        assertFalse(Updater.isNewer("2.2.0", "2.2.0"))
        assertFalse(Updater.isNewer("2.1.9", "2.2.0"))
        assertFalse(Updater.isNewer("2.2.0-beta", "2.2.0"))
    }
}
