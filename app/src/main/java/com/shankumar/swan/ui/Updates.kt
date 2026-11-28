package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shankumar.swan.R
import com.shankumar.swan.data.UpdateInfo
import com.shankumar.swan.data.Updater
import dev.chrisbanes.haze.HazeState

/** The info for whichever update the state is about, if any. */
val UpdateState.info: UpdateInfo?
    get() = when (this) {
        is UpdateState.Available -> info
        is UpdateState.Downloading -> info
        is UpdateState.Ready -> info
        is UpdateState.Failed -> info
        else -> null
    }

/** Release notes as short plain lines: headings dropped, list dashes turned into bullets. */
private fun notesPreview(notes: String, max: Int): String =
    notes.lines().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { if (it.startsWith("- ") || it.startsWith("* ")) "• " + it.drop(2) else it }
        .map { it.replace("**", "").replace("`", "") }
        .take(max)
        .joinToString("\n")

private fun mb(bytes: Long) = if (bytes <= 0) "" else " · %.1f MB".format(bytes / 1_048_576.0)

@Composable
fun UpdateBanner(haze: HazeState, update: UpdateState, vm: MainViewModel) {
    val p = LocalPalette.current
    val info = update.info ?: return
    GlassPanel(haze, Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClaySurface(shape = RoundedCornerShape(15.dp), fill = p.accent, depth = 10.dp) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = p.onAccent, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Swan ${info.version} is available", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("You have ${Updater.currentVersion}${mb(info.size)}", color = p.inkDim, fontSize = 13.sp)
                }
            }
            val preview = notesPreview(info.notes, 3)
            if (preview.isNotEmpty() && update is UpdateState.Available) {
                Spacer(Modifier.height(12.dp))
                Text(preview, color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(16.dp))
            UpdateActions(update, vm, onLater = vm::hideUpdateBanner)
        }
    }
}

/** The buttons / progress for the current update step; shared by the banner and the dialog. */
@Composable
private fun UpdateActions(update: UpdateState, vm: MainViewModel, onLater: (() -> Unit)?) {
    val p = LocalPalette.current
    AnimatedContent(
        targetState = update,
        contentKey = { it::class },
        transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.7f))) togetherWith fadeOut(tween(120)) },
        label = "updateActions",
    ) { u ->
        when (u) {
            is UpdateState.Available -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (onLater != null) ClayButton("Later", Modifier.weight(1f), primary = false, height = 50.dp, onClick = onLater)
                ClayButton("Download & install", Modifier.weight(2f), icon = Icons.Rounded.Download, height = 50.dp, onClick = vm::downloadUpdate)
            }
            is UpdateState.Downloading -> Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Downloading… ${(u.progress * 100).toInt()}%", color = p.inkDim, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("Cancel", color = p.inkFaint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).squishClickable(haptic = false, onClick = vm::cancelUpdateDownload).padding(8.dp))
                }
                Spacer(Modifier.height(6.dp))
                ClayProgress(u.progress)
            }
            is UpdateState.Ready -> Column {
                if (u.needsPermission) {
                    Text(
                        "Android needs your OK once: turn on \"Allow from this source\" for Swan, then come back. The install continues automatically.",
                        color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ClayButton("Open settings", Modifier.weight(1f), icon = Icons.Rounded.Settings, primary = false, height = 50.dp,
                            onClick = vm::installUpdate)
                    }
                } else {
                    ClayButton("Install update", Modifier.fillMaxWidth(), icon = Icons.Rounded.InstallMobile, height = 50.dp, onClick = vm::installUpdate)
                }
            }
            is UpdateState.Failed -> Column {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = p.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(u.message, color = p.ink, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(12.dp))
                ClayButton("Try again", Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh, primary = false, height = 50.dp,
                    onClick = { if (u.info != null) vm.downloadUpdate() else vm.checkForUpdates(manual = true) })
            }
            else -> Spacer(Modifier.height(0.dp))
        }
    }
}

@Composable
fun AboutDialog(update: UpdateState, vm: MainViewModel, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        ClaySurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), depth = 18.dp) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ClaySurface(shape = RoundedCornerShape(22.dp), fill = SolidColor(Charcoal), depth = 12.dp) {
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        Image(painterResource(R.drawable.logo_mark), null, Modifier.size(46.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Swan", color = p.ink, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                Text("Version ${Updater.currentVersion}", color = p.inkDim, fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))

                when (update) {
                    UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate -> {
                        if (update == UpdateState.UpToDate) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = p.ok, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("You're on the latest version", color = p.ok, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                        ClayButton("Check for updates", Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh, height = 50.dp,
                            loading = update == UpdateState.Checking, onClick = { vm.checkForUpdates(manual = true) })
                    }
                    else -> {
                        update.info?.let { info ->
                            Text("Version ${info.version} is available${mb(info.size)}", color = p.ink, fontWeight = FontWeight.Bold,
                                fontSize = 15.sp, textAlign = TextAlign.Center)
                            val notes = notesPreview(info.notes, 6)
                            if (notes.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(notes, color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        UpdateActions(update, vm, onLater = null)
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "View all releases", color = p.inkDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).squishClickable(haptic = false) { Updater.openReleasesPage(context) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}
