package com.shankumar.swan.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem as ExoItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.shankumar.swan.data.Instagram
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind

@Composable
fun PreviewDialog(item: MediaItem, save: SaveState, onSave: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))) {
            if (item.kind == MediaKind.VIDEO && Instagram.isCdnUrl(item.url)) VideoPlayer(item.url, Modifier.fillMaxSize())
            else AsyncImage(model = item.url, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())

            Box(
                Modifier.align(Alignment.TopEnd).padding(insets).padding(14.dp).size(46.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape).squishClickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }

            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(insets).padding(20.dp)) {
                when (save) {
                    SaveState.Done -> Row(Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF5CF2B4))
                        Spacer(Modifier.size(8.dp))
                        Text("Saved to your gallery", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    is SaveState.Running -> ClayProgress(save.progress, Modifier.padding(vertical = 22.dp))
                    else -> ClayButton("Save to gallery", Modifier.fillMaxWidth(), icon = Icons.Rounded.Download, onClick = onSave)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(url: String, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(ExoItem.fromUri(url))
            repeatMode = ExoPlayer.REPEAT_MODE_ONE
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { ctx -> PlayerView(ctx).apply { this.player = player; setShowNextButton(false); setShowPreviousButton(false) } },
        modifier = modifier,
    )
}
