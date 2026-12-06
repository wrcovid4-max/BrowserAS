package com.thebrowser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

/** What to do with a long-pressed link. */
@Composable
fun LinkMenuDialog(vm: BrowserViewModel, url: String) {
    val context = LocalContext.current
    val canPreview = vm.state.value.settings.linkPreviews && vm.state.value.activeTab?.isPrivate != true
    AlertDialog(
        onDismissRequest = { vm.linkMenu = null },
        title = { Text(AirTrafficControl.hostOf(url)?.removePrefix("www.") ?: "Link") },
        text = {
            Column {
                Text(url, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                if (canPreview) TextButton({ vm.linkMenu = null; vm.linkPreview = url }) { Text("Preview here") }
                TextButton({ vm.linkMenu = null; vm.navigate(url, inNewTab = true) }) { Text("Open in new tab") }
                TextButton({
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Link", url))
                    vm.linkMenu = null; vm.message = "Link copied."
                }) { Text("Copy link") }
            }
        },
        confirmButton = { TextButton({ vm.linkMenu = null }) { Text("Close") } },
    )
}

/** A small window on top of the current page that shows a link, so you can look without leaving the page. */
@Composable
fun LinkPreviewOverlay(vm: BrowserViewModel, url: String) {
    val context = LocalContext.current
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
        vm.engine.createSession(context, DEFAULT_PROFILE_ID, EngineSettings(shield = shield, blockPopups = true), listener).also { holder = it; it.load(url) }
    }
    DisposableEffect(session) { onDispose { session.destroy() } }
    Dialog(onDismissRequest = { vm.linkPreview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.72f), shape = RoundedCornerShape(20.dp), tonalElevation = 6.dp) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(AirTrafficControl.hostOf(current)?.removePrefix("www.") ?: current, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    TextButton({ val u = current; vm.linkPreview = null; vm.navigate(u, inNewTab = true) }) { Text("Open as tab") }
                    IconButton({ vm.linkPreview = null }) { Icon(Icons.Default.Close, "Close preview") }
                }
                if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                block?.let { b ->
                    AlertDialog(
                        onDismissRequest = { b.back(); vm.linkPreview = null }, title = { Text(b.title) },
                        text = { Text(b.explanation + "\n\n" + b.details.joinToString("\n") { "• $it" }) },
                        confirmButton = { TextButton({ b.back(); vm.linkPreview = null }) { Text("Back to safety") } },
                        dismissButton = { if (b.proceed != null) TextButton({ val p = b.proceed; block = null; p?.invoke() }) { Text("Continue (unsafe)") } },
                    )
                }
                AndroidView(factory = { session.view }, modifier = Modifier.fillMaxSize(), onRelease = { (it.parent as? android.view.ViewGroup)?.removeView(it) })
            }
        }
    }
}
