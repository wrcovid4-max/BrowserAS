package com.thebrowser.engine.chromium

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.thebrowser.core.engine.BrowserEngine
import com.thebrowser.core.engine.EngineListener
import com.thebrowser.core.engine.EngineSession
import com.thebrowser.core.engine.EngineSecurityInfo
import com.thebrowser.core.engine.EngineSettings
import com.thebrowser.core.model.DEFAULT_PROFILE_ID

/**
 * Chromium-based rendering through Android System WebView.
 *
 * This is the real Chromium engine, but it is NOT desktop Google Chrome: no extensions,
 * no Chrome Sync, no Chrome UI, and the engine version follows whichever WebView provider
 * the device has installed.
 */
@SuppressLint("RequiresFeature")
class ChromiumEngine(private val appContext: Context) : BrowserEngine {

    override val supportsIsolatedProfiles: Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    override val supportsContentScripts: Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

    override val displayName: String
        get() {
            val pkg = runCatching { WebViewCompat.getCurrentWebViewPackage(appContext) }.getOrNull()
            return "Chromium · ${pkg?.packageName ?: "Android System WebView"} ${pkg?.versionName.orEmpty()}".trim()
        }

    /** Maps our profile id to a WebView profile name. Names are restricted, so sanitize. */
    internal fun profileName(profileId: String): String =
        if (profileId == DEFAULT_PROFILE_ID) WEBVIEW_DEFAULT_PROFILE
        else "tb_" + profileId.filter { it.isLetterOrDigit() || it == '_' }

    internal val cname by lazy { CnameChecker(appContext) }

    @Volatile private var passkeyMode: String? = null   // "browser" | "app" | "off" | "unsupported", set when a tab enables it

    /**
     * Turns on WebAuthn/passkeys for a tab through Credential Manager. Tries "browser" mode first (needs Hydrogen to be on Google's
     * privileged-browser allowlist); otherwise falls back to "app" mode, which only works for sites whose Digital Asset Links name this app.
     */
    @SuppressLint("RequiresFeature")
    internal fun configurePasskeys(settings: android.webkit.WebSettings, enabled: Boolean) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) {
            passkeyMode = "unsupported"
            return
        }
        if (!enabled) {
            runCatching {
                androidx.webkit.WebSettingsCompat.setWebAuthenticationSupport(
                    settings,
                    androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_NONE,
                )
            }
            passkeyMode = "off"
            return
        }

        // "Browser" mode lets every site use passkeys but only works once Google has approved this browser;
        // "app" mode only works for sites that name this app in their Digital Asset Links. Try browser first.
        var chosen: String? = null
        for ((name, value) in listOf(
            "browser" to androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER,
            "app" to androidx.webkit.WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_APP,
        )) {
            val ok = runCatching {
                androidx.webkit.WebSettingsCompat.setWebAuthenticationSupport(settings, value)
                androidx.webkit.WebSettingsCompat.getWebAuthenticationSupport(settings) == value
            }.getOrDefault(false)
            if (ok) { chosen = name; break }
        }
        passkeyMode = chosen ?: "off"
    }

    override fun passkeyStatus(): String = when (passkeyMode) {
        "browser" -> "On (browser mode). Passkeys work on any site."
        "app" -> "On, but limited: passkeys only work on sites that have approved Hydrogen. Working on every site needs Google's approval of Hydrogen."
        "off" -> "Off."
        "unsupported" -> "Your phone's browser engine is too old for passkeys. Update \"Android System WebView\" in the Play Store."
        else -> if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION)) "Supported. Turns on when you open a tab." else "Your phone's browser engine is too old for passkeys. Update \"Android System WebView\" in the Play Store."
    }

    private companion object { const val WEBVIEW_DEFAULT_PROFILE = "Default" }

    @SuppressLint("RequiresFeature")
    override fun securityInfo(): EngineSecurityInfo {
        val pkg = runCatching { WebViewCompat.getCurrentWebViewPackage(appContext) }.getOrNull()
        val days = pkg?.let { ((System.currentTimeMillis() - appContext.packageManager.getPackageInfo(it.packageName, 0).lastUpdateTime) / 86_400_000L).toInt() }
        val sbSupported = WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)
        var sbEnabled: Boolean? = null
        if (sbSupported) {
            // Read the real setting from a throw-away WebView instead of assuming it.
            runCatching {
                val w = android.webkit.WebView(appContext)
                sbEnabled = androidx.webkit.WebSettingsCompat.getSafeBrowsingEnabled(w.settings)
                w.destroy()
            }
        }
        return EngineSecurityInfo(
            engineName = "Chromium (built into Android)",
            engineVersion = pkg?.versionName.orEmpty(),
            engineUpdatedDaysAgo = days,
            safeBrowsingSupported = sbSupported,
            safeBrowsingEnabled = sbEnabled,
            profilesIsolated = supportsIsolatedProfiles,
            documentStartScripts = supportsContentScripts,
            webMessageListener = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER),
            notes = listOf(
                "Android's browser engine keeps web pages in separate protected areas. Apps can't change or check this.",
                "Android doesn't offer the full page separation that desktop browsers have, so Hydrogen relies on what the engine does by itself.",
                "Secure-connection rules (like HSTS and certificate logs) are applied by the engine when your Android System WebView is recent enough.",
            ),
        )
    }

    override fun createSession(
        context: Context,
        profileId: String,
        settings: EngineSettings,
        listener: EngineListener,
    ): EngineSession = ChromiumSession(context, this, profileId, settings, listener)

    private fun cookieManager(profileId: String): CookieManager =
        if (supportsIsolatedProfiles) {
            ProfileStore.getInstance().getOrCreateProfile(profileName(profileId)).cookieManager
        } else {
            CookieManager.getInstance()
        }

    override fun cookiesFor(profileId: String, url: String): String? =
        runCatching { cookieManager(profileId).getCookie(url) }.getOrNull()

    override fun clearCookies(profileId: String) {
        runCatching {
            val cm = cookieManager(profileId)
            cm.removeAllCookies(null)
            cm.flush()
        }
    }

    override fun deleteProfileData(profileId: String) {
        if (!supportsIsolatedProfiles || profileId == DEFAULT_PROFILE_ID) return
        // Throws if a WebView still uses the profile; callers destroy its sessions first.
        runCatching { ProfileStore.getInstance().deleteProfile(profileName(profileId)) }
    }

    override fun purgePrivateProfiles() {
        if (!supportsIsolatedProfiles) return
        runCatching {
            val store = ProfileStore.getInstance()
            store.allProfileNames.filter { it.startsWith("tb_private_") }.forEach { runCatching { store.deleteProfile(it) } }
        }
    }
}
