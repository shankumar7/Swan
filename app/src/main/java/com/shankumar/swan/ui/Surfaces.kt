package com.shankumar.swan.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.shankumar.swan.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/* ============================================================================
 *  CLAY: soft, puffy, solid surfaces. An outer soft shadow lifts them off the
 *  page, a light inner glow on the top-left and a dark inner shade on the
 *  bottom-right make them look inflated.
 * ========================================================================== */

private fun Modifier.clayLayer(shape: Shape, fill: Brush, p: SwanPalette, depth: Dp): Modifier = this
    .dropShadow(shape, Shadow(radius = depth * 1.5f, color = p.clayShadow, offset = DpOffset(0.dp, depth * 0.55f)))
    .background(fill, shape)
    .innerShadow(shape, Shadow(radius = depth * 0.7f, color = p.clayHighlight, offset = DpOffset(depth * 0.22f, depth * 0.30f)))
    .innerShadow(shape, Shadow(radius = depth * 0.9f, color = p.clayInset, offset = DpOffset(-depth * 0.22f, -depth * 0.34f)))

/** "Pressed-in" clay, for text fields and progress tracks. */
fun Modifier.clayInset(shape: Shape, p: SwanPalette, depth: Dp = 8.dp): Modifier = this
    .background(p.field, shape)
    .innerShadow(shape, Shadow(radius = depth, color = p.clayInset, offset = DpOffset(depth * 0.35f, depth * 0.45f)))
    .innerShadow(shape, Shadow(radius = depth, color = p.clayHighlight.copy(alpha = p.clayHighlight.alpha * 0.8f), offset = DpOffset(-depth * 0.3f, -depth * 0.4f)))

@Composable
fun ClaySurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    fill: Brush? = null,
    depth: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalPalette.current
    Box(modifier, propagateMinConstraints = true) {
        // The clay body is drawn as its own layer so its shading always sits under the content.
        Box(Modifier.matchParentSize().clayLayer(shape, fill ?: SolidColor(p.clay), p, depth))
        // A soft glossy sheen across the top, like light catching inflated clay.
        Box(Modifier.matchParentSize().clip(shape).drawBehind {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (p.dark) 0.07f else 0.32f),
                    0.5f to Color.White.copy(alpha = 0f),
                ),
                size = size.copy(height = size.height * 0.6f),
            )
        })
        Box(Modifier.clip(shape), content = content)
    }
}

/** Bouncy squish on press: the clay "gives" under the finger and springs back. */
@Composable
fun Modifier.squishClickable(enabled: Boolean = true, haptic: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = if (pressed) Spring.StiffnessHigh else 420f),
        label = "squish",
    )
    val hf = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            if (haptic) hf.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/* ============================================================================
 *  GLASS: frosted, translucent panels that blur the colourful backdrop
 *  behind them, with a bright top edge catching the light.
 * ========================================================================== */

@Composable
fun GlassPanel(
    haze: HazeState,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(32.dp),
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalPalette.current
    val style = remember(p, tint) {
        HazeStyle(
            backgroundColor = p.bgTop,
            tints = listOf(HazeTint(tint ?: p.glassTint)),
            blurRadius = 26.dp,
            noiseFactor = 0.04f,
            fallbackTint = HazeTint((tint ?: p.glassTint).copy(alpha = if (p.dark) 0.35f else 0.75f)),
        )
    }
    Box(
        modifier
            .clip(shape)
            .hazeEffect(state = haze, style = style)
            .border(1.2.dp, Brush.verticalGradient(listOf(p.glassBorderTop, p.glassBorderBottom)), shape),
        content = content,
    )
}

/* ============================================================================
 *  BACKDROP: big soft colour blobs drifting slowly. Drawn with radial
 *  gradients (no blur pass), and the animation only invalidates the draw
 *  phase, so it stays cheap and smooth.
 * ========================================================================== */

@Composable
fun AnimatedBackdrop(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val logo = ImageBitmap.imageResource(R.drawable.logo_mark)
    val tint = remember(p) { ColorFilter.tint(p.watermark) }
    val transition = rememberInfiniteTransition(label = "backdrop")
    // The logo's pinwheel turns once every 90 s behind everything.
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "spin")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(30_000, easing = LinearEasing)),
        label = "phase",
    )
    // (centre x, centre y, drift x, drift y, radius, speed) as fractions of the screen
    val blobs = remember {
        listOf(
            floatArrayOf(0.15f, 0.10f, 0.18f, 0.08f, 0.75f, 1f),
            floatArrayOf(0.90f, 0.45f, 0.12f, 0.14f, 0.70f, 2f),
            floatArrayOf(0.30f, 0.80f, 0.16f, 0.10f, 0.65f, 1f),
            floatArrayOf(0.80f, 0.95f, 0.10f, 0.12f, 0.55f, 2f),
        )
    }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
        val s = min(size.width, size.height)
        blobs.forEachIndexed { i, b ->
            val a = phase * b[5] + i * 1.7f
            val c = Offset(
                size.width * (b[0] + b[2] * sin(a)),
                size.height * (b[1] + b[3] * cos(a * 0.8f)),
            )
            val r = s * b[4] * (1f + 0.06f * sin(a * 1.3f))
            val color = p.blobs[i % p.blobs.size]
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = p.blobAlpha),
                    0.45f to color.copy(alpha = p.blobAlpha * 0.45f),
                    1f to color.copy(alpha = 0f),
                    center = c, radius = r,
                ),
                radius = r, center = c,
            )
        }
        val d = s * 1.15f
        val pivot = Offset(size.width * 0.82f, size.height * 0.30f)
        rotate(spin, pivot) {
            drawImage(
                logo,
                dstOffset = IntOffset((pivot.x - d / 2).toInt(), (pivot.y - d / 2).toInt()),
                dstSize = IntSize(d.toInt(), d.toInt()),
                colorFilter = tint,
            )
        }
    }
}
