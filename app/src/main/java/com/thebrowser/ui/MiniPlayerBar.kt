package com.thebrowser.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import kotlin.math.abs
import kotlin.math.roundToInt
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
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    // Swipe it sideways or downwards to put it away.
    val swipe = Modifier
        .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = {
                    if (abs(dragX) > 96.dp.toPx() || dragY > 48.dp.toPx()) vm.dismissMedia()
                    dragX = 0f; dragY = 0f
                },
                onDragCancel = { dragX = 0f; dragY = 0f },
            ) { change, amount ->
                change.consume()
                dragX += amount.x
                dragY = (dragY + amount.y).coerceAtLeast(0f)
            }
        }
    Surface(modifier.then(swipe).widthIn(max = 480.dp).fillMaxWidth(), shape = RoundedCornerShape(HRadius.card), tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.padding(horizontal = HSpace.x2, vertical = HSpace.x1)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.title.ifBlank { "Playing on this page" }, Modifier.weight(1f).padding(start = HSpace.x2), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                TextButton({ vm.cyclePlaybackSpeed() }) { Text(PlaybackSpeed.label(speed)) }
                IconButton({ vm.dismissMedia() }) { Icon(Icons.Default.Close, "Close player") }
            }
            LinearProgressIndicator(progress = { m.fraction }, Modifier.fillMaxWidth().padding(horizontal = HSpace.x2))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextButton({ vm.mediaSeek(-10) }) { Text("−10 s") }
                IconButton({ vm.mediaToggle() }) { if (m.playing) Text("❚❚", fontSize = 18.sp) else Icon(Icons.Default.PlayArrow, "Play") }
                TextButton({ vm.mediaSeek(10) }) { Text("+10 s") }
            }
            TextButton({ vm.turnOffMiniPlayer() }, Modifier.align(Alignment.CenterHorizontally)) { Text("Turn off player on all sites") }
        }
    }
}
