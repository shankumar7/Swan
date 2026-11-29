package com.shankumar.swan

import com.shankumar.swan.data.Instagram
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.MediaKind
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmbedParseTest {
    private fun node(video: Boolean, i: Int) = JSONObject()
        .put("__typename", if (video) "GraphVideo" else "GraphImage")
        .put("is_video", video)
        .put("display_url", "https://scontent.cdninstagram.com/v/t51/$i.jpg?x=1")
        .apply { if (video) put("video_url", "https://scontent.cdninstagram.com/o1/v/t16/$i.mp4").put("video_duration", 17.6) }
        .put("dimensions", JSONObject().put("width", 1080).put("height", if (video) 1920 else 1350))

    private fun page(media: JSONObject): String {
        val ctx = JSONObject().put("gql_data", JSONObject().put("shortcode_media", media)).toString()
        // The page embeds the context as an escaped JSON string inside a larger script.
        return """<html><script>window.__x = {"foo":1,"contextJSON":${JSONObject.quote(ctx)},"bar":2};</script></html>"""
    }

    @Test fun parsesReelFromEmbedPage() {
        val media = node(true, 1).put("shortcode", "DAbc123").put("product_type", "clips")
            .put("owner", JSONObject().put("username", "kyoto.walks").put("is_verified", true))
            .put("edge_media_to_caption", JSONObject().put("edges", JSONArray().put(JSONObject().put("node", JSONObject().put("text", "Morning mist")))))
        val parsed = Instagram.embedMedia(page(media))
        assertNotNull(parsed)
        val r = Instagram.parseLegacyNode(parsed!!, LinkKind.REEL)!!
        assertEquals("kyoto.walks", r.owner)
        assertEquals(true, r.verified)
        assertEquals("Morning mist", r.caption)
        assertEquals(1, r.items.size)
        assertEquals(MediaKind.VIDEO, r.items[0].kind)
        assertEquals(18, r.items[0].durationSec)
        assertEquals("kyoto.walks_DAbc123.mp4", r.items[0].fileName)
    }

    @Test fun parsesCarousel() {
        val kids = JSONArray().put(JSONObject().put("node", node(false, 1))).put(JSONObject().put("node", node(true, 2)))
        val media = node(false, 0).put("shortcode", "C1").put("owner", JSONObject().put("username", "studio"))
            .put("edge_sidecar_to_children", JSONObject().put("edges", kids))
        val r = Instagram.parseLegacyNode(Instagram.embedMedia(page(media))!!, LinkKind.POST)!!
        assertEquals(listOf(MediaKind.IMAGE, MediaKind.VIDEO), r.items.map { it.kind })
        assertEquals("studio_C1_2.mp4", r.items[1].fileName)
    }

    @Test fun rejectsVideoWithoutFileAndForeignUrls() {
        val noFile = node(false, 1).put("is_video", true).put("owner", JSONObject().put("username", "a"))
        assertNull(Instagram.parseLegacyNode(noFile, LinkKind.REEL))
        val evil = JSONObject().put("display_url", "https://evil.com/x.jpg").put("owner", JSONObject().put("username", "a"))
        assertNull(Instagram.parseLegacyNode(evil, LinkKind.POST))
        assertNull(Instagram.embedMedia("<html>no data here</html>"))
    }
}
