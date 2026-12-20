package com.thebrowser.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.features.PlaybackSpeed

/** Small floating controls for the media on the current page: play/pause, back/forward 10 s, and playback speed (the same list used everywhere). */
@Composable
fun MiniPlayerBar(vm: BrowserViewModel, modifier: Modifier = Modifier) {
    val m = vm.media ?: return
    if (vm.customView != null || vm.tabSwitcherOpen) return
    val speed = PlaybackSpeed.clamp(m.speed)
    Surface(modifier.widthIn(max = 480.dp).fillMaxWidth(), shape = RoundedCornerShape(HRadius.card), tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.padding(horizontal = HSpace.x2, vertical = HSpace.x1)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.title.ifBlank { "Playing on this page" }, Modifier.weight(1f).padding(start = HSpace.x2), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                TextButton({ vm.cyclePlaybackSpeed() }) { Text(PlaybackSpeed.label(speed)) }
            }
            LinearProgressIndicator(progress = { m.fraction }, Modifier.fillMaxWidth().padding(horizontal = HSpace.x2))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.mediaSeek(-10) }) { Icon(Icons.Default.Replay10, "Back 10 seconds") }
                IconButton({ vm.mediaToggle() }) { Icon(if (m.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (m.playing) "Pause" else "Play") }
                IconButton({ vm.mediaSeek(10) }) { Icon(Icons.Default.Forward10, "Forward 10 seconds") }
            }
        }
    }
}
