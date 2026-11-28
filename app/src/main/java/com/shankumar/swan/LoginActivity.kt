package com.shankumar.swan

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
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
import com.shankumar.swan.ui.AnimatedBackdrop
import com.shankumar.swan.ui.ClayProgress
import com.shankumar.swan.ui.ClaySurface
import com.shankumar.swan.ui.LocalPalette
import com.shankumar.swan.ui.SwanTheme
import com.shankumar.swan.ui.squishClickable

/**
 * Shows Instagram's real login page. Instagram handles the password, 2FA and any
 * checkpoint; once the session cookie appears we close and the API client uses it.
 */
class LoginActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CookieManager.getInstance().setAcceptCookie(true)

        setContent {
            SwanTheme {
                val p = LocalPalette.current
                var progress by remember { mutableStateOf(0f) }
                var loading by remember { mutableStateOf(true) }
                var webView by remember { mutableStateOf<WebView?>(null) }
                val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

                BackHandler { if (webView?.canGoBack() == true) webView?.goBack() else finish() }

                Box(Modifier.fillMaxSize()) {
                    AnimatedBackdrop(Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(top = top + 10.dp, bottom = bottom + 12.dp)) {
                        Row(Modifier.padding(horizontal = 18.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ClaySurface(Modifier.squishClickable { finish() }, shape = CircleShape, depth = 10.dp) {
                                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = p.ink)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Log in to Instagram", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, null, tint = p.ok, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("instagram.com · Swan never sees your password", color = p.inkDim, fontSize = 12.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        AnimatedVisibility(loading, enter = fadeIn(), exit = fadeOut()) {
                            ClayProgress(progress, Modifier.padding(horizontal = 28.dp, vertical = 4.dp))
                        }
                        ClaySurface(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxSize(),
                            shape = RoundedCornerShape(30.dp), depth = 16.dp,
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(25.dp)),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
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
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { loading = true }
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                loading = false
                                                CookieManager.getInstance().flush()
                                                if (Instagram.isLoggedIn && url?.contains("/accounts/login") == false) done()
                                            }
                                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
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
        setResult(RESULT_OK)
        finish()
    }
}
