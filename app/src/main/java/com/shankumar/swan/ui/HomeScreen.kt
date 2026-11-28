package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.shankumar.swan.R
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: UiState,
    vm: MainViewModel,
    onLogin: () -> Unit,
    onPaste: () -> String?,
) {
    val p = LocalPalette.current
    val haze = rememberHazeState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var accountOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    val showBanner = state.update.info != null && !state.updateBannerHidden

    Box(Modifier.fillMaxSize()) {
        AnimatedBackdrop(Modifier.fillMaxSize().hazeSource(haze))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(158.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = top + 14.dp, bottom = bottom + 96.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            full("top") {
                TopBar(
                    user = state.user,
                    updateReady = state.update.info != null,
                    onAccount = { if (state.user == null) onLogin() else accountOpen = true },
                    onAbout = { aboutOpen = true },
                )
            }
            full("update") {
                AnimatedVisibility(
                    visible = showBanner,
                    enter = fadeIn(tween(250)) + expandVertically(spring(dampingRatio = 0.8f, stiffness = 300f)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(220)),
                ) { Box(Modifier.padding(bottom = 16.dp)) { UpdateBanner(haze, state.update, vm) } }
            }
            full("hero") {
                Hero(
                    haze = haze,
                    state = state,
                    onInput = vm::onInput,
                    onFetch = { vm.fetch() },
                    onPaste = {
                        val clip = onPaste()
                        if (clip.isNullOrBlank()) vm.toast("Clipboard is empty")
                        else { vm.onInput(LinkParser.extractLink(clip)); vm.fetch(clip) }
                    },
                )
            }
            full("error") {
                AnimatedVisibility(
                    visible = state.error != null,
                    enter = fadeIn(tween(220)) + expandVertically(spring(dampingRatio = 0.8f, stiffness = 300f)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
                ) {
                    Box(Modifier.padding(bottom = 16.dp)) { ErrorCard(haze, state.error.orEmpty(), state.needsLogin, onLogin = onLogin, onRetry = { vm.fetch() }) }
                }
            }

            if (state.loading) {
                items(4, key = { "sk$it" }) { SkeletonTile(it) }
            }

            val result = state.result
            if (result != null) {
                full("head-${result.owner}-${result.items.size}") {
                    ResultHeader(haze, result.owner, result.caption, result.kind, result.items.size, state, onSaveAll = vm::saveAll)
                }
                itemsIndexed(result.items, key = { i, it -> "m$i-${it.url.hashCode()}" }) { i, item ->
                    MediaTile(
                        index = i, item = item, total = result.items.size,
                        save = state.saves[i] ?: SaveState.Idle,
                        onSave = { vm.save(i) },
                        onOpen = { vm.openPreview(i) },
                    )
                }
            } else if (!state.loading) {
                if (state.recents.isNotEmpty()) {
                    full("recents") { RecentRow(state.recents, onPick = { vm.onInput(it); vm.fetch(it) }, onClear = vm::clearRecents) }
                }
                full("tips") { Tips(haze) }
            }
        }

        Toast(state, vm::hideToast, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 22.dp))
    }

    state.result?.let { r ->
        state.preview?.let { i ->
            r.items.getOrNull(i)?.let { item ->
                PreviewDialog(
                    item = item, save = state.saves[i] ?: SaveState.Idle,
                    onSave = { vm.save(i) }, onDismiss = { vm.openPreview(null) },
                )
            }
        }
    }

    if (aboutOpen) {
        AboutDialog(update = state.update, vm = vm, onDismiss = { aboutOpen = false })
    }

    if (accountOpen) {
        AccountDialog(user = state.user.orEmpty(), onLogout = { accountOpen = false; vm.logout() }, onDismiss = { accountOpen = false })
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.full(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)

/* ----------------------------------------------------------------- top bar */

@Composable
private fun TopBar(user: String?, updateReady: Boolean, onAccount: () -> Unit, onAbout: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            ClaySurface(Modifier.squishClickable(onClick = onAbout), shape = RoundedCornerShape(16.dp), fill = SolidColor(Charcoal), depth = 10.dp) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.logo_mark), "About Swan and updates", Modifier.size(30.dp))
                }
            }
            // A small badge on the logo when an update is waiting.
            androidx.compose.animation.AnimatedVisibility(
                updateReady, Modifier.align(Alignment.TopEnd).padding(top = 0.dp),
                enter = scaleIn(spring(dampingRatio = 0.4f, stiffness = 400f)), exit = scaleOut(),
            ) {
                Box(Modifier.size(14.dp).background(p.bgTop, CircleShape).padding(2.5.dp).background(p.ok, CircleShape))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text("Swan", color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        Spacer(Modifier.weight(1f))
        ClaySurface(Modifier.squishClickable(onClick = onAccount), shape = CircleShape, depth = 10.dp) {
            Row(Modifier.padding(start = 14.dp, end = 16.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                val dot by animateColorAsState(if (user != null) p.ok else p.inkFaint, tween(300), label = "dot")
                Box(Modifier.size(9.dp).background(dot, CircleShape))
                Spacer(Modifier.width(8.dp))
                AnimatedContent(user, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "user") { u ->
                    Text(
                        if (u == null) "Log in" else if (u == "Logged in") u else "@$u",
                        color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp),
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------- hero */

@Composable
private fun Hero(haze: HazeState, state: UiState, onInput: (String) -> Unit, onFetch: () -> Unit, onPaste: () -> Unit) {
    val p = LocalPalette.current
    val detected = remember(state.input) { LinkParser.detect(state.input) }
    GlassPanel(haze, Modifier.padding(bottom = 16.dp).fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Eyebrow(Modifier.entrance(0))
            Spacer(Modifier.height(16.dp))
            Text(
                modifier = Modifier.entrance(1),
                text = buildAnnotatedString {
                    append("Save ")
                    withStyle(SpanStyle(brush = p.accentText)) { append("reels, posts") }
                    append("\n& stories")
                },
                color = p.ink, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                modifier = Modifier.entrance(2),
                text = "Paste a link, or share straight from Instagram.",
                color = p.inkDim, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            LinkField(state.input, onInput, onGo = onFetch, modifier = Modifier.entrance(3))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().entrance(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClayButton("Paste", Modifier.weight(1f), icon = Icons.Rounded.ContentPaste, primary = false, onClick = onPaste)
                ClayButton("Fetch", Modifier.weight(1.5f), icon = Icons.Rounded.Search, loading = state.loading, onClick = onFetch)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.entrance(5), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ClayChip("Post", detected == LinkKind.POST)
                ClayChip("Reel", detected == LinkKind.REEL)
                ClayChip("Story", detected == LinkKind.STORY)
            }
        }
    }
}

/** Small clay pill above the headline with a softly breathing status light. */
@Composable
private fun Eyebrow(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val glow by rememberInfiniteTransition(label = "eyebrow").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow",
    )
    ClaySurface(modifier, shape = CircleShape, depth = 7.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).graphicsLayer { alpha = glow }.background(p.ok, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text("Instagram saver", color = p.inkDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.3.sp)
        }
    }
}

/* ------------------------------------------------------------ error / tips */

@Composable
private fun ErrorCard(haze: HazeState, message: String, needsLogin: Boolean, onLogin: () -> Unit, onRetry: () -> Unit) {
    val p = LocalPalette.current
    GlassPanel(haze, Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), tint = p.danger.copy(alpha = if (p.dark) 0.14f else 0.12f)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = p.danger, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(message, color = p.ink, fontSize = 14.sp, lineHeight = 20.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (needsLogin) ClayButton("Log in", Modifier.weight(1f), icon = Icons.Rounded.Login, height = 46.dp, onClick = onLogin)
                ClayButton("Retry", Modifier.weight(1f), icon = Icons.Rounded.Refresh, primary = false, height = 46.dp, onClick = onRetry)
            }
        }
    }
}

@Composable
private fun Tips(haze: HazeState) {
    val p = LocalPalette.current
    GlassPanel(haze, Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionLabel("How to use")
            Tip(Icons.Rounded.IosShare, "In Instagram, tap Share → Swan", "The link opens here and loads instantly.")
            Tip(Icons.Rounded.ContentPaste, "Or copy the link and tap Paste", "Posts, carousels, reels and story links all work.")
            Tip(Icons.Rounded.Login, "Log in for stories", "You sign in on Instagram's own page. Swan never sees your password.")
        }
    }
}

@Composable
private fun Tip(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        ClaySurface(shape = RoundedCornerShape(14.dp), depth = 8.dp) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(20.dp)) }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(body, color = p.inkDim, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun RecentRow(recents: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val p = LocalPalette.current
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.History, null, tint = p.inkFaint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            SectionLabel("Recent", Modifier.weight(1f))
            Text("Clear", color = p.inkFaint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(CircleShape).squishClickable(haptic = false, onClick = onClear).padding(8.dp))
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp, horizontal = 4.dp),
        ) {
            items(recents, key = { it }) { link ->
                ClaySurface(Modifier.squishClickable { onPick(link) }, shape = CircleShape, depth = 8.dp) {
                    Text(
                        link.removePrefix("https://").removePrefix("www.").removePrefix("instagram.com").substringBefore("?"),
                        color = p.inkDim, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp).padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

/* ----------------------------------------------------------------- results */

@Composable
private fun ResultHeader(
    haze: HazeState, owner: String, caption: String, kind: LinkKind, count: Int, state: UiState, onSaveAll: () -> Unit,
) {
    val p = LocalPalette.current
    GlassPanel(haze, Modifier.padding(bottom = 16.dp).fillMaxWidth().entrance(0), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).background(p.ring, CircleShape).padding(2.5.dp)) {
                    Box(Modifier.fillMaxSize().background(p.clay, CircleShape), contentAlignment = Alignment.Center) {
                        Text(owner.take(1).uppercase(), color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("@$owner", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        caption.ifBlank { "${kind.label} · $count item${if (count == 1) "" else "s"}" },
                        color = p.inkDim, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 18.sp,
                    )
                }
            }
            if (count > 1) {
                Spacer(Modifier.height(16.dp))
                val done = state.saves.count { it.value == SaveState.Done }
                val running = state.saves.values.any { it is SaveState.Running }
                ClayButton(
                    text = if (done == count) "All $count saved" else if (running) "Saving $done of $count…" else "Save all $count",
                    icon = if (done == count) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    modifier = Modifier.fillMaxWidth(), height = 50.dp, enabled = done < count && !running,
                    onClick = onSaveAll,
                )
            }
        }
    }
}

/** Staggered pop-in: each tile rises and settles with a soft spring. */
@Composable
private fun Modifier.entrance(index: Int): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(40L * index.coerceAtMost(8))
        anim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 260f))
    }
    val rise = with(LocalDensity.current) { 26.dp.toPx() }
    return graphicsLayer {
        val v = anim.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * rise
        val s = 0.92f + 0.08f * v
        scaleX = s; scaleY = s
    }
}

@Composable
private fun MediaTile(index: Int, item: MediaItem, total: Int, save: SaveState, onSave: () -> Unit, onOpen: () -> Unit) {
    val p = LocalPalette.current
    ClaySurface(Modifier.padding(bottom = 16.dp).fillMaxWidth().entrance(index + 1), shape = RoundedCornerShape(28.dp), depth = 14.dp) {
        Column(Modifier.padding(8.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(21.dp))
                    .background(p.clayDeep).squishClickable(haptic = false, onClick = onOpen)
            ) {
                AsyncImage(model = item.thumb, contentDescription = "Item ${index + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Text(
                    (if (item.kind == MediaKind.VIDEO) "VIDEO" else "PHOTO") + if (total > 1) " · ${index + 1}/$total" else "",
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(10.dp).background(Color.Black.copy(alpha = 0.38f), CircleShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.3f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
                )
                if (item.kind == MediaKind.VIDEO) {
                    Box(
                        Modifier.align(Alignment.Center).size(48.dp).background(Color.Black.copy(alpha = 0.32f), CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(28.dp)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            SaveControl(save, onSave)
        }
    }
}

@Composable
private fun SaveControl(save: SaveState, onSave: () -> Unit) {
    val p = LocalPalette.current
    AnimatedContent(
        targetState = save::class,
        transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.6f))) togetherWith fadeOut(tween(120)) },
        label = "save",
        modifier = Modifier.fillMaxWidth().height(46.dp),
    ) { kind ->
        when (kind) {
            SaveState.Running::class -> Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                val progress = (save as? SaveState.Running)?.progress ?: 0f
                Column {
                    ClayProgress(progress)
                    Spacer(Modifier.height(6.dp))
                    Text("${(progress * 100).toInt()}%", color = p.inkDim, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
            SaveState.Done::class -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = p.ok, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Saved", color = p.ok, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            SaveState.Failed::class -> ClayButton("Retry", Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh, primary = false, height = 46.dp, onClick = onSave)
            else -> ClayButton("Save", Modifier.fillMaxWidth(), icon = Icons.Rounded.Download, height = 46.dp, onClick = onSave)
        }
    }
}

@Composable
private fun SkeletonTile(index: Int) {
    val p = LocalPalette.current
    val shimmer by rememberInfiniteTransition(label = "sk").animateFloat(
        0.35f, 0.85f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "a",
    )
    ClaySurface(Modifier.padding(bottom = 16.dp).fillMaxWidth().entrance(index), shape = RoundedCornerShape(28.dp), depth = 12.dp) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(RoundedCornerShape(21.dp))
                .graphicsLayer { alpha = shimmer }.background(p.clayDeep))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 24.dp, vertical = 16.dp)
                .graphicsLayer { alpha = shimmer }.background(p.clayDeep, CircleShape))
        }
    }
}

/* -------------------------------------------------------------- overlays */

@Composable
private fun Toast(state: UiState, onHide: (Long) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    LaunchedEffect(state.toastId) {
        if (state.toast != null) { delay(2400); onHide(state.toastId) }
    }
    AnimatedVisibility(
        visible = state.toast != null,
        enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 380f)) { it * 2 } + fadeIn(),
        exit = slideOutVertically(tween(220)) { it * 2 } + fadeOut(tween(180)),
        modifier = modifier,
    ) {
        var last by remember { mutableStateOf("") }
        state.toast?.let { last = it }
        ClaySurface(shape = CircleShape, fill = SolidColor(if (p.dark) Color(0xFF3A3D43) else Charcoal), depth = 12.dp) {
            Text(last, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp))
        }
    }
}

@Composable
private fun AccountDialog(user: String, onLogout: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        ClaySurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), depth = 18.dp) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(64.dp).background(p.ring, CircleShape).padding(3.dp)) {
                    Box(Modifier.fillMaxSize().background(p.clay, CircleShape), contentAlignment = Alignment.Center) {
                        Text(user.removePrefix("@").take(1).uppercase(), color = p.ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(if (user == "Logged in") user else "@$user", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("Your Instagram session is stored only on this phone.", color = p.inkDim, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClayButton("Close", Modifier.weight(1f), primary = false, height = 50.dp, onClick = onDismiss)
                    ClayButton("Log out", Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.Logout, height = 50.dp, onClick = onLogout)
                }
            }
        }
    }
}
