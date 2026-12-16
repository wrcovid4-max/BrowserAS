package com.thebrowser

import com.thebrowser.ui.PageLoadBar
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.engine.EngineListener
import com.thebrowser.core.engine.EngineSession
import com.thebrowser.core.engine.EngineSettings
import com.thebrowser.core.shield.FilterEngine
import com.thebrowser.core.shield.SecurityBlock
import com.thebrowser.core.shield.ShieldConfig
import com.thebrowser.core.shield.ShieldEventKind
import com.thebrowser.core.util.UrlResolver

/**
 * A totally separate Private window: its own Android task (shows as its own card in Recents / its own
 * multi-window pane), its own throw-away browser profile, and its own start page that shows no recents.
 * Nothing from it touches the main browser's tabs, history, bookmarks or saved state. Closing the
 * window destroys the page and erases the profile (cookies, storage, cache).
 */
class PrivateWindowActivity : ComponentActivity() {
    private var session: EngineSession? = null
    private var profileId: String = ""

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keeps the page out of screenshots and the Recents preview.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        val container = (application as TheBrowserApp).container
        if (!container.engine.supportsIsolatedProfiles) {
            android.widget.Toast.makeText(this, "Private windows need a newer \"Android System WebView\". Please update it in the Play Store.", android.widget.Toast.LENGTH_LONG).show()
            finish(); return
        }
        profileId = "private_win_" + java.util.UUID.randomUUID().toString().replace("-", "_")
        val settings = container.stateStore.loadState().settings
        var url by mutableStateOf("")
        var progress by mutableIntStateOf(0)
        var canBack by mutableStateOf(false)
        var block by mutableStateOf<SecurityBlock?>(null)

        val listener = object : EngineListener {
            override fun onUrlChanged(url2: String) { url = url2 }
            override fun onTitleChanged(title: String) {}
            override fun onProgress(percent: Int) { progress = percent }
            override fun onNavState(canGoBack: Boolean, canGoForward: Boolean) { canBack = canGoBack }
            override fun onPageFinished(url: String, title: String) {}
            override fun onOpenInNewTab(url: String) { session?.load(url) }
            override fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?) {}
            override fun onPermissionRequest(origin: String, kinds: Set<String>, decide: (Boolean) -> Unit) = decide(false)
            override fun onFileChooser(intent: Intent, complete: (Int, Intent?) -> Unit) = complete(RESULT_CANCELED, null)
            override fun onCustomView(view: View?, onHidden: (() -> Unit)?) {}
            override fun onPageCommitted(url: String) { block = null }
            override fun onShieldEvent(kind: ShieldEventKind, host: String) {}
            override fun onSecurityBlock(b: SecurityBlock) { block = b }
            override fun onCredentialSubmitted(origin: String, username: String, password: String) {} // never saved from a Private window
        }
        val sh = settings.shield
        val shield = ShieldConfig(sh.enabled, sh.effective(), sh.httpsMode, sh.webRtc, sh.gpc, sh.dnt, sh.siteOff.toSet(), FilterEngine(), java.util.UUID.randomUUID().toString(), isPrivate = true)
        val s = container.engine.createSession(this, profileId, EngineSettings(shield = shield, blockPopups = true), listener)
        session = s
        val searchEngine = settings.searchEngine

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    var input by remember { mutableStateOf("") }
                    fun go() { val q = input.trim(); if (q.isNotEmpty()) { s.load(UrlResolver.resolve(q, searchEngine)); input = "" } }
                    BackHandler(enabled = url.isNotBlank()) { if (canBack) s.goBack() else { url = ""; canBack = false } }
                    Column(Modifier.safeDrawingPadding()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton({ finish() }) { Icon(Icons.Default.Close, "Close private window") }
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(" Private", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            OutlinedTextField(
                                input, { input = it }, Modifier.weight(1f).padding(horizontal = 8.dp), singleLine = true,
                                placeholder = { Text(if (url.isBlank()) "Search" else (AirTrafficControl.hostOf(url)?.removePrefix("www.") ?: url), maxLines = 1) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri),
                                keyboardActions = KeyboardActions(onGo = { go() }),
                            )
                        }
                        if (progress in 1..99) PageLoadBar(progress / 100f, color = com.thebrowser.ui.progressBarColorOf(settings.progressBarColor))
                        block?.let { b ->
                            AlertDialog(
                                onDismissRequest = { b.back() }, title = { Text(b.title) },
                                text = { Text(b.explanation + "\n\n" + b.details.joinToString("\n") { "• $it" }) },
                                confirmButton = { TextButton({ b.back() }) { Text("Back to safety") } },
                                dismissButton = { if (b.proceed != null) TextButton({ val p = b.proceed; block = null; p?.invoke() }) { Text("Continue (unsafe)") } },
                            )
                        }
                        Box(Modifier.fillMaxSize()) {
                            AndroidView(factory = { s.view }, modifier = Modifier.fillMaxSize(), onRelease = { (it.parent as? android.view.ViewGroup)?.removeView(it) })
                            if (url.isBlank()) PrivateHome()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        session?.destroy()
        if (profileId.isNotEmpty()) (application as TheBrowserApp).container.engine.deleteProfileData(profileId)
        super.onDestroy()
    }
}

/** The start page of a Private window: no recents, no favourites, no suggestions, just what Private means. */
@Composable
private fun PrivateHome() {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Lock, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))
        Text("Private Tab", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "This is a separate window that doesn't remember what you do.\n\n" +
                "When you close it, its history, cookies, site data and anything you typed are erased from this phone. " +
                "Your normal tabs aren't shown here and aren't affected, and nothing from this window shows up in them.\n\n" +
                "Private doesn't mean invisible: the websites you visit, your network, your employer or school, and your internet provider can still see your activity. " +
                "Files you download stay on your phone.",
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        )
    }
}
