package com.shankumar.swan

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.shankumar.swan.data.Instagram
import com.shankumar.swan.ui.HomeScreen
import com.shankumar.swan.ui.MainViewModel
import com.shankumar.swan.ui.SwanTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val login = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.refreshUser(retryAfterLogin = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CookieManager.getInstance() // load the WebView cookie store on the main thread first
        Instagram.init(this)

        SingletonImageLoader.setSafe { ctx ->
            ImageLoader.Builder(ctx)
                .components { add(OkHttpNetworkFetcherFactory(callFactory = { Instagram.cdn })) }
                .crossfade(260)
                .build()
        }

        setContent {
            SwanTheme {
                val state by vm.state.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    vm = vm,
                    onLogin = { login.launch(Intent(this, LoginActivity::class.java)) },
                    onPaste = ::readClipboard,
                )
            }
        }
        if (savedInstanceState == null) handleShare(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.take(2_000) ?: return
        vm.fetch(text)
    }

    private fun readClipboard(): String? {
        val cm = getSystemService(ClipboardManager::class.java) ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }
}
