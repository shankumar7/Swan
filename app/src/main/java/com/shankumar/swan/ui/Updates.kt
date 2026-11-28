package com.shankumar.swan.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shankumar.swan.data.UpdateInfo
import com.shankumar.swan.data.Updater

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
fun UpdateBanner(update: UpdateState, vm: MainViewModel) {
    val p = LocalPalette.current
    val info = update.info ?: return
    SwanCard(Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.background(p.surface3, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(p.ok, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text("Update available", color = p.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${Updater.currentVersion} → ${info.version}", color = p.ink, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, letterSpacing = (-0.3).sp)
                    Text(mb(info.size), color = p.inkDim, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
                }
            }
            Box(Modifier.size(34.dp).background(p.surface2, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = p.inkDim, modifier = Modifier.size(18.dp))
            }
        }
        val preview = notesPreview(info.notes, 3)
        if (preview.isNotEmpty() && update is UpdateState.Available) {
            Spacer(Modifier.height(12.dp))
            Text(preview, color = p.inkDim, fontSize = 13.sp, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(16.dp))
        UpdateActions(update, vm, onLater = vm::hideUpdateBanner)
    }
}

/** The buttons / progress for the current update step; shared by the banner and the dialog. */
@Composable
private fun UpdateActions(update: UpdateState, vm: MainViewModel, onLater: (() -> Unit)?) {
    val p = LocalPalette.current
    AnimatedContent(
        targetState = update,
        contentKey = { it::class },
        transitionSpec = { (fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.85f))) togetherWith fadeOut(tween(100)) },
        label = "updateActions",
    ) { u ->
        when (u) {
            is UpdateState.Available -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onLater != null) SwanButton("Later", style = BtnStyle.Secondary, height = 42.dp, onClick = onLater)
                SwanButton("Download & install", Modifier.weight(1f), icon = Icons.Rounded.Download, height = 42.dp, onClick = vm::downloadUpdate)
            }
            is UpdateState.Downloading -> Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(Modifier.size(15.dp), color = p.ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Downloading update…", color = p.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text("Cancel", color = p.inkDim, fontSize = 12.5.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(CircleShape).pressable(haptic = false, onClick = vm::cancelUpdateDownload).padding(horizontal = 8.dp, vertical = 6.dp))
                }
                Spacer(Modifier.height(8.dp))
                ThinProgress(u.progress)
                Spacer(Modifier.height(6.dp))
                Row {
                    val total = u.info.size / 1_048_576.0
                    Text(if (total > 0) "%.1f / %.1f MB".format(total * u.progress, total) else "", color = p.inkDim, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("${(u.progress * 100).toInt()}%", color = p.ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            is UpdateState.Ready -> Column {
                if (u.needsPermission) {
                    Text(
                        "Android needs your OK once: turn on \"Allow from this source\" for Swan, then come back. The install continues automatically.",
                        color = p.inkDim, fontSize = 13.sp, lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    SwanButton("Open settings", Modifier.fillMaxWidth(), icon = Icons.Rounded.Settings, style = BtnStyle.Secondary, height = 46.dp,
                        onClick = vm::installUpdate)
                } else {
                    SwanButton("Install update", Modifier.fillMaxWidth(), icon = Icons.Rounded.InstallMobile, height = 46.dp, onClick = vm::installUpdate)
                }
            }
            is UpdateState.Failed -> Column {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = p.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(u.message, color = p.ink, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(12.dp))
                SwanButton("Try again", Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh, style = BtnStyle.Secondary, height = 46.dp,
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
    SwanDialog(onDismiss) {
        LogoMark(size = 72)
        Spacer(Modifier.height(14.dp))
        Text("Swan", color = p.ink, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp)
        Text("Version ${Updater.currentVersion}", color = p.inkDim, fontSize = 12.5.sp)
        Spacer(Modifier.height(6.dp))
        Text("A personal gallery saver for Instagram", color = p.inkDim, fontSize = 13.5.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))

        when (update) {
            UpdateState.Idle, UpdateState.Checking, UpdateState.UpToDate -> {
                if (update == UpdateState.UpToDate) {
                    Row(
                        Modifier.fillMaxWidth().background(p.okSoft, RoundedCornerShape(10.dp)).padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = p.okText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("You're on the latest version", color = p.okText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                SwanButton("Check for updates", Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh, height = 48.dp,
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

        Spacer(Modifier.height(10.dp))
        Text(
            "View all releases on GitHub ↗", color = p.inkDim, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clip(CircleShape).pressable(haptic = false) { Updater.openReleasesPage(context) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
