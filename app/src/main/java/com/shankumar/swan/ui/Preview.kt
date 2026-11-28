package com.shankumar.swan.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.shankumar.swan.data.LinkKind
import com.shankumar.swan.data.MediaItem
import com.shankumar.swan.data.MediaKind

private val Ink = Color(0xFFF4F4F2)
private val InkDim = Color(0xFFA3A6AC)
private val Panel = Color(0xFF1F2124)

/** Full-screen photo / video preview, always dark. */
@Composable
fun PreviewDialog(
    item: MediaItem,
    index: Int,
    total: Int,
    kind: LinkKind,
    sourceLink: String,
    save: SaveState,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        Column(Modifier.fillMaxSize().background(Color(0xFF080A0D)).padding(insets).padding(horizontal = 20.dp, vertical = 12.dp)) {
            // Top: position pill and close.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.background(Panel, CircleShape).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(Color(0xFF86F9B5), CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        (if (total > 1) "${index + 1} of $total · " else "") + if (item.kind == MediaKind.VIDEO) "Video" else kind.label,
                        color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(40.dp).background(Panel, CircleShape).pressable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, "Close", tint = Ink, modifier = Modifier.size(20.dp)) }
            }
            if (item.width > 0) {
                Text(
                    listOfNotNull("${item.width} × ${item.height}", item.durationSec?.let { "%d:%02d".format(it / 60, it % 60) }).joinToString(" · "),
                    color = InkDim, fontSize = 11.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
                )
            }

            // Media.
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Panel)) {
                    if (item.kind == MediaKind.VIDEO && Instagram.isCdnUrl(item.url)) VideoPlayer(item.url, Modifier.fillMaxSize())
                    else AsyncImage(model = item.url, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }

            // Actions.
            when (save) {
                SaveState.Done -> Row(
                    Modifier.fillMaxWidth().height(52.dp).background(Panel, RoundedCornerShape(14.dp)),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(22.dp).background(Color(0xFF002714), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Folder, null, tint = Color(0xFF86F9B5), modifier = Modifier.size(13.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(if (item.kind == MediaKind.VIDEO) "Saved to Movies/Swan" else "Saved to Pictures/Swan", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                is SaveState.Running -> Column(Modifier.fillMaxWidth().height(52.dp), verticalArrangement = Arrangement.Center) {
                    Text("Saving… ${(save.progress * 100).toInt()}%", color = InkDim, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xFF2C2E32))) {
                        Box(Modifier.fillMaxWidth(save.progress.coerceIn(0.03f, 1f)).height(6.dp).clip(CircleShape).background(Ink))
                    }
                }
                else -> Box(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Ink).pressable(onClick = onSave),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Download, null, tint = Charcoal, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (save == SaveState.Failed) "Try again" else "Save to gallery", color = Charcoal, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DarkAction(Icons.Rounded.Share, "Share", Modifier.weight(1f)) {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sourceLink)
                    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                DarkAction(Icons.Rounded.Link, "Copy link", Modifier.weight(1f)) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Instagram link", sourceLink))
                    onToast("Copied link")
                }
            }
        }
    }
}

@Composable
private fun DarkAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(42.dp).clip(RoundedCornerShape(12.dp)).background(Panel).pressable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Ink, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
