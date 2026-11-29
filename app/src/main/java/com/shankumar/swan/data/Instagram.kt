package com.shankumar.swan.data

import android.content.Context
import android.content.SharedPreferences
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebStorage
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Shares cookies with the login WebView, so the account client is logged in exactly as the browser is. */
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

/** Throwaway in-memory cookies for logged-out requests; never touches the account's cookies. */
private class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, Cookie>()
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { store["${it.domain}|${it.name}"] = it }
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        store.values.removeIf { it.expiresAt < now }
        return store.values.filter { it.matches(url) }
    }
    fun get(name: String) = store.values.firstOrNull { it.name == name }?.value
}

/**
 * Talks to Instagram's web API. Posts, reels and stories all come back in the same
 * "v1 media" JSON shape, so one parser handles everything.
 *
 * Account safety rules:
 *  - Public posts and reels are fetched logged out first; the account is used only when needed.
 *  - Logged-in requests look exactly like the login browser: same user agent, same cookies.
 *  - Logged-in requests are spaced out, and when Instagram pushes back (rate limit, checkpoint)
 *    Swan stops using the account for a cooldown period instead of retrying.
 *  - Results are cached briefly so repeating a link doesn't repeat the requests.
 */
object Instagram {
    const val BASE = "https://www.instagram.com"
    private const val DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val APP_ID_DESKTOP = "936619743392459"   // instagram.com on desktop
    private const val APP_ID_MOBILE = "1217981644879628"   // instagram.com in a mobile browser
    private const val DOC_ID_POST = "27128499623469141"
    private const val LOGIN_MSG = "Instagram needs you to be logged in to load this."

    private const val MIN_ACCOUNT_GAP_MS = 2_500L
    private const val COOLDOWN_RATE_LIMIT_MS = 15 * 60_000L
    private const val COOLDOWN_CHECKPOINT_MS = 60 * 60_000L
    private const val CACHE_MS = 15 * 60_000L

    /**
     * The phone's WebView user agent without its embedded-browser markers ("; wv" and "Version/4.0"),
     * i.e. exactly what Chrome on this phone sends. Meta's login pages may refuse to render for
     * user agents that announce an embedded WebView. Used by both the login page and API calls.
     */
    fun browserUa(webViewUa: String): String =
        webViewUa.replace("; wv)", ")").replace(Regex("""Version/\d+(\.\d+)*\s*"""), "")

    val userAgent: String get() = deviceUa

    private lateinit var prefs: SharedPreferences
    /** The phone's real WebView user agent, used by both the login page and logged-in API calls. */
    private var deviceUa: String = DESKTOP_UA

    fun init(context: Context) {
        prefs = context.getSharedPreferences("swan_account", Context.MODE_PRIVATE)
        deviceUa = runCatching { browserUa(WebSettings.getDefaultUserAgent(context)) }.getOrDefault(DESKTOP_UA)
    }

    /** For Instagram's CDN only (thumbnails, downloads, video). Carries no cookies at all. */
    val cdn: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", deviceUa).header("Referer", "$BASE/").build())
        }
        .build()

    private val anonCookies = MemoryCookieJar()
    private val anon: OkHttpClient = cdn.newBuilder()
        .cookieJar(anonCookies)
        .apply { interceptors().clear() }
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", DESKTOP_UA).build()) }
        .build()

    /** Whether the account was logged in through the desktop login page (then requests must look desktop too). */
    var desktopLogin: Boolean
        get() = ::prefs.isInitialized && prefs.getBoolean("desktop_login", false)
        set(v) { prefs.edit().putBoolean("desktop_login", v).apply() }

    /** The user agent the login page uses, and so every logged-in request after it. */
    fun loginUa(desktop: Boolean): String = if (desktop) DESKTOP_UA else deviceUa
    private val accountAppId get() = if (desktopLogin) APP_ID_DESKTOP else APP_ID_MOBILE

    private val account: OkHttpClient = cdn.newBuilder()
        .cookieJar(WebViewCookieJar())
        .apply { interceptors().clear() }
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", loginUa(desktopLogin)).build()) }
        .build()

    /* What each step of the last fetch got back, shown under "Details" when a fetch fails. */
    private val trail = java.util.Collections.synchronizedList(mutableListOf<String>())
    val lastTrail: List<String> get() = synchronized(trail) { trail.toList() }
    private fun note(step: String) { trail.add(step) }

    private fun accountCookie(name: String): String? =
        CookieManager.getInstance().getCookie(BASE)
            ?.split(";")?.map { it.trim() }
            ?.firstOrNull { it.startsWith("$name=") }
            ?.substringAfter("=")?.takeIf { it.isNotEmpty() && it != "\"\"" }

    val isLoggedIn: Boolean get() = accountCookie("sessionid") != null

    /** Saved at login, so showing it never costs a request. */
    val savedUsername: String? get() = if (isLoggedIn) prefs.getString("username", null) ?: "Logged in" else null

    /** Called once after the login page reports success. */
    fun onLoggedIn(): String {
        val name = runCatching {
            accountGet("$BASE/api/v1/accounts/edit/web_form_data/")
                .optJSONObject("form_data")?.optString("username")?.takeIf { it.isNotBlank() }
        }.getOrNull()
        prefs.edit().putString("username", name).apply()
        return name ?: "Logged in"
    }

    fun logout() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        prefs.edit().clear().apply()
        cache.clear()
    }

    // ------------------------------------------------------------------ cache, pacing, cooldown

    private data class Cached(val at: Long, val result: FetchResult)
    private val cache = ConcurrentHashMap<String, Cached>()
    private var lastAccountCall = 0L

    private fun cooldownLeftMs(): Long = (prefs.getLong("cooldown_until", 0) - System.currentTimeMillis()).coerceAtLeast(0)

    private fun startCooldown(ms: Long) {
        prefs.edit().putLong("cooldown_until", System.currentTimeMillis() + ms).apply()
    }

    /** Refuses account requests during a cooldown, and spaces the rest out. */
    @Synchronized
    private fun paceAccount() {
        val left = cooldownLeftMs()
        if (left > 0) {
            val mins = (left / 60_000) + 1
            throw SwanException(
                "Instagram asked Swan to slow down, so your account is resting for about $mins more minute${if (mins == 1L) "" else "s"}. " +
                    "This protects your account. Public posts and reels still work."
            )
        }
        val wait = lastAccountCall + MIN_ACCOUNT_GAP_MS - System.currentTimeMillis()
        if (wait > 0) Thread.sleep(wait)
        lastAccountCall = System.currentTimeMillis()
    }

    // ------------------------------------------------------------------ public API

    fun fetch(input: String): FetchResult {
        trail.clear()
        val link = LinkParser.parse(LinkParser.extractLink(input))
        val key = when (link) {
            is ParsedLink.Post -> "p:${link.shortcode}"
            is ParsedLink.Story -> "s:${link.username.lowercase()}:${link.storyId}"
            is ParsedLink.Share -> null
        }
        key?.let { k -> cache[k]?.takeIf { System.currentTimeMillis() - it.at < CACHE_MS }?.let { return it.result } }
        val result = when (link) {
            is ParsedLink.Post -> fetchPost(link.shortcode, if (link.isReel) LinkKind.REEL else LinkKind.POST)
            is ParsedLink.Story -> fetchStories(link.username, link.storyId)
            is ParsedLink.Share -> {
                val resolved = resolveShareLink(link.url)
                return fetch(resolved)
            }
        }
        key?.let { cache[it] = Cached(System.currentTimeMillis(), result) }
        return result
    }

    // ------------------------------------------------------------------ posts & reels

    private fun fetchPost(shortcode: String, kind: LinkKind): FetchResult {
        // 1) Logged out: no account involved at all. First the web app's own query...
        var anonError: SwanException? = try {
            anonGraphqlPost(shortcode)?.let { return parseMedia(it, kind) }
            null
        } catch (e: SwanException) {
            note("Web query: ${e.message}")
            e
        } catch (e: java.io.IOException) {
            note("Web query: network error (${e.javaClass.simpleName})")
            null
        }
        // ...then the public embed page that websites use to show posts, which Instagram
        // still serves logged out when it hides the post from the web app.
        try {
            embedPost(shortcode, kind)?.let { return it }
        } catch (e: SwanException) {
            note("Embed page: ${e.message}")
            if (anonError == null) anonError = e
        } catch (e: java.io.IOException) {
            note("Embed page: network error (${e.javaClass.simpleName})")
        }
        // ...and finally the post's own page, which carries the post data for visitors.
        try {
            pagePost("Post page", "$BASE/p/$shortcode/", shortcode, kind)?.let { return it }
        } catch (e: java.io.IOException) {
            note("Post page: network error (${e.javaClass.simpleName})")
        }
        if (!isLoggedIn) {
            val e = anonError
            val rateLimited = lastTrail.any { it.contains("rate limit", true) || it.contains("429") }
            if (rateLimited) throw SwanException(
                "Instagram is limiting logged-out requests from your network right now. " +
                    "Log in to fetch it (logged-in requests aren't affected), or try again later.",
                needsLogin = true,
            )
            throw if (e != null && !e.needsLogin) e else SwanException(
                "Instagram didn't show this post to a logged-out visitor. That happens with private accounts, " +
                    "and sometimes Instagram limits logged-out views on a network. Logging in usually fixes it.",
                needsLogin = true,
            )
        }

        // 2) With the account, only when the logged-out route couldn't get it.
        val item = try {
            accountGet("$BASE/api/v1/media/${mediaId(shortcode)}/info/").optJSONArray("items")?.optJSONObject(0)
                .also { if (it == null) note("Account media info: no media") }
        } catch (e: SwanException) {
            note("Account media info: ${e.message}")
            if (e.message?.contains("slow down") == true) throw e
            null
        } ?: accountGraphqlPost(shortcode).also { if (it == null) note("Account query: no media") }
            ?: throw SwanException("Post not found. It may be deleted, or from a private account you don't follow.")
        return parseMedia(item, kind)
    }

    private fun postVariables(shortcode: String) = JSONObject()
        .put("shortcode", shortcode)
        .put("__relay_internal__pv__PolarisAIGMMediaWebLabelEnabledrelayprovider", false)
        .toString()

    private fun anonGraphqlPost(shortcode: String): JSONObject? {
        val (lsd, av) = webTokens()
        val form = FormBody.Builder()
            .add("variables", postVariables(shortcode))
            .add("doc_id", DOC_ID_POST)
            .add("server_timestamps", "true")
            .add("lsd", lsd)
        av?.let { form.add("av", it) }
        val req = Request.Builder().url("$BASE/api/graphql")
            .igHeaders(APP_ID_DESKTOP, anonCookies.get("csrftoken"))
            .header("X-FB-LSD", lsd)
            .header("Sec-Fetch-Dest", "empty")
            .header("Sec-Fetch-Mode", "cors")
            .header("Sec-Fetch-Site", "same-origin")
            .post(form.build()).build()
        val json = execJson(anon, req, isAccount = false)
        val item = json.optJSONObject("data")?.optJSONObject("xdt_api__v1__media__shortcode__web_info")
            ?.optJSONArray("items")?.optJSONObject(0)
        if (item == null) {
            val err = json.optJSONArray("errors")?.optJSONObject(0)?.optString("message")
                ?: json.optString("message").ifBlank { null }
            note("Web query: no media" + (err?.let { " ($it)" } ?: if (json.isNull("data")) " (data: null)" else ""))
        }
        return item
    }

    private fun accountGraphqlPost(shortcode: String): JSONObject? {
        paceAccount()
        val form = FormBody.Builder()
            .add("variables", postVariables(shortcode))
            .add("doc_id", DOC_ID_POST)
            .add("server_timestamps", "true")
            .build()
        val req = Request.Builder().url("$BASE/graphql/query").igHeaders(accountAppId, accountCookie("csrftoken")).post(form).build()
        return execJson(account, req, isAccount = true)
            .optJSONObject("data")?.optJSONObject("xdt_api__v1__media__shortcode__web_info")
            ?.optJSONArray("items")?.optJSONObject(0)
    }

    /** Reads a post from its public embed page (instagram.com/p/<code>/embed/captioned/). */
    private fun embedPost(shortcode: String, kind: LinkKind): FetchResult? =
        pagePost("Embed page", "$BASE/p/$shortcode/embed/captioned/", shortcode, kind)

    /** Loads an Instagram page logged out and reads the post out of the data embedded in it. */
    private fun pagePost(label: String, url: String, shortcode: String, kind: LinkKind): FetchResult? {
        val html = anon.newCall(
            Request.Builder().url(url)
                .header("Accept", "text/html,application/xhtml+xml").header("Accept-Language", "en-US,en;q=0.9")
                .header("Referer", "https://www.google.com/").build()
        ).execute().use { r ->
            if (r.code == 429) { note("$label: HTTP 429 (rate limited)"); return null }
            if (!r.isSuccessful) { note("$label: HTTP ${r.code}"); return null }
            if (r.request.url.encodedPath.contains("/accounts/login")) { note("$label: redirected to login"); return null }
            r.body?.string().orEmpty()
        }
        return when (val found = pageMedia(html, shortcode)) {
            is PageMedia.V1 -> parseMedia(found.json, kind)
            is PageMedia.Legacy -> parseLegacyNode(found.json, kind) ?: run { note("$label: video file not included"); null }
            null -> { note("$label: no media data in page (${html.length / 1024} KB)"); null }
        }
    }

    internal sealed interface PageMedia {
        data class V1(val json: JSONObject) : PageMedia
        data class Legacy(val json: JSONObject) : PageMedia
    }

    /**
     * Finds the post's data inside an Instagram page. Pages embed it in a few shapes:
     * the web app's own query result (xdt_api__v1__media__shortcode__web_info), the older
     * "shortcode_media" object, or the embed page's escaped "contextJSON".
     */
    internal fun pageMedia(html: String, shortcode: String): PageMedia? {
        for (obj in jsonObjectsAfter(html, "\"xdt_api__v1__media__shortcode__web_info\"")) {
            val items = obj.optJSONArray("items") ?: continue
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                if (it.optString("code").let { c -> c.isEmpty() || c == shortcode }) return PageMedia.V1(it)
            }
        }
        for (obj in jsonObjectsAfter(html, "\"shortcode_media\"")) {
            if (obj.optString("shortcode").let { c -> c.isEmpty() || c == shortcode }) return PageMedia.Legacy(obj)
        }
        embedMedia(html)?.let { return PageMedia.Legacy(it) }
        return null
    }

    /** Every JSON object that directly follows `key:` in the text, parsed with proper brace matching. */
    internal fun jsonObjectsAfter(text: String, key: String, max: Int = 6): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var from = 0
        while (out.size < max) {
            val k = text.indexOf(key, from)
            if (k < 0) break
            from = k + key.length
            var i = from
            while (i < text.length && (text[i] == ':' || text[i].isWhitespace())) i++
            if (i >= text.length || text[i] != '{') continue
            val end = matchingBrace(text, i)
            if (end < 0) continue
            runCatching { JSONObject(text.substring(i, end + 1)) }.getOrNull()?.let(out::add)
            from = end + 1
        }
        return out
    }

    /** Index of the '}' closing the '{' at [start], skipping braces inside JSON strings. */
    private fun matchingBrace(s: String, start: Int): Int {
        var depth = 0
        var inString = false
        var i = start
        while (i < s.length) {
            val c = s[i]
            if (inString) {
                if (c == '\\') i++ else if (c == '"') inString = false
            } else when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> if (--depth == 0) return i
            }
            i++
        }
        return -1
    }

    /** The embed page carries the post as JSON in one of two places, depending on its version. */
    internal fun embedMedia(html: String): JSONObject? {
        // Current pages: "contextJSON":"{...escaped JSON...}" with gql_data.shortcode_media.
        Regex(""""contextJSON":"((?:\\.|[^"\\])*)"""").find(html)?.let { m ->
            val ctx = runCatching { JSONObject(JSONObject("{\"v\":\"${m.groupValues[1]}\"}").getString("v")) }.getOrNull()
            ctx?.optJSONObject("gql_data")?.optJSONObject("shortcode_media")?.let { return it }
            ctx?.optJSONObject("context")?.optJSONObject("media")?.let { return it }
        }
        // Older pages: window.__additionalDataLoaded('extra', {...}).
        Regex("""__additionalDataLoaded\('extra',\s*(\{.*?\})\);</script>""", RegexOption.DOT_MATCHES_ALL).find(html)?.let { m ->
            runCatching { JSONObject(m.groupValues[1]) }.getOrNull()?.optJSONObject("shortcode_media")?.let { return it }
        }
        return null
    }

    /** Parses the older GraphQL "shortcode_media" shape used by embed pages. */
    internal fun parseLegacyNode(m: JSONObject, kind: LinkKind): FetchResult? {
        val owner = m.optJSONObject("owner")?.optString("username").orEmpty().ifBlank { "instagram" }
        val code = m.optString("shortcode").ifBlank { "media" }
        val caption = m.optJSONObject("edge_media_to_caption")?.optJSONArray("edges")
            ?.optJSONObject(0)?.optJSONObject("node")?.optString("text").orEmpty()
        val children = m.optJSONObject("edge_sidecar_to_children")?.optJSONArray("edges")
        val nodes = if (children != null && children.length() > 0)
            (0 until children.length()).mapNotNull { children.optJSONObject(it)?.optJSONObject("node") } else listOf(m)
        val items = nodes.mapIndexedNotNull { i, n ->
            val name = safeFileName("${owner}_$code" + if (nodes.size > 1) "_${i + 1}" else "")
            val dims = n.optJSONObject("dimensions")
            val w = dims?.optInt("width") ?: 0
            val h = dims?.optInt("height") ?: 0
            val display = n.optString("display_url").takeIf(::isCdnUrl)
            val video = n.optString("video_url").takeIf(::isCdnUrl)
            val isVideo = n.optBoolean("is_video") || n.optString("__typename").contains("Video")
            when {
                video != null -> MediaItem(MediaKind.VIDEO, video, display ?: video, "$name.mp4", w, h,
                    n.optDouble("video_duration", 0.0).takeIf { it > 0 }?.let { kotlin.math.round(it).toInt() })
                isVideo -> return null // the embed page left out the video file; let another route handle it
                display != null -> MediaItem(MediaKind.IMAGE, display, display, "$name.jpg", w, h)
                else -> null
            }
        }
        if (items.isEmpty()) return null
        val isReel = kind == LinkKind.REEL || m.optString("product_type") == "clips"
        return FetchResult(if (isReel) LinkKind.REEL else kind, owner, caption, items,
            verified = m.optJSONObject("owner")?.optBoolean("is_verified") == true)
    }

    private var tokens: Pair<String, String?>? = null
    private var tokensAt = 0L

    /** The logged-out web app's page tokens, reused for a while instead of reloading the page every time. */
    @Synchronized
    private fun webTokens(): Pair<String, String?> {
        tokens?.takeIf { System.currentTimeMillis() - tokensAt < 10 * 60_000L }?.let { return it }
        val html = anon.newCall(
            Request.Builder().url("$BASE/").header("Accept", "text/html").header("Accept-Language", "en-US,en;q=0.9").build()
        ).execute().use { r ->
            if (r.code == 429) throw SwanException("Instagram is rate-limiting this network. Wait a few minutes and try again.")
            r.body?.string().orEmpty()
        }
        val lsd = Regex(""""LSD",\[],\{[^{}]*"token":"([^"]+)"""").find(html)?.groupValues?.get(1)
            ?: run {
                note("Start page: no LSD token (${html.length / 1024} KB)")
                throw SwanException(LOGIN_MSG, needsLogin = true)
            }
        val av = Regex(""""IG_USER_EIMU":"?(\d+)""").find(html)?.groupValues?.get(1)
        return (lsd to av).also { tokens = it; tokensAt = System.currentTimeMillis() }
    }

    // ------------------------------------------------------------------ stories

    private fun fetchStories(username: String, storyId: String?): FetchResult {
        if (!isLoggedIn) throw SwanException("Stories are only visible to logged-in accounts, so Swan needs your login to fetch them.", needsLogin = true)
        val user = accountGet("$BASE/api/v1/users/web_profile_info/?username=${URLEncoder.encode(username, "UTF-8")}")
            .optJSONObject("data")?.optJSONObject("user")
            ?: throw SwanException("@$username doesn't exist.")
        val id = user.optString("id").takeIf { it.all(Char::isDigit) && it.isNotEmpty() }
            ?: throw SwanException("@$username doesn't exist.")
        val json = accountGet("$BASE/api/v1/feed/reels_media/?reel_ids=$id")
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
        return FetchResult(LinkKind.STORY, username, "$count active stor${if (count == 1) "y" else "ies"}", items, verified = user.optBoolean("is_verified"))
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
        return FetchResult(realKind, owner, caption, items, verified = m.optJSONObject("user")?.optBoolean("is_verified") == true)
    }

    private data class Version(val url: String, val w: Int, val h: Int)

    private fun versions(arr: JSONArray?): List<Version> =
        if (arr == null) emptyList()
        else (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .mapNotNull { o -> o.optString("url").takeIf(::isCdnUrl)?.let { Version(it, o.optInt("width"), o.optInt("height")) } }

    private fun toItem(n: JSONObject, baseName: String): MediaItem? {
        val images = versions(n.optJSONObject("image_versions2")?.optJSONArray("candidates")).sortedBy { it.w }
        val videos = versions(n.optJSONArray("video_versions"))
        val bestImage = images.lastOrNull()
        // A ~640px thumbnail keeps the grid fast and light on data.
        val thumb = (images.firstOrNull { it.w >= 640 } ?: bestImage)?.url
        val bestVideo = videos.maxByOrNull { it.w.toLong() * it.h }
        val name = safeFileName(baseName)
        val duration = n.optDouble("video_duration", 0.0).takeIf { it > 0 }?.let { kotlin.math.round(it).toInt() }
        return when {
            bestVideo != null -> MediaItem(MediaKind.VIDEO, bestVideo.url, thumb ?: bestVideo.url, "$name.mp4", bestVideo.w, bestVideo.h, duration)
            bestImage != null -> MediaItem(MediaKind.IMAGE, bestImage.url, thumb ?: bestImage.url, "$name.jpg", bestImage.w, bestImage.h)
            else -> null
        }
    }

    /** Media must come from Instagram's own CDN over HTTPS; anything else in a response is ignored. */
    fun isCdnUrl(url: String): Boolean {
        val u = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        val host = u.host?.lowercase() ?: return false
        return u.scheme == "https" && (host.endsWith(".cdninstagram.com") || host.endsWith(".fbcdn.net"))
    }

    private fun safeFileName(s: String) = s.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100).ifBlank { "instagram" }

    // ------------------------------------------------------------------ http

    private fun Request.Builder.igHeaders(appId: String, csrf: String?): Request.Builder = apply {
        header("Accept", "*/*")
        header("Accept-Language", "en-US,en;q=0.9")
        header("X-IG-App-ID", appId)
        header("X-Requested-With", "XMLHttpRequest")
        header("X-ASBD-ID", "129477")
        header("Origin", BASE)
        header("Referer", "$BASE/")
        csrf?.let { header("X-CSRFToken", it) }
    }

    private fun accountGet(url: String): JSONObject {
        paceAccount()
        return execJson(account, Request.Builder().url(url).igHeaders(accountAppId, accountCookie("csrftoken")).build(), isAccount = true)
    }

    private fun execJson(client: OkHttpClient, req: Request, isAccount: Boolean): JSONObject = client.newCall(req).execute().use { r ->
        val body = r.body?.string().orEmpty()
        val text = body.trimStart().removePrefix("for (;;);")
        val json = if (text.startsWith("{")) runCatching { JSONObject(text) }.getOrNull() else null
        val msg = json?.optString("message").orEmpty()
        if (json == null || !r.isSuccessful) note("${req.url.encodedPath}: HTTP ${r.code}" + if (json == null) ", not JSON" else "")

        // Instagram pushing back: stop using the account for a while instead of retrying.
        val checkpoint = msg.contains("checkpoint", true) || msg.contains("challenge", true) ||
            json?.has("checkpoint_url") == true || msg.contains("feedback_required", true) || json?.optBoolean("spam") == true
        val slowDown = r.code == 429 || msg.contains("wait a few minutes", true) || msg.contains("please wait", true)
        if (checkpoint) {
            if (isAccount) startCooldown(COOLDOWN_CHECKPOINT_MS)
            throw SwanException(
                "Instagram wants to verify your account. Open the Instagram app and complete any check there. " +
                    "Swan will leave your account alone for an hour.",
                needsLogin = false,
            )
        }
        if (slowDown) {
            if (isAccount) startCooldown(COOLDOWN_RATE_LIMIT_MS)
            throw SwanException("Instagram is rate-limiting requests. Wait a few minutes and try again.")
        }
        when {
            r.code == 404 -> throw SwanException("Not found. It may be deleted, or from a private account you don't follow.")
            r.code == 401 || r.code == 403 -> throw loginError(isAccount)
            json == null -> throw if (r.isSuccessful) loginError(isAccount) else SwanException("Instagram returned an error (${r.code}). Try again.")
        }
        if (json!!.optString("status") == "fail" || json.optBoolean("require_login")) {
            if (json.optBoolean("require_login") || msg.contains("login", true)) throw loginError(isAccount)
            throw SwanException(msg.ifBlank { "Instagram refused the request." })
        }
        json
    }

    private fun loginError(isAccount: Boolean) = SwanException(
        if (isAccount) "Instagram didn't accept your login. It may have expired. Log in again." else LOGIN_MSG,
        needsLogin = true,
    )

    /** instagram.com/share/… links redirect to the real post; follow them without the account. */
    private fun resolveShareLink(url: String): String {
        val final = anon.newCall(Request.Builder().url(url).header("Accept", "text/html").build()).execute().use { it.request.url }
        if (!final.host.endsWith("instagram.com") || final.encodedPath.startsWith("/share/")) throw SwanException("Couldn't open that share link.")
        return final.toString()
    }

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
