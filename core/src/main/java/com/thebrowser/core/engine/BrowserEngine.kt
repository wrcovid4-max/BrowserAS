package com.thebrowser.core.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import com.thebrowser.core.shield.SecurityBlock
import com.thebrowser.core.shield.ShieldConfig
import com.thebrowser.core.shield.ShieldEventKind

/** A content script to run in pages whose origin matches [originRules] (WebView origin-rule syntax). */
data class ContentScript(val extensionId: String, val js: String, val originRules: Set<String>)

/** Callbacks from an engine session. All calls happen on the main thread. */
interface EngineListener {
    fun onUrlChanged(url: String)
    fun onTitleChanged(title: String)
    fun onProgress(percent: Int)
    fun onNavState(canGoBack: Boolean, canGoForward: Boolean)
    fun onPageFinished(url: String, title: String)
    fun onOpenInNewTab(url: String)
    fun onOpenExternal(url: String) {}

    /** The person tapped a link to another website. Return true if it is being dealt with outside the page (another app, or a question). */
    fun onAppLink(url: String): Boolean = false
    fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?)

    /** kinds: "camera", "microphone", "location". Call [decide] exactly once. */
    fun onPermissionRequest(origin: String, kinds: Set<String>, decide: (Boolean) -> Unit)

    /** Launch [intent] for a result and report it through [complete]. */
    fun onFileChooser(intent: Intent, complete: (resultCode: Int, data: Intent?) -> Unit)

    /** Fullscreen video. [view] null means leave fullscreen. */
    fun onCustomView(view: View?, onHidden: (() -> Unit)?)

    /** A top-level navigation began: per-page counters reset. */
    fun onPageCommitted(url: String)

    /** The engine really did something (blocked a request, rewrote a URL, altered an API result…). */
    fun onShieldEvent(kind: ShieldEventKind, host: String)

    /** Engines that see many events per second send them in one batch so the UI updates once, not per request. */
    fun onShieldEvents(events: List<Pair<ShieldEventKind, String>>) { events.forEach { onShieldEvent(it.first, it.second) } }

    /** A full-page warning must be shown (certificate, Safe Browsing, HTTPS-only, lookalike, redirect chain). */
    fun onSecurityBlock(block: SecurityBlock)

    /** A login form was submitted (main frame only). Never log the arguments. */
    fun onCredentialSubmitted(origin: String, username: String, password: String)

    /** The user long-pressed a link (engines that can tell). */
    fun onLinkLongPress(url: String) {}

    /** The user long-pressed a picture that is not a link. */
    fun onImageLongPress(url: String) {}

    /** Google Docs focus mode: the page says typing started (true) or the user asked for the toolbar back (false). */
    fun onDocsTyping(typing: Boolean) {}
}

data class EngineSettings(
    val shield: ShieldConfig,
    val blockPopups: Boolean = true,
    val contentScripts: List<ContentScript> = emptyList(),
    val passkeys: Boolean = true,
    /** Ask the engine to darken pages that have no dark theme of their own. */
    val forceDark: Boolean = false,
    /** Default text zoom for every site, in percent (100 = normal). */
    val textZoom: Int = 100,
)

/** What the engine can honestly report about its own protections. Unknowns are null, never guessed. */
data class EngineSecurityInfo(
    val engineName: String,
    val engineVersion: String,
    val engineUpdatedDaysAgo: Int?,
    val safeBrowsingSupported: Boolean,
    val safeBrowsingEnabled: Boolean?,
    val profilesIsolated: Boolean,
    val documentStartScripts: Boolean,
    val webMessageListener: Boolean,
    val notes: List<String>,
)

interface EngineSession {
    val view: View
    val canGoBack: Boolean
    val canGoForward: Boolean
    fun load(url: String)
    fun goBack()
    fun goForward()
    fun reload()
    fun stop()
    fun evaluate(js: String, callback: (String?) -> Unit)
    fun findAll(query: String)
    fun findNext(forward: Boolean)
    fun clearFind()
    fun print(jobName: String)
    fun updateShield(config: ShieldConfig)
    /** Scales text on every page (percent). Engines that cannot do this leave it as is. */
    fun setTextZoom(percent: Int) {}
    fun fillCredential(user: String, pass: String, callback: (Boolean) -> Unit)
    fun snapshot(maxWidth: Int): Bitmap?
    fun pause()
    fun resume()
    fun destroy()
}

/**
 * Rendering-engine abstraction. The UI only talks to this interface, so another engine can be
 * added later without touching UI code.
 */
interface BrowserEngine {
    /** Shown in the UI, e.g. "Chromium · com.google.android.webview 131.0". */
    val displayName: String

    /** True when the engine can give each Profile genuinely separate cookies/storage. */
    val supportsIsolatedProfiles: Boolean

    /** True when the engine can run injected document-start scripts (needed for extensions). */
    val supportsContentScripts: Boolean

    fun securityInfo(): EngineSecurityInfo

    /** Plain-language passkey (WebAuthn) status for Settings. */
    fun passkeyStatus(): String = "Not available with this engine."

    fun createSession(context: Context, profileId: String, settings: EngineSettings, listener: EngineListener): EngineSession
    fun cookiesFor(profileId: String, url: String): String?
    fun clearCookies(profileId: String)
    fun deleteProfileData(profileId: String)

    /** Removes leftover private-browsing profiles (e.g. after a crash). Call at startup, before any session exists. */
    fun purgePrivateProfiles()
}
