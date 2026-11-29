package com.shankumar.swan

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebStorage
import androidx.compose.runtime.LaunchedEffect
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.shankumar.swan.data.Instagram
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.shankumar.swan.ui.SwanButton
import com.shankumar.swan.ui.ThinProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.ui.text.style.TextAlign
import com.shankumar.swan.ui.LocalPalette
import com.shankumar.swan.ui.SwanTheme
import com.shankumar.swan.ui.pressable

/**
 * Shows Instagram's real login page. Instagram handles the password, 2FA and any
 * checkpoint; once the session cookie appears we close and the API client uses it.
 */
class LoginActivity : ComponentActivity() {
    /** Mobile login page (default) or Instagram's desktop page, offered when the mobile one won't load. */
    private var desktop by mutableStateOf(false)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CookieManager.getInstance().setAcceptCookie(true)
        Instagram.init(this)

        setContent {
            SwanTheme {
                val p = LocalPalette.current
                var progress by remember { mutableStateOf(0f) }
                var loading by remember { mutableStateOf(true) }
                var webView by remember { mutableStateOf<WebView?>(null) }
                var error by remember { mutableStateOf<String?>(null) }
                var attempt by remember { mutableStateOf(0) }
                var lastUrl by remember { mutableStateOf("") }
                val consoleErrors = remember { mutableListOf<String>() }
                fun retry(useDesktop: Boolean = desktop) {
                    desktop = useDesktop
                    error = null
                    consoleErrors.clear()
                    webView?.apply {
                        settings.userAgentString = Instagram.loginUa(desktop)
                        clearCache(true)
                        loadUrl("${Instagram.BASE}/accounts/login/")
                    }
                    attempt++
                }
                // Never spin forever: if the page hasn't finished after 25 s, say so with what we know.
                LaunchedEffect(attempt) {
                    kotlinx.coroutines.delay(25_000)
                    if (loading && error == null && !isFinishing) {
                        error = "The login page stopped loading at ${(progress * 100).toInt()}%."
                    }
                }
                val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

                BackHandler { if (webView?.canGoBack() == true) webView?.goBack() else finish() }

                Box(Modifier.fillMaxSize().background(p.bg)) {
                    Column(Modifier.fillMaxSize().padding(top = top + 10.dp, bottom = bottom + 12.dp)) {
                        Row(Modifier.padding(horizontal = 18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp).pressable { finish() }.background(p.surface, CircleShape).border(1.dp, p.hairline, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = p.ink, modifier = Modifier.size(20.dp)) }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Log in to Instagram", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, null, tint = p.ok, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Swan never sees your password", color = p.inkDim, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                            Box(
                                Modifier.size(42.dp).pressable { retry() }.background(p.surface2, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Refresh, "Reload", tint = p.ink, modifier = Modifier.size(20.dp)) }
                        }
                        Spacer(Modifier.height(14.dp))
                        AnimatedVisibility(loading, enter = fadeIn(), exit = fadeOut()) {
                            ThinProgress(progress, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                        }
                        Box(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxSize()
                                .clip(RoundedCornerShape(22.dp)).background(p.surface, RoundedCornerShape(22.dp))
                                .border(1.dp, p.hairline, RoundedCornerShape(22.dp)),
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().padding(1.dp).clip(RoundedCornerShape(21.dp)),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        // A broken cached copy of Instagram's page (its offline "service worker" cache)
                                        // can freeze it part-way. Nobody is logged in yet, so start from a clean slate.
                                        if (!Instagram.isLoggedIn) {
                                            WebStorage.getInstance().deleteAllData()
                                            clearCache(true)
                                        }
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.userAgentString = Instagram.loginUa(desktop)
                                        // Nothing local is reachable from this page.
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.setGeolocationEnabled(false)
                                        settings.saveFormData = false
                                        // Don't add "X-Requested-With: com.shankumar.swan" to Instagram's requests:
                                        // the login should look like a normal mobile browser.
                                        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                                            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
                                        }
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                        webChromeClient = object : android.webkit.WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress / 100f }
                                            override fun onConsoleMessage(m: android.webkit.ConsoleMessage?): Boolean {
                                                if (m?.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                                                    consoleErrors.add(m.message().take(140))
                                                    while (consoleErrors.size > 3) consoleErrors.removeAt(0)
                                                }
                                                return true
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                loading = true
                                                lastUrl = url.orEmpty()
                                            }
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                loading = false
                                                CookieManager.getInstance().flush()
                                                if (Instagram.isLoggedIn && url?.contains("/accounts/login") == false) { done(); return }
                                                // If the page rendered nothing after a few seconds, say so instead of showing white.
                                                view?.postDelayed({
                                                    if (isFinishing || error != null) return@postDelayed
                                                    view.evaluateJavascript("(document.body && document.body.innerText || '').trim().length") { len ->
                                                        if ((len?.trim('"')?.toIntOrNull() ?: 0) == 0 && !Instagram.isLoggedIn) {
                                                            error = "Instagram's login page came back empty. Check your connection and tap Retry."
                                                        }
                                                    }
                                                }, 5_000)
                                            }
                                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, err: WebResourceError?) {
                                                if (request?.isForMainFrame == true) {
                                                    error = "Couldn't load Instagram (${err?.description ?: "network error"}). Check your connection and tap Retry."
                                                }
                                            }
                                            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, resp: WebResourceResponse?) {
                                                if (request?.isForMainFrame == true && (resp?.statusCode ?: 0) >= 400) {
                                                    error = if (resp?.statusCode == 429) "Instagram is rate-limiting this network. Wait a few minutes and tap Retry."
                                                            else "Instagram returned an error (${resp?.statusCode}). Tap Retry."
                                                }
                                            }
                                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                                // Only top-level navigations are checked; the page's own frames (scripts,
                                                // security checks) must load normally.
                                                if (request?.isForMainFrame == false) return false
                                                // Only Instagram and Meta's own login pages load here, over HTTPS.
                                                // Anything else (help links, app deep links) opens outside, or not at all.
                                                val url = request?.url ?: return true
                                                if (url.scheme == "https" && isTrustedHost(url.host)) return false
                                                if (url.scheme == "https" || url.scheme == "http") {
                                                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, url)) }
                                                }
                                                return true
                                            }
                                        }
                                        loadUrl("${Instagram.BASE}/accounts/login/")
                                        webView = this
                                    }
                                },
                            )
                            // Shown instead of a blank white page when loading fails.
                            error?.let { msg ->
                                Column(
                                    Modifier.fillMaxSize().background(p.surface).padding(28.dp),
                                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.size(52.dp).background(p.surface2, CircleShape), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.WifiOff, null, tint = p.inkDim, modifier = Modifier.size(24.dp))
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text("Login page didn't load", color = p.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(6.dp))
                                    Text(msg, color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
                                    Spacer(Modifier.height(18.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        SwanButton("Retry", icon = Icons.Rounded.Refresh, height = 46.dp, onClick = { retry() })
                                        SwanButton(
                                            if (desktop) "Try mobile page" else "Try desktop page",
                                            style = com.shankumar.swan.ui.BtnStyle.Secondary, height = 46.dp,
                                            onClick = { retry(useDesktop = !desktop) },
                                        )
                                    }
                                    // What we know, for troubleshooting.
                                    val details = listOfNotNull(
                                        "Page: ${if (desktop) "desktop" else "mobile"}",
                                        lastUrl.takeIf { it.isNotEmpty() }?.let { "Last URL: " + it.substringBefore("?").removePrefix("https://") },
                                        "Progress: ${(progress * 100).toInt()}%",
                                    ) + consoleErrors.map { "Page error: $it" }
                                    Spacer(Modifier.height(16.dp))
                                    Text(details.joinToString("\n"), color = p.inkFaint, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun isTrustedHost(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return listOf("instagram.com", "facebook.com", "fb.com", "meta.com", "accountscenter.instagram.com")
            .any { h == it || h.endsWith(".$it") }
    }

    private fun done() {
        if (isFinishing) return
        Instagram.desktopLogin = desktop
        setResult(RESULT_OK)
        finish()
    }
}
