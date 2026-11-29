package com.shankumar.swan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.shankumar.swan.data.FetchResult
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind
import com.shankumar.swan.ui.HomeScreen
import com.shankumar.swan.ui.MainViewModel
import com.shankumar.swan.ui.SaveState
import com.shankumar.swan.ui.SwanTheme
import com.shankumar.swan.ui.UiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** Renders key screens to PNGs in /screenshots so the design can be reviewed without a device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h880dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val colors = listOf(0xFFFF8FB8 to 0xFF8EC5FF, 0xFFB39DFF to 0xFFFFC1E3, 0xFFFFD08A to 0xFFFF8A80, 0xFF7FE0C8 to 0xFF9C8CFF)

    @Before
    fun fakeImages() {
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext())
                .components {
                    add(Interceptor { chain ->
                        val i = (chain.request.data.toString().lastOrNull()?.digitToIntOrNull() ?: 0) % colors.size
                        SuccessResult(gradient(colors[i]).asImage(), chain.request, DataSource.MEMORY) as ImageResult
                    })
                }.build()
        )
    }

    private fun gradient(c: Pair<Long, Long>): Bitmap {
        val b = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, 400f, 500f, c.first.toInt(), c.second.toInt(), Shader.TileMode.CLAMP) }
        Canvas(b).drawRect(0f, 0f, 400f, 500f, paint)
        return b
    }

    private val result = FetchResult(
        LinkKind.POST, "travel.diaries", "Golden hour in the hills. Swipe for the full set ✨",
        List(4) { i ->
            MediaItem(if (i == 1) MediaKind.VIDEO else MediaKind.IMAGE, "https://x/$i", "https://x/$i", "f$i.jpg", 1080, if (i == 1) 1920 else 1350,
                durationSec = if (i == 1) 18 else null)
        },
        verified = true,
    )

    private fun shoot(name: String, dark: Boolean, state: UiState) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val vm = MainViewModel(ApplicationProvider.getApplicationContext())
        rule.setContent { SwanTheme { HomeScreen(state = state, vm = vm, onLogin = {}, onPaste = { null }) } }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        val window = rule.activity.window
        val view = window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        var copied = -1
        PixelCopy.request(window, bmp, { copied = it }, Handler(Looper.getMainLooper()))
        shadowOf(Looper.getMainLooper()).idle()
        check(copied == PixelCopy.SUCCESS) { "PixelCopy failed: $copied" }
        val dir = File(System.getProperty("swan.screens") ?: "screenshots").apply { mkdirs() }
        File(dir, "$name${if (dark) "_dark" else ""}.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val home = UiState(
        recents = run {
            val now = System.currentTimeMillis()
            listOf(
                com.shankumar.swan.data.RecentItem("https://www.instagram.com/reel/C9xYz12AbC/", LinkKind.REEL, "kyoto.walks", 1, now - 2 * 60_000),
                com.shankumar.swan.data.RecentItem("https://www.instagram.com/p/DA1bc2/", LinkKind.POST, "studio.minimal", 6, now - 48 * 60_000),
                com.shankumar.swan.data.RecentItem("https://www.instagram.com/stories/natgeo/", LinkKind.STORY, "natgeo", 3, now - 3 * 3_600_000),
            )
        },
        user = "shan.k",
    )
    private val loaded = UiState(
        input = "https://www.instagram.com/p/DA1bc2/", result = result, user = "shan.k",
        saves = mapOf(0 to SaveState.Done, 1 to SaveState.Running(0.62f)),
    )
    private val error = UiState(
        input = "@natgeo",
        error = "Instagram didn't show this post to a logged-out visitor.", needsLogin = true,
        errorDetails = listOf("Web query: no media (data: null)", "Embed page: no media data in page (42 KB)"),
    )

    private val update = UiState(
        user = "shan.k",
        update = com.shankumar.swan.ui.UpdateState.Available(
            com.shankumar.swan.data.UpdateInfo(
                "2.3.0", "### Added\n- Faster story loading\n- Swipe between items in preview\n- Bug fixes", "https://x/a.apk", "Swan-v2.3.0.apk", 4_400_000,
            )
        ),
    )

    @Test fun updateLight() = shoot("update", false, update)
    @Test fun updateDark() = shoot("update", true, update)
    @Test fun homeLight() = shoot("home", false, home)
    @Test fun homeDark() = shoot("home", true, home)
    @Test fun resultsLight() = shoot("results", false, loaded)
    @Test fun resultsDark() = shoot("results", true, loaded)
    @Test fun errorLight() = shoot("error", false, error)
    @Test fun loadingLight() = shoot("loading", false, UiState(input = "https://www.instagram.com/reel/abc/", loading = true))
}
