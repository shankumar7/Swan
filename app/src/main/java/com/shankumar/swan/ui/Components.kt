package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/* ============================================================================
 *  Motion
 * ========================================================================== */

/** A light press: the element dips slightly and springs back. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, haptic: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = if (pressed) Spring.StiffnessHigh else 600f),
        label = "press",
    )
    val hf = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled) {
            if (haptic) hf.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Fades in and rises a few dp, staggered by [index]. Used for content as it appears. */
@Composable
fun Modifier.rise(index: Int = 0): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(35L * index.coerceAtMost(10))
        anim.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 220f))
    }
    val dist = with(LocalDensity.current) { 14.dp.toPx() }
    return graphicsLayer {
        alpha = anim.value.coerceIn(0f, 1f)
        translationY = (1f - anim.value) * dist
    }
}

/* ============================================================================
 *  Surfaces
 * ========================================================================== */

val CardShape = RoundedCornerShape(22.dp)

/** A solid card: surface colour, a hairline border and a barely-there shadow. */
@Composable
fun SwanCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    border: Color? = null,
    fill: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    Column(
        modifier
            .dropShadow(CardShape, Shadow(radius = 24.dp, color = p.shadow, offset = DpOffset(0.dp, 6.dp)))
            .background(fill ?: p.surface, CardShape)
            .then(if (border != null) Modifier.border(1.dp, border, CardShape) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalPalette.current.hairline))
}

/* ============================================================================
 *  Buttons
 * ========================================================================== */

enum class BtnStyle { Primary, Secondary, Ghost }

@Composable
fun SwanButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: BtnStyle = BtnStyle.Primary,
    loading: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val fg = when (style) { BtnStyle.Primary -> p.onAccent; BtnStyle.Secondary -> p.ink; BtnStyle.Ghost -> p.inkDim }
    val alpha by animateFloatAsState(if (enabled || loading) 1f else 0.45f, tween(200), label = "btnAlpha")
    var m = modifier.height(height).graphicsLayer { this.alpha = alpha }
        .pressable(enabled = enabled && !loading, onClick = onClick)
    m = when (style) {
        BtnStyle.Primary -> m.background(p.accent, shape)
        BtnStyle.Secondary -> m.background(p.surface2, shape)
        BtnStyle.Ghost -> m.clip(shape)
    }
    Box(m.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = loading,
            transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut(tween(100)) + scaleOut(targetScale = 0.8f)) },
            label = "btn",
        ) { isLoading ->
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.2.dp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (icon != null) {
                        Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Small round icon button, e.g. the per-item save action. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    size: Dp = 40.dp,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val base = modifier.size(size).pressable(onClick = onClick)
    Box(
        if (filled) base.background(p.accent, CircleShape) else base.background(p.surface2, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, tint = if (filled) p.onAccent else p.ink, modifier = Modifier.size(size * 0.48f)) }
}

/* ============================================================================
 *  Inputs & progress
 * ========================================================================== */

@Composable
fun LinkField(
    value: String,
    onValueChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val borderColor by animateColorAsState(if (focused) p.accent else Color.Transparent, tween(180), label = "fieldBorder")
    Row(
        modifier.fillMaxWidth().height(52.dp)
            .background(p.surface2, shape)
            .border(1.5.dp, borderColor, shape)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Link, null, tint = if (focused) p.ink else p.inkFaint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("Paste a link or @username", color = p.inkFaint, fontSize = 15.sp, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                interactionSource = source,
                textStyle = TextStyle(color = p.ink, fontSize = 15.sp, fontFamily = Jakarta, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).pressable(haptic = false) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Clear", tint = p.inkFaint, modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
fun ThinProgress(progress: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = 120f), label = "progress")
    Box(modifier.height(6.dp).fillMaxWidth().clip(CircleShape).background(p.surface3)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(animated.coerceAtLeast(0.03f)).clip(CircleShape).background(p.accent))
    }
}

/** A circular progress ring that fills smoothly. */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, size: Dp = 40.dp, stroke: Dp = 3.dp) {
    val p = LocalPalette.current
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = 120f), label = "ring")
    Canvas(modifier.size(size)) {
        val w = stroke.toPx()
        val inset = w / 2
        val arcSize = Size(this.size.width - w, this.size.height - w)
        drawArc(p.surface3, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
        drawArc(p.accent, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = p.inkDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, color = p.inkFaint, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(CircleShape).pressable(haptic = false, onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp))
        }
    }
}

/** A soft light band sweeping across placeholders while content loads. */
@Composable
fun Modifier.shimmer(): Modifier {
    val p = LocalPalette.current
    val x by androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -1f, targetValue = 2f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(tween(1600, easing = androidx.compose.animation.core.LinearEasing)),
        label = "x",
    )
    val band = if (p.dark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.7f)
    return this.drawWithContent {
        drawContent()
        val w = size.width
        drawRect(
            androidx.compose.ui.graphics.Brush.linearGradient(
                0f to Color.Transparent, 0.5f to band, 1f to Color.Transparent,
                start = Offset(w * x - w * 0.6f, 0f), end = Offset(w * x, size.height * 0.4f),
            )
        )
    }
}

/** Small rounded label: "Post · 4 items", "1 of 4", count badges. */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, color: Color? = null, textColor: Color? = null) {
    val p = LocalPalette.current
    Text(
        text, color = textColor ?: p.inkDim, fontSize = 11.sp, fontWeight = FontWeight.Medium,
        modifier = modifier.background(color ?: p.surface2, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
