package com.shankumar.swan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.shankumar.swan.R

/** The logo's charcoal. */
val Charcoal = Color(0xFF1F2124)

/**
 * A calm, minimal palette built from the logo: charcoal and white, a few quiet greys,
 * hairline borders, and a single strong accent (charcoal in light mode, white in dark).
 */
@Immutable
data class SwanPalette(
    val dark: Boolean,
    val bg: Color,          // screen
    val surface: Color,     // cards
    val surface2: Color,    // inputs, tracks, placeholders
    val hairline: Color,    // 1px borders and dividers
    val ink: Color,
    val inkDim: Color,
    val inkFaint: Color,
    val accent: Color,      // primary buttons, focus, progress
    val onAccent: Color,
    val shadow: Color,
    val ok: Color,
    val danger: Color,
    val dangerSoft: Color,
)

val LightPalette = SwanPalette(
    dark = false,
    bg = Color(0xFFF6F6F5),
    surface = Color.White,
    surface2 = Color(0xFFF1F1F0),
    hairline = Color(0xFFE6E6E4),
    ink = Charcoal,
    inkDim = Color(0xFF6B6E74),
    inkFaint = Color(0xFFA2A5AA),
    accent = Charcoal,
    onAccent = Color.White,
    shadow = Charcoal.copy(alpha = 0.06f),
    ok = Color(0xFF1E9E63),
    danger = Color(0xFFD0453E),
    dangerSoft = Color(0xFFFCEDEC),
)

val DarkPalette = SwanPalette(
    dark = true,
    bg = Color(0xFF121315),
    surface = Color(0xFF1A1B1E),
    surface2 = Color(0xFF232428),
    hairline = Color(0xFF2C2E32),
    ink = Color(0xFFF4F4F2),
    inkDim = Color(0xFFA3A6AC),
    inkFaint = Color(0xFF6C6F75),
    accent = Color(0xFFF4F4F2),
    onAccent = Charcoal,
    shadow = Color.Black.copy(alpha = 0.35f),
    ok = Color(0xFF4CD38F),
    danger = Color(0xFFFF7B72),
    dangerSoft = Color(0xFF2A1A1A),
)

/** Plus Jakarta Sans: clean, slightly rounded geometric type. */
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
    val scheme = if (p.dark) darkColorScheme(primary = p.accent, surface = p.surface, onSurface = p.ink, background = p.bg)
                 else lightColorScheme(primary = p.accent, surface = p.surface, onSurface = p.ink, background = p.bg)
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme) {
            ProvideTextStyle(TextStyle(fontFamily = Jakarta, color = p.ink), content = content)
        }
    }
}
