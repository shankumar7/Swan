package com.shankumar.swan.data

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Shares cookies with the WebView, so logging in on the login screen logs in the API client too. */
private class WebViewCookieJar : CookieJar {
    private val cm get() = CookieManager.getInstance()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { cm.setCookie(url.toString(), it.toString()) }
        cm.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val raw = cm.getCookie(url.toString()) ?: return emptyList()
        return raw.split(";").mapNotNull { Cookie.parse(url, it.trim()) }
    }
}

/**
 * Talks to Instagram's web API. Posts, reels and stories all come back in the same
 * "v1 media" JSON shape, so one parser handles everything.
 */
object Instagram {
    const val BASE = "https://www.instagram.com"
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val APP_ID = "936619743392459"
    private const val DOC_ID_POST = "27128499623469141"
    private const val LOGIN_MSG = "Instagram wants you to log in first. Tap the account button at the top."

    val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(WebViewCookieJar())
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request()
            chain.proceed(if (req.header("User-Agent") == null) req.newBuilder().header("User-Agent", UA).build() else req)
        }
        .build()

    fun cookie(name: String): String? =
        CookieManager.getInstance().getCookie(BASE)
            ?.split(";")?.map { it.trim() }
            ?.firstOrNull { it.startsWith("$name=") }
            ?.substringAfter("=")?.takeIf { it.isNotEmpty() && it != "\"\"" }

    val isLoggedIn: Boolean get() = cookie("sessionid") != null

    fun logout() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
    }

    // ------------------------------------------------------------------ public API

    fun fetch(input: String): FetchResult = when (val link = LinkParser.parse(LinkParser.extractLink(input))) {
        is ParsedLink.Post -> fetchPost(link.shortcode, if (link.isReel) LinkKind.REEL else LinkKind.POST)
        is ParsedLink.Story -> fetchStories(link.username, link.storyId)
        is ParsedLink.Share -> {
            val resolved = resolveRedirect(link.url)
            if (resolved.contains("/share/")) throw SwanException("Couldn't open that share link.")
            fetch(resolved)
        }
    }

    /** The logged-in account's username, or null when not logged in. */
    fun currentUsername(): String? {
        if (!isLoggedIn) return null
        return runCatching {
            getJson("$BASE/api/v1/accounts/edit/web_form_data/")
                .optJSONObject("form_data")?.optString("username")?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "Logged in"
    }

    // ------------------------------------------------------------------ posts & reels

    private fun fetchPost(shortcode: String, kind: LinkKind): FetchResult {
        var firstError: SwanException? = null
        if (isLoggedIn) {
            try {
                val json = getJson("$BASE/api/v1/media/${mediaId(shortcode)}/info/")
                val item = json.optJSONArray("items")?.optJSONObject(0)
                if (item != null) return parseMedia(item, kind)
            } catch (e: SwanException) {
                firstError = e
            }
        }
        val items = try {
            graphqlPost(shortcode)
        } catch (e: SwanException) {
            throw firstError?.takeIf { !it.needsLogin } ?: e
        }
        val item = items?.optJSONObject(0)
            ?: throw firstError ?: SwanException(
                if (isLoggedIn) "Post not found. It may be deleted, or from a private account you don't follow." else LOGIN_MSG,
                needsLogin = !isLoggedIn,
            )
        return parseMedia(item, kind)
    }

    private fun graphqlPost(shortcode: String): JSONArray? {
        val variables = JSONObject()
            .put("shortcode", shortcode)
            .put("__relay_internal__pv__PolarisAIGMMediaWebLabelEnabledrelayprovider", false)
            .toString()
        val form = FormBody.Builder()
            .add("variables", variables)
            .add("doc_id", DOC_ID_POST)
            .add("server_timestamps", "true")
        val builder = Request.Builder()
        if (isLoggedIn) {
            builder.url("$BASE/graphql/query")
        } else {
            // Logged out, the web app queries api/graphql with tokens from its start page.
            val (lsd, av) = webTokens()
            form.add("lsd", lsd)
            av?.let { form.add("av", it) }
            builder.url("$BASE/api/graphql")
                .header("X-FB-LSD", lsd)
                .header("Sec-Fetch-Dest", "empty")
                .header("Sec-Fetch-Mode", "cors")
                .header("Sec-Fetch-Site", "same-origin")
        }
        val json = execJson(builder.igHeaders().post(form.build()).build())
        return json.optJSONObject("data")
            ?.optJSONObject("xdt_api__v1__media__shortcode__web_info")
            ?.optJSONArray("items")
    }

    private fun webTokens(): Pair<String, String?> {
        val html = http.newCall(
            Request.Builder().url("$BASE/").header("Accept", "text/html").header("Accept-Language", "en-US,en;q=0.9").build()
        ).execute().use { it.body?.string().orEmpty() }
        val lsd = Regex(""""LSD",\[],\{[^{}]*"token":"([^"]+)"""").find(html)?.groupValues?.get(1)
            ?: throw SwanException(LOGIN_MSG, needsLogin = true)
        val av = Regex(""""IG_USER_EIMU":"?(\d+)""").find(html)?.groupValues?.get(1)
        return lsd to av
    }

    // ------------------------------------------------------------------ stories

    private fun fetchStories(username: String, storyId: String?): FetchResult {
        if (!isLoggedIn) throw SwanException("Stories need you to log in. Tap the account button at the top.", needsLogin = true)
        val user = getJson("$BASE/api/v1/users/web_profile_info/?username=${URLEncoder.encode(username, "UTF-8")}")
            .optJSONObject("data")?.optJSONObject("user")
            ?: throw SwanException("@$username doesn't exist.")
        val id = user.optString("id")
        val json = getJson("$BASE/api/v1/feed/reels_media/?reel_ids=$id")
        val reel = json.optJSONObject("reels")?.optJSONObject(id) ?: json.optJSONArray("reels_media")?.optJSONObject(0)
        val arr = reel?.optJSONArray("items")
        if (arr == null || arr.length() == 0) {
            throw SwanException(
                if (user.optBoolean("is_private") && !user.optBoolean("followed_by_viewer")) "@$username is private and you don't follow them."
                else "@$username has no active stories right now."
            )
        }
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { storyId == null || it.optString("pk") == storyId || it.optString("id").startsWith(storyId) }
            .mapNotNull { n -> toItem(n, "${username}_story_${fmt.format(Date(n.optLong("taken_at") * 1000))}") }
        if (items.isEmpty()) throw SwanException("That story has expired.")
        val count = items.size
        return FetchResult(LinkKind.STORY, username, "$count active stor${if (count == 1) "y" else "ies"}", items)
    }

    // ------------------------------------------------------------------ parsing

    private fun parseMedia(m: JSONObject, kind: LinkKind): FetchResult {
        val owner = m.optJSONObject("user")?.optString("username").orEmpty().ifBlank { "instagram" }
        val code = m.optString("code").ifBlank { "media" }
        val caption = m.optJSONObject("caption")?.optString("text").orEmpty()
        val carousel = m.optJSONArray("carousel_media")
        val nodes = if (carousel != null && carousel.length() > 0) (0 until carousel.length()).map { carousel.getJSONObject(it) } else listOf(m)
        val items = nodes.mapIndexedNotNull { i, n ->
            toItem(n, "${owner}_$code" + if (nodes.size > 1) "_${i + 1}" else "")
        }
        if (items.isEmpty()) throw SwanException("No downloadable media found in that post.")
        val realKind = if (kind == LinkKind.POST && m.optInt("media_type") == 2 && m.optString("product_type") == "clips") LinkKind.REEL else kind
        return FetchResult(realKind, owner, caption, items)
    }

    private data class Version(val url: String, val w: Int, val h: Int)

    private fun versions(arr: JSONArray?): List<Version> =
        if (arr == null) emptyList()
        else (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .mapNotNull { o -> o.optString("url").takeIf { it.startsWith("http") }?.let { Version(it, o.optInt("width"), o.optInt("height")) } }

    private fun toItem(n: JSONObject, baseName: String): MediaItem? {
        val images = versions(n.optJSONObject("image_versions2")?.optJSONArray("candidates")).sortedBy { it.w }
        val videos = versions(n.optJSONArray("video_versions"))
        val bestImage = images.lastOrNull()
        // A ~640px thumbnail keeps the grid fast and light on data.
        val thumb = (images.firstOrNull { it.w >= 640 } ?: bestImage)?.url
        val bestVideo = videos.maxByOrNull { it.w.toLong() * it.h }
        return when {
            bestVideo != null -> MediaItem(MediaKind.VIDEO, bestVideo.url, thumb ?: bestVideo.url, "$baseName.mp4", bestVideo.w, bestVideo.h)
            bestImage != null -> MediaItem(MediaKind.IMAGE, bestImage.url, thumb ?: bestImage.url, "$baseName.jpg", bestImage.w, bestImage.h)
            else -> null
        }
    }

    // ------------------------------------------------------------------ http

    private fun Request.Builder.igHeaders(): Request.Builder = apply {
        header("Accept", "*/*")
        header("Accept-Language", "en-US,en;q=0.9")
        header("X-IG-App-ID", APP_ID)
        header("X-Requested-With", "XMLHttpRequest")
        header("X-ASBD-ID", "129477")
        header("Origin", BASE)
        header("Referer", "$BASE/")
        cookie("csrftoken")?.let { header("X-CSRFToken", it) }
    }

    private fun getJson(url: String): JSONObject = execJson(Request.Builder().url(url).igHeaders().build())

    private fun execJson(req: Request): JSONObject = http.newCall(req).execute().use { r ->
        val body = r.body?.string().orEmpty()
        when {
            r.code == 404 -> throw SwanException("Not found. It may be deleted, or from a private account you don't follow.")
            r.code == 429 -> throw SwanException("Instagram is rate-limiting you. Wait a few minutes and try again.")
            r.code == 401 || r.code == 403 -> throw loginError()
            !r.isSuccessful && !body.trimStart().startsWith("{") -> throw SwanException("Instagram returned an error (${r.code}). Try again.")
        }
        val text = body.trimStart().removePrefix("for (;;);")
        if (!text.startsWith("{")) throw loginError()
        val json = JSONObject(text)
        if (json.optString("status") == "fail" || json.optBoolean("require_login")) {
            val msg = json.optString("message")
            if (json.optBoolean("require_login") || msg.contains("login", true)) throw SwanException(LOGIN_MSG, needsLogin = true)
            if (msg.contains("checkpoint", true) || msg.contains("challenge", true))
                throw SwanException("Instagram wants to verify your account. Open the Instagram app, then log in to Swan again.", needsLogin = true)
            if (msg.contains("wait", true)) throw SwanException("Instagram is rate-limiting you. Wait a few minutes and try again.")
            throw SwanException(msg.ifBlank { "Instagram refused the request." })
        }
        json
    }

    private fun loginError() = SwanException(
        if (isLoggedIn) "Instagram didn't accept your login. It may have expired. Log in again." else LOGIN_MSG,
        needsLogin = true,
    )

    private fun resolveRedirect(url: String): String =
        http.newCall(Request.Builder().url(url).header("Accept", "text/html").build()).execute().use { it.request.url.toString() }

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /** Instagram shortcodes are base64-encoded media ids. */
    fun mediaId(shortcode: String): String {
        var id = BigInteger.ZERO
        val sixtyFour = BigInteger.valueOf(64)
        for (c in shortcode.take(11)) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) throw SwanException("That link has an invalid post code.")
            id = id.multiply(sixtyFour).add(BigInteger.valueOf(v.toLong()))
        }
        return id.toString()
    }
}
