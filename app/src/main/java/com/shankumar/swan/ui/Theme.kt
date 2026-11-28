package com.shankumar.swan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shankumar.swan.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** The logo's own colours: charcoal #1F2124 and white, with cool silvers and graphites between them. */
val Charcoal = Color(0xFF1F2124)

@Immutable
data class SwanPalette(
    val dark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val blobs: List<Color>,
    val blobAlpha: Float,
    val watermark: Color,
    val ink: Color,
    val inkDim: Color,
    val inkFaint: Color,
    // glass
    val glassTint: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    // clay
    val clay: Color,
    val clayDeep: Color,
    val clayShadow: Color,
    val clayHighlight: Color,
    val clayInset: Color,
    val field: Color,
    // primary action: a graphite clay in light mode, a white/silver clay in dark mode
    val accentA: Color,
    val accentB: Color,
    val onAccent: Color,
    val textFrom: Color,
    val textTo: Color,
    val danger: Color,
    val ok: Color,
) {
    val accent: Brush get() = Brush.linearGradient(listOf(accentA, accentB))
    val accentText: Brush get() = Brush.linearGradient(listOf(textFrom, textTo))
    val ring: Brush get() = Brush.sweepGradient(listOf(textFrom, textTo, textFrom))
}

val LightPalette = SwanPalette(
    dark = false,
    bgTop = Color(0xFFF5F5F3),
    bgBottom = Color(0xFFE8E9EC),
    blobs = listOf(Color(0xFFC3C8CF), Color(0xFFFFFFFF), Color(0xFFA9AEB6), Color(0xFFDCD9D2)),
    blobAlpha = 0.85f,
    watermark = Charcoal.copy(alpha = 0.06f),
    ink = Charcoal,
    inkDim = Color(0xFF5B5F66),
    inkFaint = Color(0xFF979BA2),
    glassTint = Color.White.copy(alpha = 0.42f),
    glassBorderTop = Color.White.copy(alpha = 0.95f),
    glassBorderBottom = Color.White.copy(alpha = 0.25f),
    clay = Color(0xFFFBFBFA),
    clayDeep = Color(0xFFE4E5E8),
    clayShadow = Charcoal.copy(alpha = 0.20f),
    clayHighlight = Color.White.copy(alpha = 0.95f),
    clayInset = Charcoal.copy(alpha = 0.13f),
    field = Color(0xFFECEDEF),
    accentA = Color(0xFF41454C),
    accentB = Charcoal,
    onAccent = Color.White,
    textFrom = Color(0xFF8C919A),
    textTo = Charcoal,
    danger = Color(0xFFC2413B),
    ok = Color(0xFF2E9E6B),
)

val DarkPalette = SwanPalette(
    dark = true,
    bgTop = Charcoal,
    bgBottom = Color(0xFF131416),
    blobs = listOf(Color(0xFF4A4E56), Color(0xFF6E737C), Color(0xFF34373D), Color(0xFF5A5F68)),
    blobAlpha = 0.55f,
    watermark = Color.White.copy(alpha = 0.05f),
    ink = Color(0xFFF5F5F3),
    inkDim = Color(0xFFB3B7BD),
    inkFaint = Color(0xFF7B8087),
    glassTint = Color.White.copy(alpha = 0.06f),
    glassBorderTop = Color.White.copy(alpha = 0.28f),
    glassBorderBottom = Color.White.copy(alpha = 0.04f),
    clay = Color(0xFF2B2D31),
    clayDeep = Color(0xFF232528),
    clayShadow = Color.Black.copy(alpha = 0.60f),
    clayHighlight = Color.White.copy(alpha = 0.13f),
    clayInset = Color.Black.copy(alpha = 0.55f),
    field = Color(0xFF18191C),
    accentA = Color.White,
    accentB = Color(0xFFC4C8CE),
    onAccent = Charcoal,
    textFrom = Color.White,
    textTo = Color(0xFF8E939B),
    danger = Color(0xFFFF8A80),
    ok = Color(0xFF6FE3A8),
)

/** Plus Jakarta Sans: soft, rounded geometric type that suits the clay look. */
val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun SwanTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    val scheme = if (p.dark) darkColorScheme(primary = p.accentA, surface = p.clay, onSurface = p.ink)
                 else lightColorScheme(primary = p.accentA, surface = p.clay, onSurface = p.ink)
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme) {
            ProvideTextStyle(TextStyle(fontFamily = Jakarta, color = p.ink), content = content)
        }
    }
}
