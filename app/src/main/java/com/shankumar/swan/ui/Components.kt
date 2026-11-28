package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ClayButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    loading: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    onClick: () -> Unit,
) {
    val p = LocalPalette.current
    val fill: Brush = if (primary) p.accent else SolidColor(p.clay)
    val fg = if (primary) p.onAccent else p.ink
    ClaySurface(
        modifier = modifier.height(height).squishClickable(enabled = enabled && !loading, onClick = onClick),
        shape = RoundedCornerShape(height / 2.6f),
        fill = fill,
        depth = if (primary) 14.dp else 11.dp,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = loading,
                transitionSpec = { (fadeIn(tween(180)) + scaleIn(initialScale = 0.7f)) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.7f)) },
                label = "btn",
            ) { isLoading ->
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = fg, strokeWidth = 2.6.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (icon != null) {
                            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun ClayChip(label: String, selected: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val scale by animateFloatAsState(if (selected) 1.06f else 1f, spring(dampingRatio = 0.4f, stiffness = 380f), label = "chipScale")
    val depth by animateDpAsState(if (selected) 10.dp else 6.dp, spring(stiffness = 300f), label = "chipDepth")
    val textColor by animateColorAsState(if (selected) p.onAccent else p.inkDim, tween(220), label = "chipText")
    val selAlpha by animateFloatAsState(if (selected) 1f else 0f, tween(260), label = "chipFill")
    ClaySurface(
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = CircleShape,
        depth = depth,
    ) {
        Box(Modifier.graphicsLayer { alpha = selAlpha }.background(p.accent, CircleShape).padding(horizontal = 16.dp, vertical = 9.dp)) {
            Text(label, color = Color.Transparent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            label, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
fun LinkField(
    value: String,
    onValueChange: (String) -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.fillMaxWidth().height(58.dp).clayInset(shape, p).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Link, null, tint = p.inkFaint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text("Paste a link or @username", color = p.inkFaint, fontSize = 15.sp, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = p.ink, fontSize = 15.sp, fontFamily = Jakarta, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(p.accentA),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).squishClickable(haptic = false) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Clear", tint = p.inkFaint, modifier = Modifier.size(18.dp)) }
        }
    }
}

/** A thin pressed-in track with a glossy clay bar that glides to the new value. */
@Composable
fun ClayProgress(progress: Float, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = 120f), label = "progress")
    Box(modifier.height(10.dp).fillMaxWidth().clayInset(CircleShape, p, 4.dp)) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(animated.coerceAtLeast(0.06f))
                .clip(CircleShape).background(p.accent)
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Text(
        text.uppercase(), color = p.inkFaint, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
