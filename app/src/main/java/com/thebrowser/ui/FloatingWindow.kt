package com.thebrowser.ui

import android.content.Intent
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.engine.EngineListener
import com.thebrowser.core.engine.EngineSession
import com.thebrowser.core.engine.EngineSettings
import com.thebrowser.core.model.DEFAULT_PROFILE_ID
import com.thebrowser.core.shield.FilterEngine
import com.thebrowser.core.shield.SecurityBlock
import com.thebrowser.core.shield.ShieldConfig
import com.thebrowser.core.shield.ShieldEventKind
import kotlin.math.roundToInt

/**
 * A small window that floats over the browser. Drag it by the title bar, resize it with the corner handle, and
 * press "Open as tab" to turn it into a normal tab. The page behind it stays usable.
 */
@Composable
fun FloatingWindow(vm: BrowserViewModel, url: String) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenW = LocalConfiguration.current.screenWidthDp.toFloat()
    val screenH = LocalConfiguration.current.screenHeightDp.toFloat()
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset(with(density) { 24.dp.toPx() }, with(density) { 180.dp.toPx() })) }
    var wDp by remember { mutableFloatStateOf(minOf(300f, screenW - 32f)) }
    var hDp by remember { mutableFloatStateOf(minOf(400f, screenH * 0.55f)) }
    var progress by remember { mutableIntStateOf(0) }
    var current by remember { mutableStateOf(url) }
    var block by remember { mutableStateOf<SecurityBlock?>(null) }
    var holder by remember { mutableStateOf<EngineSession?>(null) }

    val session = remember(url) {
        val listener = object : EngineListener {
            override fun onUrlChanged(url: String) { current = url }
            override fun onTitleChanged(title: String) {}
            override fun onProgress(percent: Int) { progress = percent }
            override fun onNavState(canGoBack: Boolean, canGoForward: Boolean) {}
            override fun onPageFinished(url: String, title: String) {}
            override fun onOpenInNewTab(url: String) { holder?.load(url) }
            override fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?) {}
            override fun onPermissionRequest(origin: String, kinds: Set<String>, decide: (Boolean) -> Unit) = decide(false)
            override fun onFileChooser(intent: Intent, complete: (Int, Intent?) -> Unit) = complete(android.app.Activity.RESULT_CANCELED, null)
            override fun onCustomView(view: View?, onHidden: (() -> Unit)?) {}
            override fun onPageCommitted(url: String) { block = null }
            override fun onShieldEvent(kind: ShieldEventKind, host: String) {}
            override fun onSecurityBlock(b: SecurityBlock) { block = b }
            override fun onCredentialSubmitted(origin: String, username: String, password: String) {}
        }
        val sh = vm.state.value.settings.shield
        val shield = ShieldConfig(sh.enabled, sh.effective(), sh.httpsMode, sh.webRtc, sh.gpc, sh.dnt, sh.siteOff.toSet(), FilterEngine(), java.util.UUID.randomUUID().toString(), isPrivate = false)
        vm.engine.createSession(context, DEFAULT_PROFILE_ID, EngineSettings(shield = shield, blockPopups = true, forceDark = vm.state.value.settings.forceDarkWeb), listener).also { holder = it; it.load(url) }
    }
    DisposableEffect(session) { onDispose { session.destroy() } }

    Box(Modifier.fillMaxSize()) { // lets touches outside the window reach the page behind it
        Surface(
            modifier = Modifier
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .size(wDp.dp, hDp.dp),
            shape = RoundedCornerShape(16.dp), tonalElevation = 8.dp, shadowElevation = 18.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primaryContainer)
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val maxX = with(density) { (screenW - wDp).dp.toPx() }
                                val maxY = with(density) { (screenH - 56f).dp.toPx() }
                                offset = androidx.compose.ui.geometry.Offset((offset.x + drag.x).coerceIn(0f, maxX.coerceAtLeast(0f)), (offset.y + drag.y).coerceIn(0f, maxY))
                            }
                        }
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(AirTrafficControl.hostOf(current)?.removePrefix("www.") ?: current, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    TextButton({ val u = current; vm.floating = null; vm.navigate(u, inNewTab = true) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Open as tab", fontSize = 12.sp, maxLines = 1, softWrap = false) }
                    IconButton({ vm.floating = null }, Modifier.size(36.dp)) { Icon(Icons.Default.Close, "Close small window", Modifier.size(18.dp)) }
                }
                if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                block?.let { b ->
                    AlertDialog(
                        onDismissRequest = { b.back(); vm.floating = null }, title = { Text(b.title) },
                        text = { Text(b.explanation + "\n\n" + b.details.joinToString("\n") { "• $it" }) },
                        confirmButton = { TextButton({ b.back(); vm.floating = null }) { Text("Back to safety") } },
                        dismissButton = { if (b.proceed != null) TextButton({ val p = b.proceed; block = null; p?.invoke() }) { Text("Continue (unsafe)") } },
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(factory = { session.view }, modifier = Modifier.fillMaxSize(), onRelease = { (it.parent as? android.view.ViewGroup)?.removeView(it) })
                    // corner handle: drag to resize
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(36.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    wDp = (wDp + drag.x / density.density).coerceIn(200f, screenW - 8f)
                                    hDp = (hDp + drag.y / density.density).coerceIn(180f, screenH - 80f)
                                }
                            },
                        contentAlignment = Alignment.BottomEnd,
                    ) { Text("◢", Modifier.padding(6.dp), fontSize = 16.sp, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    }
}
