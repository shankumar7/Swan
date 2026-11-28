package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Slideshow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.shankumar.swan.R
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    state: UiState,
    vm: MainViewModel,
    onLogin: () -> Unit,
    onPaste: () -> String?,
) {
    val p = LocalPalette.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var accountOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    val showBanner = state.update.info != null && !state.updateBannerHidden

    Box(Modifier.fillMaxSize().background(p.bg)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(156.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 12.dp, bottom = bottom + 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    enter = fadeIn(tween(220)) + expandVertically(spring(dampingRatio = 0.9f, stiffness = 300f)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
                ) { Box(Modifier.padding(bottom = 16.dp)) { UpdateBanner(state.update, vm) } }
            }
            full("headline") { Headline() }
            full("input") {
                InputCard(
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
                    enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.9f, stiffness = 300f)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
                ) {
                    Box(Modifier.padding(top = 14.dp)) {
                        ErrorCard(state.error.orEmpty(), state.needsLogin, onLogin = onLogin, onRetry = { vm.fetch() })
                    }
                }
            }
            full("gap") { Spacer(Modifier.height(28.dp)) }

            val result = state.result
            when {
                state.loading -> {
                    full("sk-head") { SkeletonHeader() }
                    items(4, key = { "sk$it" }) { SkeletonTile(it) }
                }
                result != null -> {
                    full("head-${result.owner}-${result.items.size}") {
                        ResultHeader(result.owner, result.caption, result.kind, result.items.size, state, onSaveAll = vm::saveAll)
                    }
                    itemsIndexed(result.items, key = { i, it -> "m$i-${it.url.hashCode()}" }) { i, item ->
                        MediaTile(
                            index = i, item = item, total = result.items.size,
                            save = state.saves[i] ?: SaveState.Idle,
                            onSave = { vm.save(i) },
                            onOpen = { vm.openPreview(i) },
                        )
                    }
                }
                else -> {
                    if (state.recents.isNotEmpty()) {
                        full("recents") { Recents(state.recents, onPick = { vm.onInput(it); vm.fetch(it) }, onClear = vm::clearRecents) }
                    }
                    full("how") { HowItWorks() }
                }
            }
        }

        Toast(state, vm::hideToast, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 20.dp))
    }

    state.result?.let { r ->
        state.preview?.let { i ->
            r.items.getOrNull(i)?.let { item ->
                PreviewDialog(item = item, save = state.saves[i] ?: SaveState.Idle, onSave = { vm.save(i) }, onDismiss = { vm.openPreview(null) })
            }
        }
    }
    if (aboutOpen) AboutDialog(update = state.update, vm = vm, onDismiss = { aboutOpen = false })
    if (accountOpen) {
        AccountDialog(user = state.user.orEmpty(), onLogout = { accountOpen = false; vm.logout() }, onDismiss = { accountOpen = false })
    }
}

private fun LazyGridScope.full(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, content = content)

/* ----------------------------------------------------------------- top bar */

@Composable
fun LogoMark(size: Int = 38) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape((size * 0.29f).dp)
    Box(
        Modifier.size(size.dp).background(Charcoal, shape).then(if (p.dark) Modifier.border(1.dp, p.hairline, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.logo_mark), null, Modifier.size((size * 0.64f).dp)) }
}

@Composable
private fun TopBar(user: String?, updateReady: Boolean, onAccount: () -> Unit, onAbout: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(bottom = 28.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(RoundedCornerShape(12.dp)).pressable(onClick = onAbout), verticalAlignment = Alignment.CenterVertically) {
            Box {
                LogoMark()
                androidx.compose.animation.AnimatedVisibility(
                    updateReady, Modifier.align(Alignment.TopEnd),
                    enter = scaleIn(spring(dampingRatio = 0.5f)), exit = scaleOut(),
                ) { Box(Modifier.size(12.dp).background(p.bg, CircleShape).padding(2.dp).background(p.ok, CircleShape)) }
            }
            Spacer(Modifier.width(10.dp))
            Text("Swan", color = p.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
        }
        Spacer(Modifier.weight(1f))
        AnimatedContent(user, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "user") { u ->
            if (u == null) {
                SwanButton("Log in", style = BtnStyle.Secondary, height = 38.dp, onClick = onAccount)
            } else {
                Row(
                    Modifier.clip(CircleShape).pressable(onClick = onAccount).padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (u == "Logged in") u else "@$u", color = p.inkDim, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
                    Spacer(Modifier.width(10.dp))
                    Avatar(u, 34)
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, size: Int) {
    val p = LocalPalette.current
    Box(Modifier.size(size.dp).background(p.surface2, CircleShape).border(1.dp, p.hairline, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.removePrefix("@").take(1).uppercase(), color = p.ink, fontWeight = FontWeight.Bold, fontSize = (size * 0.4f).sp)
    }
}

/* ------------------------------------------------------------ headline/input */

@Composable
private fun Headline() {
    val p = LocalPalette.current
    Column(Modifier.padding(bottom = 22.dp, start = 2.dp)) {
        Text("Save from\nInstagram", color = p.ink, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.2).sp, modifier = Modifier.rise(0))
        Spacer(Modifier.height(10.dp))
        Text("Posts, reels and stories, in full quality.", color = p.inkDim, fontSize = 15.sp, modifier = Modifier.rise(1))
    }
}

@Composable
private fun InputCard(state: UiState, onInput: (String) -> Unit, onFetch: () -> Unit, onPaste: () -> Unit) {
    val p = LocalPalette.current
    val detected = remember(state.input) { LinkParser.detect(state.input) }
    SwanCard(Modifier.fillMaxWidth().rise(2), padding = PaddingValues(16.dp)) {
        LinkField(state.input, onInput, onGo = onFetch)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val dot by animateColorAsState(if (detected != null) p.ok else p.inkFaint, tween(200), label = "detDot")
            Box(Modifier.size(6.dp).background(dot, CircleShape))
            Spacer(Modifier.width(8.dp))
            AnimatedContent(detected, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "detected") { d ->
                Text(
                    when (d) {
                        LinkKind.POST -> "Post link"
                        LinkKind.REEL -> "Reel link"
                        LinkKind.STORY -> "Stories · needs login"
                        null -> "Works with posts, carousels, reels and stories"
                    },
                    color = if (d != null) p.ink else p.inkFaint, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SwanButton("Paste", Modifier.weight(1f), icon = Icons.Rounded.ContentPaste, style = BtnStyle.Secondary, onClick = onPaste)
            SwanButton("Fetch", Modifier.weight(1.6f), icon = Icons.Rounded.Search, loading = state.loading, onClick = onFetch)
        }
    }
}

/* ------------------------------------------------------------ error / idle */

@Composable
private fun ErrorCard(message: String, needsLogin: Boolean, onLogin: () -> Unit, onRetry: () -> Unit) {
    val p = LocalPalette.current
    SwanCard(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp), fill = p.dangerSoft, border = p.danger.copy(alpha = 0.25f)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = p.danger, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, color = p.ink, fontSize = 14.sp, lineHeight = 20.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (needsLogin) SwanButton("Log in", Modifier.weight(1f), icon = Icons.Rounded.Login, height = 44.dp, onClick = onLogin)
            SwanButton("Retry", Modifier.weight(1f), icon = Icons.Rounded.Refresh, style = BtnStyle.Secondary, height = 44.dp, onClick = onRetry)
        }
    }
}

@Composable
private fun Recents(recents: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(bottom = 24.dp).rise(3)) {
        SectionHeader("Recent", action = "Clear", onAction = onClear)
        Spacer(Modifier.height(8.dp))
        SwanCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
            recents.take(5).forEachIndexed { i, link ->
                if (i > 0) Hairline(Modifier.padding(start = 56.dp))
                val kind = LinkParser.detect(link)
                Row(
                    Modifier.fillMaxWidth().pressable(haptic = false) { onPick(link) }.padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(28.dp).background(p.surface2, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                        Icon(
                            when (kind) { LinkKind.REEL -> Icons.Rounded.Slideshow; LinkKind.STORY -> Icons.Rounded.HistoryToggleOff; else -> Icons.Rounded.Image },
                            null, tint = p.inkDim, modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        link.removePrefix("https://").removePrefix("www.").removePrefix("instagram.com").substringBefore("?"),
                        color = p.ink, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = p.inkFaint, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HowItWorks() {
    val p = LocalPalette.current
    Column(Modifier.rise(4)) {
        SectionHeader("How it works")
        Spacer(Modifier.height(8.dp))
        SwanCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 6.dp)) {
            listOf(
                "Share from Instagram" to "Tap Share on any post or reel, then pick Swan.",
                "Or paste a link" to "Copy the link in Instagram and tap Paste.",
                "Log in for stories" to "On Instagram's own page. Swan never sees your password.",
            ).forEachIndexed { i, (title, body) ->
                if (i > 0) Hairline(Modifier.padding(start = 60.dp))
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(28.dp).border(1.dp, p.hairline, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(title, color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(body, color = p.inkDim, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}

/* ----------------------------------------------------------------- results */

@Composable
private fun ResultHeader(owner: String, caption: String, kind: LinkKind, count: Int, state: UiState, onSaveAll: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(bottom = 18.dp).rise(0)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(owner, 46)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("@$owner", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${kind.label} · $count item${if (count == 1) "" else "s"}", color = p.inkDim, fontSize = 13.sp)
            }
        }
        if (caption.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(caption, color = p.inkDim, fontSize = 13.5.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (count > 1) {
            Spacer(Modifier.height(16.dp))
            val done = state.saves.count { it.value == SaveState.Done }
            val running = state.saves.values.any { it is SaveState.Running }
            SwanButton(
                text = when { done == count -> "All $count saved"; running -> "Saving $done of $count…"; else -> "Save all $count" },
                icon = if (done == count) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                style = if (done == count) BtnStyle.Secondary else BtnStyle.Primary,
                modifier = Modifier.fillMaxWidth(), onClick = { if (done < count && !running) onSaveAll() },
            )
        }
    }
}

@Composable
private fun MediaTile(index: Int, item: MediaItem, total: Int, save: SaveState, onSave: () -> Unit, onOpen: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.padding(bottom = 18.dp).rise(index + 1)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(4f / 5f).clip(shape).background(p.surface2)
                .border(1.dp, p.hairline, shape).pressable(haptic = false, onClick = onOpen)
        ) {
            AsyncImage(model = item.thumb, contentDescription = "Item ${index + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            if (item.kind == MediaKind.VIDEO) {
                Box(
                    Modifier.align(Alignment.TopStart).padding(10.dp).size(28.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.PlayArrow, "Video", tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
            SaveAction(save, onSave, Modifier.align(Alignment.BottomEnd).padding(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            (if (item.kind == MediaKind.VIDEO) "Video" else "Photo") + if (total > 1) " · ${index + 1} of $total" else "",
            color = p.inkDim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 2.dp),
        )
    }
}

/** The round save button on each tile: download → progress ring → check. */
@Composable
private fun SaveAction(save: SaveState, onSave: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    AnimatedContent(
        targetState = save::class,
        transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.55f))) togetherWith (fadeOut(tween(100)) + scaleOut(targetScale = 0.6f)) },
        label = "saveAction",
        modifier = modifier,
    ) { kind ->
        when (kind) {
            SaveState.Running::class -> Box(Modifier.size(40.dp).background(p.surface, CircleShape), contentAlignment = Alignment.Center) {
                ProgressRing((save as? SaveState.Running)?.progress ?: 0f, size = 30.dp, stroke = 3.dp)
            }
            SaveState.Done::class -> Box(Modifier.size(40.dp).background(p.ok, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, "Saved", tint = Color.White, modifier = Modifier.size(20.dp))
            }
            SaveState.Failed::class -> RoundIconButton(Icons.Rounded.Refresh, "Retry", filled = false, onClick = onSave)
            else -> RoundIconButton(Icons.Rounded.Download, "Save", onClick = onSave)
        }
    }
}

@Composable
private fun SkeletonHeader() {
    val p = LocalPalette.current
    val a by shimmer()
    Row(Modifier.padding(bottom = 18.dp).graphicsLayer { alpha = a }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).background(p.surface2, CircleShape))
        Spacer(Modifier.width(14.dp))
        Column {
            Box(Modifier.width(140.dp).height(14.dp).background(p.surface2, CircleShape))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.width(90.dp).height(11.dp).background(p.surface2, CircleShape))
        }
    }
}

@Composable
private fun SkeletonTile(index: Int) {
    val p = LocalPalette.current
    val a by shimmer()
    Column(Modifier.padding(bottom = 18.dp).rise(index).graphicsLayer { alpha = a }) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 5f).background(p.surface2, RoundedCornerShape(18.dp)))
        Spacer(Modifier.height(10.dp))
        Box(Modifier.width(80.dp).height(11.dp).background(p.surface2, CircleShape))
    }
}

@Composable
private fun shimmer() = rememberInfiniteTransition(label = "shimmer").animateFloat(
    0.45f, 1f, infiniteRepeatable(tween(850, easing = LinearEasing), RepeatMode.Reverse), label = "a",
)

/* -------------------------------------------------------------- overlays */

@Composable
private fun Toast(state: UiState, onHide: (Long) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    LaunchedEffect(state.toastId) {
        if (state.toast != null) { delay(2400); onHide(state.toastId) }
    }
    AnimatedVisibility(
        visible = state.toast != null,
        enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) { it * 2 } + fadeIn(),
        exit = slideOutVertically(tween(200)) { it * 2 } + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        var last by remember { mutableStateOf("") }
        state.toast?.let { last = it }
        Text(
            last, color = p.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.background(p.accent, CircleShape).padding(horizontal = 20.dp, vertical = 13.dp),
        )
    }
}

@Composable
fun SwanDialog(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val p = LocalPalette.current
        Column(
            Modifier.fillMaxWidth().background(p.surface, RoundedCornerShape(26.dp)).border(1.dp, p.hairline, RoundedCornerShape(26.dp))
                .padding(24.dp).rise(0),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
private fun AccountDialog(user: String, onLogout: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    SwanDialog(onDismiss) {
        Avatar(user, 60)
        Spacer(Modifier.height(14.dp))
        Text(if (user == "Logged in") user else "@$user", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text("Your Instagram session is stored only on this phone.", color = p.inkDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SwanButton("Close", Modifier.weight(1f), style = BtnStyle.Secondary, height = 48.dp, onClick = onDismiss)
            SwanButton("Log out", Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.Logout, height = 48.dp, onClick = onLogout)
        }
    }
}
