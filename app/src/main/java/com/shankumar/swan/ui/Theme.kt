package com.shankumar.swan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class SwanPalette(
    val dark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val blobs: List<Color>,
    val blobAlpha: Float,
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
    // accents
    val accentA: Color,
    val accentB: Color,
    val accentC: Color,
    val danger: Color,
    val ok: Color,
) {
    val accent: Brush get() = Brush.linearGradient(listOf(accentA, accentB))
    val accentText: Brush get() = Brush.linearGradient(listOf(accentC, accentA, accentB))
}

val LightPalette = SwanPalette(
    dark = false,
    bgTop = Color(0xFFF3EEFF),
    bgBottom = Color(0xFFFFEDF5),
    blobs = listOf(Color(0xFFFF9CC7), Color(0xFFA99BFF), Color(0xFFFFCB9A), Color(0xFF8EE6D3)),
    blobAlpha = 0.75f,
    ink = Color(0xFF2A2142),
    inkDim = Color(0xFF6B6388),
    inkFaint = Color(0xFF9C95B5),
    glassTint = Color.White.copy(alpha = 0.40f),
    glassBorderTop = Color.White.copy(alpha = 0.95f),
    glassBorderBottom = Color.White.copy(alpha = 0.20f),
    clay = Color(0xFFFCFAFF),
    clayDeep = Color(0xFFEDE7FB),
    clayShadow = Color(0xFF6B4FB8).copy(alpha = 0.22f),
    clayHighlight = Color.White.copy(alpha = 0.95f),
    clayInset = Color(0xFF5A3FA0).copy(alpha = 0.16f),
    field = Color(0xFFF1ECFB),
    accentA = Color(0xFFFF6FAE),
    accentB = Color(0xFF8F7BFF),
    accentC = Color(0xFFFFA86B),
    danger = Color(0xFFE5486A),
    ok = Color(0xFF1FAE7A),
)

val DarkPalette = SwanPalette(
    dark = true,
    bgTop = Color(0xFF1B1438),
    bgBottom = Color(0xFF110C24),
    blobs = listOf(Color(0xFFFF4F9A), Color(0xFF7C5CFF), Color(0xFFFF9A4F), Color(0xFF2EC4A6)),
    blobAlpha = 0.50f,
    ink = Color(0xFFF5F1FF),
    inkDim = Color(0xFFB9B1D6),
    inkFaint = Color(0xFF7F77A0),
    glassTint = Color.White.copy(alpha = 0.07f),
    glassBorderTop = Color.White.copy(alpha = 0.30f),
    glassBorderBottom = Color.White.copy(alpha = 0.04f),
    clay = Color(0xFF2E2655),
    clayDeep = Color(0xFF241D47),
    clayShadow = Color.Black.copy(alpha = 0.55f),
    clayHighlight = Color.White.copy(alpha = 0.16f),
    clayInset = Color.Black.copy(alpha = 0.50f),
    field = Color(0xFF1F1840),
    accentA = Color(0xFFFF5FA2),
    accentB = Color(0xFF8B6BFF),
    accentC = Color(0xFFFFA25C),
    danger = Color(0xFFFF7A8A),
    ok = Color(0xFF5CF2B4),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

@Composable
fun SwanTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    val scheme = if (p.dark) darkColorScheme(primary = p.accentA, surface = p.clay, onSurface = p.ink)
                 else lightColorScheme(primary = p.accentA, surface = p.clay, onSurface = p.ink)
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
