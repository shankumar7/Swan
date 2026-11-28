package com.shankumar.swan.ui

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.shankumar.swan.R
import com.shankumar.swan.data.FetchResult
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.LinkParser
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind
import com.shankumar.swan.data.RecentItem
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
    val idle = state.result == null && !state.loading

    Box(Modifier.fillMaxSize().background(p.bg)) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(156.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 8.dp, bottom = bottom + 96.dp),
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
            full("headline") {
                AnimatedVisibility(
                    visible = idle,
                    enter = fadeIn(tween(250)) + expandVertically(spring(dampingRatio = 0.9f, stiffness = 260f)),
                    exit = fadeOut(tween(150)) + shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 300f)),
                ) { Headline() }
            }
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
                    onLogin = onLogin,
                )
            }
            full("gap") { Spacer(Modifier.height(24.dp)) }

            val result = state.result
            when {
                state.loading -> {
                    full("sk-status") { FetchingPill() }
                    full("sk-head") { SkeletonHeader() }
                    items(4, key = { "sk$it" }) { SkeletonTile(it) }
                }
                result != null -> {
                    full("head-${result.owner}-${result.items.size}") {
                        SourceCard(result, onClear = vm::clearResult)
                    }
                    if (result.items.size > 1) full("saveall") { SaveAllButton(result.items.size, state, vm::saveAll) }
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
                    full("foot") { Footnote() }
                }
            }
        }

        Toast(state, vm::hideToast, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 20.dp))
    }

    state.result?.let { r ->
        state.preview?.let { i ->
            r.items.getOrNull(i)?.let { item ->
                PreviewDialog(
                    item = item, index = i, total = r.items.size, kind = r.kind, sourceLink = state.input,
                    save = state.saves[i] ?: SaveState.Idle, onSave = { vm.save(i) }, onDismiss = { vm.openPreview(null) },
                    onToast = vm::toast,
                )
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
fun LogoMark(size: Int = 36) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape((size * 0.28f).dp)
    Box(
        Modifier.size(size.dp).background(Charcoal, shape).then(if (p.dark) Modifier.border(1.dp, p.hairline, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Image(painterResource(R.drawable.logo_mark), null, Modifier.size((size * 0.64f).dp)) }
}

@Composable
private fun TopBar(user: String?, updateReady: Boolean, onAccount: () -> Unit, onAbout: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().height(56.dp).padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(RoundedCornerShape(12.dp)).pressable(onClick = onAbout), verticalAlignment = Alignment.CenterVertically) {
            Box {
                LogoMark()
                androidx.compose.animation.AnimatedVisibility(
                    updateReady, Modifier.align(Alignment.TopEnd),
                    enter = scaleIn(spring(dampingRatio = 0.5f)), exit = scaleOut(),
                ) { Box(Modifier.size(12.dp).background(p.bg, CircleShape).padding(2.dp).background(p.ok, CircleShape)) }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Swan", color = p.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, lineHeight = 22.sp)
                Text("Quick save", color = p.inkDim, fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 13.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        AnimatedContent(user, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) }, label = "user") { u ->
            Row(
                Modifier.height(34.dp).clip(CircleShape).pressable(onClick = onAccount).background(p.surface3, CircleShape)
                    .padding(start = if (u == null) 10.dp else 12.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (u == null) {
                    Icon(Icons.Rounded.Person, null, tint = p.ink, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log in", color = p.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Box(Modifier.size(6.dp).background(p.ok, CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Text(if (u == "Logged in") u else "@$u", color = p.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp))
                }
            }
        }
    }
}

@Composable
private fun Avatar(name: String, size: Int) {
    val p = LocalPalette.current
    Box(Modifier.size(size.dp).background(p.surface3, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.removePrefix("@").take(1).uppercase(), color = p.ink, fontWeight = FontWeight.Bold, fontSize = (size * 0.4f).sp)
    }
}

/* ------------------------------------------------------------ headline/input */

private val Words = listOf("reels.", "posts.", "stories.", "carousels.")

@Composable
private fun Headline() {
    val p = LocalPalette.current
    // The last word cycles every 2.6 s. Driven by an infinite transition so it only redraws that word.
    val t by rememberInfiniteTransition(label = "words").animateFloat(
        0f, Words.size.toFloat(), infiniteRepeatable(tween(2600 * Words.size, easing = LinearEasing)), label = "t",
    )
    val index by remember { derivedStateOf { t.toInt().coerceIn(0, Words.lastIndex) } }
    Column(Modifier.padding(top = 12.dp, bottom = 24.dp, start = 2.dp)) {
        Text("Save Instagram", color = p.ink, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.8).sp, modifier = Modifier.rise(0))
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) { it / 2 } + fadeIn(tween(220))) togetherWith
                    (slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150))) using SizeTransform(clip = false)
            },
            label = "word",
            modifier = Modifier.rise(0),
        ) { i ->
            Text(
                Words[i], color = p.highlight, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.8).sp,
                textDecoration = if (p.dark) null else TextDecoration.Underline,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Paste any post, reel or story link to save the original media to your gallery.",
            color = p.inkDim, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.widthIn(max = 340.dp).rise(1))
    }
}

@Composable
private fun InputCard(state: UiState, onInput: (String) -> Unit, onFetch: () -> Unit, onPaste: () -> Unit, onLogin: () -> Unit) {
    val p = LocalPalette.current
    val detected = remember(state.input) { LinkParser.detect(state.input) }
    SwanCard(Modifier.fillMaxWidth().rise(2), padding = PaddingValues(20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("SOURCE", color = p.inkFaint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, modifier = Modifier.weight(1f))
            LiveStatus(detected, loggedIn = state.user != null)
        }
        LinkField(state.input, onInput, onGo = onFetch)
        AnimatedVisibility(
            visible = state.error != null,
            enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.9f, stiffness = 300f)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            InlineError(state.error.orEmpty(), state.needsLogin, onLogin = onLogin, onRetry = onFetch)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SwanButton("Paste", Modifier.weight(1f), icon = Icons.Rounded.ContentPaste, style = BtnStyle.Secondary, onClick = onPaste)
            SwanButton("Fetch", Modifier.weight(1f), icon = Icons.Rounded.Download, loading = state.loading, onClick = onFetch)
        }
    }
}

/** "● Reel link detected", with a gently breathing dot. */
@Composable
private fun LiveStatus(kind: LinkKind?, loggedIn: Boolean) {
    val p = LocalPalette.current
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "a",
    )
    val dot by animateColorAsState(if (kind != null) p.highlight else p.inkFaint, tween(200), label = "dot")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).graphicsLayer { alpha = if (kind != null) pulse else 1f }.background(dot, CircleShape))
        Spacer(Modifier.width(6.dp))
        AnimatedContent(kind, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "status") { k ->
            Text(
                when (k) {
                    LinkKind.POST -> "Post link detected"
                    LinkKind.REEL -> "Reel link detected"
                    LinkKind.STORY -> if (loggedIn) "Story link detected" else "Story · needs login"
                    null -> "Awaiting link"
                },
                color = if (k != null) p.highlight else p.inkFaint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun InlineError(message: String, needsLogin: Boolean, onLogin: () -> Unit, onRetry: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.padding(top = 14.dp).fillMaxWidth().background(p.dangerSoft, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(32.dp).background(p.danger.copy(alpha = 0.14f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (needsLogin) Icons.Rounded.Lock else Icons.Rounded.Info, null, tint = p.danger, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (needsLogin) "Login required" else "Couldn't fetch that", color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(message, color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (needsLogin) SwanButton("Log in", Modifier.weight(1f), icon = Icons.Rounded.Key, height = 44.dp, onClick = onLogin)
            SwanButton("Retry", Modifier.weight(1f), icon = Icons.Rounded.Sync, style = BtnStyle.Secondary, height = 44.dp, onClick = onRetry)
        }
    }
}

/* ------------------------------------------------------------ idle content */

@Composable
private fun Recents(recents: List<RecentItem>, onPick: (String) -> Unit, onClear: () -> Unit) {
    val p = LocalPalette.current
    val now = remember { System.currentTimeMillis() }
    Column(Modifier.padding(bottom = 24.dp).rise(3)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Chip("${recents.size.coerceAtMost(5)}", color = p.surface3)
            Spacer(Modifier.weight(1f))
            Text("Clear", color = p.inkDim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(CircleShape).pressable(haptic = false, onClick = onClear).padding(horizontal = 8.dp, vertical = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        SwanCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
            recents.take(5).forEachIndexed { i, r ->
                if (i > 0) Hairline(Modifier.padding(horizontal = 20.dp))
                val kind = r.kind ?: LinkParser.detect(r.link)
                Row(
                    Modifier.fillMaxWidth().pressable(haptic = false) { onPick(r.link) }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp).background(p.surface2, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Icon(
                            when (kind) { LinkKind.REEL -> Icons.Rounded.Movie; LinkKind.STORY -> Icons.Rounded.HistoryToggleOff; else -> Icons.Rounded.PhotoLibrary },
                            null, tint = p.ink, modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.link.removePrefix("https://").removePrefix("www.").substringBefore("?").trimEnd('/'),
                            color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(recentSubtitle(r, kind, now), color = p.inkDim, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.ChevronRight, null, tint = p.inkFaint, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

private fun recentSubtitle(r: RecentItem, kind: LinkKind?, now: Long): String = listOfNotNull(
    when {
        kind == LinkKind.POST && r.count > 1 -> "Carousel (${r.count} items)"
        kind == LinkKind.STORY && r.count > 0 -> "Story · ${r.count}"
        else -> kind?.label
    },
    r.owner?.let { "@$it" },
    r.at.takeIf { it > 0 }?.let {
        if (now - it < 60_000) "just now"
        else DateUtils.getRelativeTimeSpanString(it, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
    },
).joinToString(" · ")

@Composable
private fun HowItWorks() {
    val p = LocalPalette.current
    SwanCard(Modifier.fillMaxWidth().rise(4), padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("How it works", color = p.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("Original quality", color = p.inkDim, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        listOf(
            "Share or copy from Instagram" to "On any post, reel or story, tap Share and pick Swan, or copy the link.",
            "Paste and fetch" to "Swan finds every photo and video in the link.",
            "Saved to your gallery" to "In full resolution, in Pictures/Swan and Movies/Swan.",
        ).forEachIndexed { i, (title, body) ->
            Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 1.dp).size(24.dp).background(p.surface3, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(title, color = p.ink, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(body, color = p.inkDim, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun Footnote() {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, null, tint = p.inkFaint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text("No login needed for public posts and reels.", color = p.inkFaint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

/* ----------------------------------------------------------------- results */

@Composable
private fun SourceCard(r: FetchResult, onClear: () -> Unit) {
    val p = LocalPalette.current
    SwanCard(Modifier.fillMaxWidth().padding(bottom = 14.dp).rise(0), padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Avatar(r.owner, 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@${r.owner}", color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (r.verified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Rounded.Verified, "Verified", tint = if (p.dark) p.highlight else Color(0xFF3897F0), modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Chip("${r.kind.label} · ${r.items.size} item${if (r.items.size == 1) "" else "s"}")
                    Spacer(Modifier.width(6.dp))
                    Text("Instagram", color = p.inkFaint, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Text("Clear", color = p.inkDim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable(haptic = false, onClick = onClear).padding(horizontal = 10.dp, vertical = 5.dp))
        }
        if (r.caption.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(r.caption, color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SaveAllButton(count: Int, state: UiState, onSaveAll: () -> Unit) {
    val done = state.saves.count { it.value == SaveState.Done }
    val running = state.saves.values.any { it is SaveState.Running }
    SwanButton(
        text = when { done == count -> "All $count saved"; running -> "Saving $done of $count…"; else -> "Save all $count" },
        icon = if (done == count) Icons.Rounded.Check else Icons.Rounded.ArrowDownward,
        style = if (done == count) BtnStyle.Secondary else BtnStyle.Primary,
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp).rise(1),
        onClick = { if (done < count && !running) onSaveAll() },
    )
}

private fun duration(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)

@Composable
private fun MediaTile(index: Int, item: MediaItem, total: Int, save: SaveState, onSave: () -> Unit, onOpen: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.padding(bottom = 12.dp).rise(index + 2).fillMaxWidth().aspectRatio(4f / 5f).clip(shape).background(p.surface2)
            .pressable(haptic = false, onClick = onOpen)
    ) {
        AsyncImage(model = item.thumb, contentDescription = "Item ${index + 1}", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        // Top-left badge: video play mark, position and length.
        val badge = listOfNotNull(if (total > 1) "${index + 1} of $total" else null, item.durationSec?.let(::duration)).joinToString(" · ")
        if (badge.isNotEmpty() || item.kind == MediaKind.VIDEO) {
            Row(
                Modifier.align(Alignment.TopStart).padding(10.dp).background(Color(0xB3121315), RoundedCornerShape(7.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.kind == MediaKind.VIDEO) {
                    Icon(Icons.Rounded.PlayArrow, "Video", tint = Color.White, modifier = Modifier.size(13.dp))
                    if (badge.isNotEmpty()) Spacer(Modifier.width(3.dp))
                }
                if (badge.isNotEmpty()) Text(badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
        // Bottom scrim with the resolution and the save button.
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x4D080A0D), Color(0xCC080A0D))))
                .padding(start = 12.dp, end = 10.dp, top = 28.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (item.width > 0 && item.height > 0) {
                Text("${item.width} × ${item.height}", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp,
                    fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(bottom = 2.dp))
            } else Spacer(Modifier.weight(1f))
            SaveAction(save, onSave)
        }
    }
}

/** The round white save button on each tile: arrow → progress ring with % → green check. */
@Composable
private fun SaveAction(save: SaveState, onSave: () -> Unit) {
    AnimatedContent(
        targetState = save::class,
        transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.55f))) togetherWith (fadeOut(tween(100)) + scaleOut(targetScale = 0.6f)) },
        label = "saveAction",
    ) { kind ->
        val base = Modifier.size(38.dp).background(Color.White, CircleShape)
        when (kind) {
            SaveState.Running::class -> Box(base, contentAlignment = Alignment.Center) {
                val progress = (save as? SaveState.Running)?.progress ?: 0f
                Ring(progress)
                Text("${(progress * 100).toInt()}%", color = Charcoal, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
            SaveState.Done::class -> Box(base, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, "Saved", tint = Color(0xFF1E9E63), modifier = Modifier.size(21.dp))
            }
            SaveState.Failed::class -> Box(base.pressable(onClick = onSave), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Refresh, "Retry", tint = Charcoal, modifier = Modifier.size(19.dp))
            }
            else -> Box(base.pressable(onClick = onSave), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowDownward, "Save", tint = Charcoal, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun Ring(progress: Float) {
    val animated by androidx.compose.animation.core.animateFloatAsState(progress, spring(stiffness = 120f), label = "ring")
    Canvas(Modifier.size(34.dp)) {
        val w = 3.dp.toPx()
        val o = Offset(w / 2, w / 2)
        val s = Size(size.width - w, size.height - w)
        drawArc(Color(0xFFE8E8E7), 0f, 360f, false, o, s, style = Stroke(w))
        drawArc(Charcoal, -90f, 360f * animated, false, o, s, style = Stroke(w, cap = StrokeCap.Round))
    }
}

/* ----------------------------------------------------------------- loading */

@Composable
private fun FetchingPill() {
    val p = LocalPalette.current
    val ping by rememberInfiniteTransition(label = "ping").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "p",
    )
    Box(Modifier.fillMaxWidth().padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.background(p.surface3, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp).rise(0),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(14.dp).graphicsLayer { scaleX = 0.4f + ping * 0.8f; scaleY = 0.4f + ping * 0.8f; alpha = 1f - ping }
                    .background(p.ink, CircleShape))
                Box(Modifier.size(6.dp).background(p.ink, CircleShape))
            }
            Spacer(Modifier.width(8.dp))
            Text("Fetching from Instagram…", color = p.inkDim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SkeletonHeader() {
    val p = LocalPalette.current
    SwanCard(Modifier.fillMaxWidth().padding(bottom = 14.dp).shimmer(), padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(p.surface2, CircleShape))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Box(Modifier.width(120.dp).height(13.dp).background(p.surface2, RoundedCornerShape(4.dp)))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(72.dp).height(10.dp).background(p.surface3, RoundedCornerShape(4.dp)))
            }
            Box(Modifier.width(56.dp).height(26.dp).background(p.surface2, RoundedCornerShape(8.dp)))
        }
    }
}

@Composable
private fun SkeletonTile(index: Int) {
    val p = LocalPalette.current
    Box(
        Modifier.padding(bottom = 12.dp).rise(index).fillMaxWidth().aspectRatio(4f / 5f)
            .clip(RoundedCornerShape(22.dp)).background(p.surface).shimmer()
    ) {
        Box(Modifier.align(Alignment.TopStart).padding(10.dp).width(44.dp).height(18.dp).background(p.surface2, RoundedCornerShape(6.dp)))
        Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).size(38.dp).background(p.surface2, CircleShape))
    }
}

/* -------------------------------------------------------------- overlays */

@Composable
private fun Toast(state: UiState, onHide: (Long) -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    LaunchedEffect(state.toastId) {
        if (state.toast != null) { delay(2600); onHide(state.toastId) }
    }
    AnimatedVisibility(
        visible = state.toast != null,
        enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) { it * 2 } + fadeIn(),
        exit = slideOutVertically(tween(200)) { it * 2 } + fadeOut(tween(160)),
        modifier = modifier,
    ) {
        var last by remember { mutableStateOf("") }
        state.toast?.let { last = it }
        val positive = last.startsWith("Saved") || last.startsWith("Logged in") || last.startsWith("Copied")
        Row(
            Modifier.background(Charcoal, CircleShape).then(if (p.dark) Modifier.border(1.dp, p.hairline, CircleShape) else Modifier)
                .padding(start = 12.dp, end = 18.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (positive) {
                Box(Modifier.size(20.dp).background(Color(0xFF1E9E63), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            } else {
                Icon(Icons.Rounded.Info, null, tint = Color(0xFFA3A6AC), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(last, color = Color(0xFFF4F4F2), fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun SwanDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val p = LocalPalette.current
        Column(
            Modifier.fillMaxWidth().background(p.surface, RoundedCornerShape(26.dp)).padding(24.dp).rise(0),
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
        Text(if (user == "Logged in") user else "@$user", color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text("Your Instagram session is stored only on this phone.", color = p.inkDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SwanButton("Close", Modifier.weight(1f), style = BtnStyle.Secondary, height = 48.dp, onClick = onDismiss)
            SwanButton("Log out", Modifier.weight(1f), icon = Icons.AutoMirrored.Rounded.Logout, height = 48.dp, onClick = onLogout)
        }
    }
}
