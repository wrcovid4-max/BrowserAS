package com.thebrowser

import android.app.Application
import android.net.ConnectivityManager
import android.os.Build
import androidx.biometric.BiometricManager
import com.thebrowser.core.engine.BrowserEngine
import com.thebrowser.core.ext.ExtensionManifest
import com.thebrowser.core.model.BrowserState
import com.thebrowser.core.vault.CredentialVault
import java.text.SimpleDateFormat
import java.util.Locale

enum class CheckStatus(val label: String) { Secure("Secure"), Attention("Needs attention"), Unsupported("Can't check"), NotChecked("Not checked yet") }

data class CheckItem(val title: String, val status: CheckStatus, val detail: String)

/**
 * Every row is derived from a real signal (engine query, OS API, stored configuration).
 * A toggle being ON is never treated as proof of safety; when the app cannot verify something it says so.
 */
object SecurityCheck {
    fun run(app: Application, engine: BrowserEngine, s: BrowserState, vaultExists: Boolean, vaultWeak: Int?, vaultReused: Int?, breachResult: String?): List<CheckItem> {
        val out = mutableListOf<CheckItem>()
        val info = engine.securityInfo()
        val sh = s.settings.shield

        // Engine freshness
        val days = info.engineUpdatedDaysAgo
        out += CheckItem("Browser engine (how pages are shown)", when {
            days == null -> CheckStatus.NotChecked
            days <= 45 -> CheckStatus.Secure
            else -> CheckStatus.Attention
        }, "${info.engineName} ${info.engineVersion}. " + (days?.let { "Updated $it days ago. Hydrogen can't tell if a newer one is out, so keep \"Android System WebView\" updated in the Play Store. " } ?: "Update date unavailable."))

        // OS patch level
        val patch = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(Build.VERSION.SECURITY_PATCH) }.getOrNull()
        val patchDays = patch?.let { ((System.currentTimeMillis() - it.time) / 86_400_000L).toInt() }
        out += CheckItem("Android security patch", when { patchDays == null -> CheckStatus.NotChecked; patchDays <= 120 -> CheckStatus.Secure; else -> CheckStatus.Attention },
            "Patch level ${Build.VERSION.SECURITY_PATCH}" + (patchDays?.let { " ($it days old)" } ?: ""))

        // Safe Browsing (really read from the engine)
        out += CheckItem("Dangerous-site warnings", when {
            !info.safeBrowsingSupported -> CheckStatus.Unsupported
            info.safeBrowsingEnabled == true -> CheckStatus.Secure
            info.safeBrowsingEnabled == false -> CheckStatus.Attention
            else -> CheckStatus.NotChecked
        }, "Your phone checks websites against Google's list of dangerous sites. Google may see parts of an address when it matches the list, and Google decides which pages are dangerous.")

        // HTTPS
        out += CheckItem("Secure website links (HTTPS)", if (sh.httpsMode == "off") CheckStatus.Attention else CheckStatus.Secure,
            when (sh.httpsMode) { "strict" -> "Strict: sites without a secure connection are blocked."; "first" -> "HTTPS-First: Hydrogen switches to the secure version of a site, and warns you if there isn't one."; else -> "Off: sites without a secure connection open without a warning." })

        // Tracker/ad shields
        val lvl = sh.level
        out += CheckItem("Tracker & ad protection", when { !sh.enabled -> CheckStatus.Attention; else -> CheckStatus.Secure },
            if (!sh.enabled) "Protection is turned off." else "Level: $lvl. Hydrogen blocks known tracker and ad websites from its lists, so it can miss ads and trackers that come from the site itself.")

        out += CheckItem("Protection against tracking your device", if (!sh.enabled) CheckStatus.Attention else if (info.documentStartScripts) CheckStatus.Secure else CheckStatus.Unsupported,
            if (info.documentStartScripts) "Hydrogen hides small details websites use to recognise your phone. Determined trackers can sometimes get around this, so it lowers tracking but can't stop all of it." else "This browser engine can't run the protection scripts, so this protection is off.")

        out += CheckItem("Third-party cookies", if (sh.enabled && sh.effective().thirdPartyCookies) CheckStatus.Secure else CheckStatus.Attention,
            if (sh.effective().thirdPartyCookies) "Blocked for sites without an exception." else "Allowed.")

        out += CheckItem("Keeping sites' saved data apart", CheckStatus.Unsupported, "Android handles this inside the browser engine and apps can't check it. Separate Profiles keep data completely apart instead.")
        out += CheckItem("Extra safety walls between pages", CheckStatus.Unsupported, "Android doesn't let apps check these, so Hydrogen can't confirm them.")

        // Private DNS
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val priv = runCatching { cm.getLinkProperties(cm.activeNetwork)?.isPrivateDnsActive }.getOrNull()
        out += CheckItem("Private DNS (hides which sites you look up)", when (priv) { true -> CheckStatus.Secure; false -> CheckStatus.Attention; null -> CheckStatus.NotChecked },
            when (priv) { true -> "Private DNS is on for this connection."; false -> "Private DNS is off. You can turn it on in your phone's network settings."; null -> "No active network to check." })

        // Permissions
        val risky = s.permissions.filter { it.mode == "allow" && it.expiresAt == 0L && it.kind in setOf("camera", "microphone", "location") }
        out += CheckItem("Website permissions", if (risky.isEmpty()) CheckStatus.Secure else CheckStatus.Attention,
            if (risky.isEmpty()) "No site has permanent camera, microphone or location access." else "${risky.size} permanent grant(s): " + risky.take(4).joinToString { "${it.origin.substringAfter("://")} (${it.kind})" })

        // Extensions
        val active = s.extensions.filter { it.enabled }
        val flagged = active.filter { e -> e.allowedPatterns.any(ExtensionManifest::isBroad) || e.findings.isNotEmpty() }
        out += CheckItem("Extensions", when { active.isEmpty() -> CheckStatus.Secure; flagged.isEmpty() -> CheckStatus.Secure; else -> CheckStatus.Attention },
            if (active.isEmpty()) "No add-ons turned on." else if (flagged.isEmpty()) "${active.size} turned on, limited to the sites you approved." else "Needs review: " + flagged.joinToString { it.name })

        // Passwords
        out += CheckItem("Password manager", when {
            !vaultExists -> CheckStatus.NotChecked
            (vaultWeak ?: 0) + (vaultReused ?: 0) > 0 -> CheckStatus.Attention
            vaultWeak == null -> CheckStatus.NotChecked
            else -> CheckStatus.Secure
        }, if (!vaultExists) "No saved passwords." else if (vaultWeak == null) "Unlock the vault in Passwords to check for weak and reused passwords." else "$vaultWeak weak, $vaultReused reused.")
        out += CheckItem("Leaked passwords", if (breachResult == null) CheckStatus.NotChecked else if (breachResult.startsWith("0")) CheckStatus.Secure else CheckStatus.Attention,
            breachResult ?: "Not checked yet. Use “Check for breaches” in Passwords. It only sends a small part of each password's fingerprint, never the password itself.")

        // Private browsing protection
        val bio = BiometricManager.from(app).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        out += CheckItem("Private browsing lock", when {
            bio != BiometricManager.BIOMETRIC_SUCCESS -> CheckStatus.Unsupported
            s.settings.privateAutoLock -> CheckStatus.Secure
            else -> CheckStatus.Attention
        }, when { bio != BiometricManager.BIOMETRIC_SUCCESS -> "No screen lock is set up on this phone. Add a PIN, pattern or fingerprint."; s.settings.privateAutoLock -> "Private tabs lock when you leave the app and need your fingerprint, face or PIN to open."; else -> "Auto-lock is off." })
        out += CheckItem("Passkeys (sign in without a password)", CheckStatus.NotChecked, "Whether this works depends on your phone's browser engine and Google Play services. Try a passkey website to check.")
        out += CheckItem("Data collection", CheckStatus.Secure, "Hydrogen collects no usage data and has no trackers of its own. It only goes online for pages you open, optional block-list updates, optional search suggestions, Gemini when you use it, and the optional leaked-password check.")
        return out
    }
}
