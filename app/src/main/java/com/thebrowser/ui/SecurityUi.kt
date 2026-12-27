package com.thebrowser.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.CheckStatus
import com.thebrowser.ManageSection
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.model.PermissionKinds
import com.thebrowser.core.shield.ShieldEventKind
import com.thebrowser.core.shield.ShieldToggles
import com.thebrowser.core.shield.SecurityBlock
import com.thebrowser.core.vault.Credential
import com.thebrowser.core.vault.PasswordTools
import java.text.DateFormat
import java.util.Date

private val GOOD = Color(0xFF00B894)
private val WARN = Color(0xFFE17055)
private val GREY = Color(0xFF636E72)

@Composable
private fun StatusDot(status: CheckStatus) {
    val c = when (status) { CheckStatus.Secure -> GOOD; CheckStatus.Attention -> WARN; CheckStatus.Unsupported -> GREY; CheckStatus.NotChecked -> Color(0xFFB2BEC3) }
    Box(Modifier.size(12.dp).background(c, RoundedCornerShape(6.dp)))
}

@Composable private fun H(text: String, info: String? = null) = Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) { Text(text, Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); if (info != null) InfoIcon(text, info) }

// ───────────────────────── Security & Privacy Centre ─────────────────────────

@Composable
fun SecuritySection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val sh = state.settings.shield
    val st = vm.stats
    var checks by remember { mutableStateOf<List<com.thebrowser.CheckItem>?>(null) }
    var listDialog by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf(false) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (sh.enabled) "Protection is ON" else "Protection is OFF", fontSize = 18.sp, color = if (sh.enabled) GOOD else WARN)
                            Text("Level: ${sh.level.replaceFirstChar { it.uppercase() }} · Secure links: ${sh.httpsMode} · Dangerous-site warnings: handled by Android", fontSize = 12.sp)
                            InfoNote(title = "Protection level", body = when (sh.level) { "aggressive" -> "Blocks more trackers and ads, hides cookie banners and empty ad spaces, and hides more details about your phone. Some websites may not work properly."; "custom" -> "You choose each protection below."; else -> "Everyday protection: blocks trackers, ads, social media trackers and cookies from other companies, tracking codes in links, disguised trackers, and some ways sites recognise your phone." })
                        }
                        Switch(sh.enabled, { v -> vm.updateShield { it.copy(enabled = v) } })
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("standard" to "Standard", "aggressive" to "Aggressive", "custom" to "Custom").forEach { (id, label) ->
                            HChip(sh.level == id, { vm.updateShield { it.copy(level = id) } }, { Text(label) })
                        }
                    }
                }
            }
        }

        // Real, event-based numbers
        item { H("What Hydrogen blocked", "Counts of what Hydrogen actually blocked or cleaned. Blocked cookies can't be counted on Android, so they aren't included.") }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    val rows = listOf(
                        "Trackers blocked" to listOf(ShieldEventKind.Tracker, ShieldEventKind.Social, ShieldEventKind.Cname),
                        "Ads blocked" to listOf(ShieldEventKind.Ad),
                        "Dangerous pages / downloads" to listOf(ShieldEventKind.Dangerous, ShieldEventKind.DangerousDownload),
                        "Certificate errors stopped" to listOf(ShieldEventKind.CertError),
                        "Tracking parameters removed" to listOf(ShieldEventKind.ParamStripped),
                        "Tracking redirects skipped" to listOf(ShieldEventKind.BounceUnwrapped),
                        "Upgraded to HTTPS" to listOf(ShieldEventKind.HttpsUpgrade),
                        "Suspicious redirects / lookalikes flagged" to listOf(ShieldEventKind.SuspiciousRedirect, ShieldEventKind.Lookalike),
                        "Fingerprinting attempts altered" to listOf(ShieldEventKind.FpCanvas, ShieldEventKind.FpWebgl, ShieldEventKind.FpAudio, ShieldEventKind.FpFonts, ShieldEventKind.FpApi),
                        "Cookie banners / ad slots hidden" to listOf(ShieldEventKind.ConsentHidden, ShieldEventKind.AdsHidden),
                    )
                    Row { Spacer(Modifier.weight(1f)); Text("Today", Modifier.width(56.dp), fontSize = 11.sp); Text("Total", Modifier.width(64.dp), fontSize = 11.sp) }
                    rows.forEach { (label, kinds) ->
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(label, Modifier.weight(1f), fontSize = 13.sp)
                            Text("${st.todayAll(*kinds.toTypedArray())}", Modifier.width(56.dp), fontSize = 13.sp)
                            Text("${st.totalAll(*kinds.toTypedArray())}", Modifier.width(64.dp), fontSize = 13.sp)
                        }
                    }
                    TextButton({ vm.resetStats() }) { Text("Reset statistics") }
                }
            }
        }

        item { H("Secure connections (HTTPS)", "HTTPS-First switches websites to their secure version when possible and warns you if there isn't one. Strict never opens insecure sites and never lets you skip a certificate warning. Sites with a bad certificate are always stopped.") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("off" to "Off", "first" to "HTTPS-First", "strict" to "Strict").forEach { (id, l) -> HChip(sh.httpsMode == id, { vm.updateShield { it.copy(httpsMode = id) } }, { Text(l) }) }
            }
        }
        item { H("Do not sell or share my data", "Tells every website you visit, with the Global Privacy Control signal, that you opt out of the sale or sharing of your personal data. Some privacy laws, such as California's, require websites to respect it. Websites elsewhere don't have to, and Hydrogen can't force them to.") }
        item { Toggle("Do not sell or share my data", sh.gpc) { v -> vm.updateShield { it.copy(gpc = v) } } }
        item { OutlinedButton({ vm.manage = null; vm.navigate("https://globalprivacycontrol.org/", inNewTab = true) }) { Text("Open the Global Privacy Control site to check") } }
        item { Toggle("Send Do Not Track", sh.dnt) { v -> vm.updateShield { it.copy(dnt = v) } } }
        item {
            H("Hide my network address (WebRTC)", "WebRTC is used for calls and video chat, and it can reveal your address on your home network. Default leaves it as it is. Relay only sends calls through a middle server to hide it, but some calls may stop working. Disabled turns it off. Changes apply to pages you open next.")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("default" to "Default", "relay" to "Relay only", "off" to "Disabled").forEach { (id, l) -> HChip(sh.webRtc == id, { vm.updateShield { it.copy(webRtc = id) } }, { Text(l) }) }
            }
        }

        if (sh.level == "custom") {
            item { H("Choose your own protections", "Pick each protection yourself. Changes apply to pages you open next.") }
            val c = sh.custom
            fun set(f: (ShieldToggles) -> ShieldToggles) = vm.updateShield { it.copy(custom = f(it.custom)) }
            item { Toggle("Third-party trackers", c.trackers) { v -> set { it.copy(trackers = v) } } }
            item { Toggle("Third-party ads", c.ads) { v -> set { it.copy(ads = v) } } }
            item { Toggle("Social media trackers & embeds", c.social) { v -> set { it.copy(social = v) } } }
            item { Toggle("Third-party cookies", c.thirdPartyCookies) { v -> set { it.copy(thirdPartyCookies = v) } } }
            item { Toggle("Tracking through drawing features", c.fpCanvas) { v -> set { it.copy(fpCanvas = v) } } }
            item { Toggle("Tracking through graphics features", c.fpWebgl) { v -> set { it.copy(fpWebgl = v) } } }
            item { Toggle("Tracking through audio features", c.fpAudio) { v -> set { it.copy(fpAudio = v) } } }
            item { Toggle("Tracking through installed fonts", c.fpFonts) { v -> set { it.copy(fpFonts = v) } } }
            item { Toggle("Tracking through browser features", c.fpApis) { v -> set { it.copy(fpApis = v) } } }
            item { Toggle("Remove tracking parameters", c.stripParams) { v -> set { it.copy(stripParams = v) } } }
            item { Toggle("Skip tracking redirects (bounce)", c.bounce) { v -> set { it.copy(bounce = v) } } }
            item { Toggle("Protection from hidden trackers", c.cname) { v -> set { it.copy(cname = v) } } }
            item { Toggle("Hide cookie-consent banners", c.consent) { v -> set { it.copy(consent = v) } } }
            item { Toggle("Hide ad slots (cosmetic)", c.cosmeticAds) { v -> set { it.copy(cosmeticAds = v) } } }
            item {
                Text("Referrer", fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("default" to "Site default", "strict-origin-when-cross-origin" to "Minimal", "same-origin" to "Same-origin only", "no-referrer" to "None").forEach { (id, l) -> HChip(c.referrer == id, { set { it.copy(referrer = id) } }, { Text(l) }) }
                }
            }
        }

        item { BlockingCard(vm) }

        item { H("Block lists", "Lists of known trackers, ad companies and social media trackers. Updating a list only contacts the website that provides it.") }
        item {
            Toggle("Update lists automatically (weekly)", sh.autoUpdateLists) { v -> vm.updateShield { it.copy(autoUpdateLists = v) } }
        }
        items(sh.lists, key = { it.id }) { l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(l.enabled, { vm.toggleFilterList(l.id) })
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(l.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${l.category} · ${l.hostCount} domains · " + (if (l.lastUpdated > 0) "updated ${DateFormat.getDateInstance().format(Date(l.lastUpdated))}" else "not downloaded"), fontSize = 11.sp)
                }
                if (l.url.isNotBlank()) TextButton({ vm.updateFilterList(l.id) }) { Text("Update") }
                IconButton({ vm.removeFilterList(l.id) }) { Icon(Icons.Default.Delete, "Remove list") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ listDialog = true }) { Text("Add list") }
                OutlinedButton({ customText = true }) { Text("Paste rules") }
            }
        }

        item { H("Sites with protection turned off", "You turned tracking protection off for these sites. Warnings about dangerous sites and bad certificates still work.") }
        item {
            if (sh.siteOff.isEmpty()) TitleWithInfo("No websites have protection turned off.", "Open a website and tap the lock beside its address to change protection for just that website.")
            sh.siteOff.forEach { h -> Row(verticalAlignment = Alignment.CenterVertically) { Text(h, Modifier.weight(1f)); TextButton({ vm.toggleSiteShield(h) }) { Text("Turn on") } } }
        }

        item { H("Security Check", "Each result comes from a real check. A switch being on is not counted as proof. If something can't be checked, it says so.") }
        item {
            Button({ checks = vm.securityCheck() }) { Text(if (checks == null) "Run Security Check" else "Run again") }
        }
        checks?.let { list ->
            items(list) { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 5.dp)) { StatusDot(c.status) }
                    Column(Modifier.padding(start = 10.dp)) {
                        Text("${c.title} — ${c.status.label}", fontSize = 14.sp)
                        Text(c.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    }
                }
            }
        }

        item { H("How your data is handled") }
        item {
            InfoNote(title = "What leaves your phone", body = "Your browsing history stays on this phone. Google's Safe Browsing checks websites for known dangers. Other features only send information when you use them: search suggestions send what you type to your search engine, Gemini gets only what you choose to send, and block-list updates contact the website that provides the list. Private tabs don't hide what you do from websites, your network or your internet provider. Some privacy controls depend on Android and may not be available.")
        }
    }

    if (listDialog) AddListDialog(vm) { listDialog = false }
    if (customText) {
        var name by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }; var cat by remember { mutableStateOf("ads") }
        AlertDialog(
            onDismissRequest = { customText = false }, title = { Text("Custom filter rules") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { HChip(cat == "ads", { cat = "ads" }, { Text("Ads") }); HChip(cat == "trackers", { cat = "trackers" }, { Text("Trackers") }) }
                    OutlinedTextField(text, { text = it }, label = { Text("One per line: ||example.com^  or  0.0.0.0 example.com") }, modifier = Modifier.heightIn(min = 120.dp))
                }
            },
            confirmButton = { TextButton({ vm.addFilterListText(name, text, cat); customText = false }, enabled = text.isNotBlank()) { Text("Add") } },
            dismissButton = { TextButton({ customText = false }) { Text("Cancel") } },
        )
    }
}

private val toggleText: Map<String, Pair<String, String>> = mapOf(
    "Do not sell or share my data" to ("Do not sell or share my data" to "Sends the Global Privacy Control signal with the pages you open and makes it visible to the website's own scripts. It works even if tracker blocking is off, and it skips websites you turned protection off for. Changes apply to pages you open next."),
    "Send Do Not Track" to ("Send Do Not Track" to "An older request asking sites not to track you. Most websites ignore it. It is separate from Global Privacy Control."),
    "Third-party trackers" to ("Block trackers from other companies" to "Stops other companies on a page from following you around the web."),
    "Third-party ads" to ("Block ads from other companies" to "Stops ad networks from loading and following you."),
    "Social media trackers & embeds" to ("Block social media buttons and trackers" to "Stops Like and Share buttons from tracking you on other sites."),
    "Third-party cookies" to ("Block cookies from other companies" to "Cookies are small files sites save on your phone. This stops other companies from saving them."),
    "Tracking through drawing features" to ("Hide how my phone draws images" to "Some sites use tiny differences in drawing to recognise your phone. This hides them."),
    "Tracking through graphics features" to ("Hide my graphics chip details" to "Sites can read details about your phone's graphics to recognise it. This hides them."),
    "Tracking through audio features" to ("Hide how my phone handles sound" to "Sites can use sound processing to recognise your phone. This hides it."),
    "Tracking through installed fonts" to ("Hide which fonts I have" to "Your list of fonts can identify you. This keeps it private."),
    "Tracking through browser features" to ("Hide small browser details" to "Sites can combine small details about your browser to recognise you. This reduces what they can see."),
    "Remove tracking parameters" to ("Clean tracking codes from links" to "Removes extra bits added to web addresses that follow you from site to site."),
    "Skip tracking redirects (bounce)" to ("Skip tracking hops" to "Some links go through a tracking site first. This takes you straight to the real page."),
    "Protection from hidden trackers" to ("Catch disguised trackers" to "Some trackers pretend to belong to the site you are on. This helps catch them."),
    "Hide cookie-consent banners" to ("Hide cookie pop-up banners" to "Hides the \"accept cookies\" bars. It doesn't press any button for you."),
    "Hide ad slots (cosmetic)" to ("Hide empty ad spaces" to "Removes the blank boxes where ads would have been."),
    "Update lists automatically (weekly)" to ("Update block lists every week" to "Keeps the lists of trackers and ads up to date. This only contacts the website that provides each list."),
)

@Composable
private fun Toggle(label: String, on: Boolean, info: String = "", set: (Boolean) -> Unit) {
    val (title, hint) = toggleText[label] ?: (label to info)
    HCard { SettingSwitch(title, hint, on, set) }
}

@Composable
private fun AddListDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    var url by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }; var cat by remember { mutableStateOf("ads") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Add a filter list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Popular lists (downloaded from their own sites when you tap):", fontSize = 12.sp)
                vm.filterManager.presets.forEach { p ->
                    TextButton({ vm.addFilterListUrl(p.name, p.url, p.category); onDismiss() }) { Column { Text(p.name, fontSize = 14.sp); Text(p.note, fontSize = 11.sp) } }
                }
                HorizontalDivider()
                OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("HTTPS list URL") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { HChip(cat == "ads", { cat = "ads" }, { Text("Ads") }); HChip(cat == "trackers", { cat = "trackers" }, { Text("Trackers") }) }
            }
        },
        confirmButton = { TextButton({ vm.addFilterListUrl(name, url, cat); onDismiss() }, enabled = url.startsWith("https://")) { Text("Add") } },
        dismissButton = { TextButton(onDismiss) { Text("Close") } },
    )
}

// ───────────────────────── current website panel ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteInfoSheet(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val tab = state.activeTab
    if (tab == null || tab.url.isBlank()) {
        ModalBottomSheet(onDismissRequest = { vm.siteInfoOpen = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Hydrogen", style = MaterialTheme.typography.titleLarge)
                Text("Browser information", style = MaterialTheme.typography.titleMedium)
                Text(
                    "You are on the Home Page. No website is currently loaded, so site-specific certificate, permissions, and protection details are not available.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                HCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Connection status", style = MaterialTheme.typography.titleSmall)
                        Text("No active website connection", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Open a website to see its HTTPS status, certificate information, site permissions, protection activity, and extensions with access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Browser protection", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Hydrogen's browser-level protection settings remain available from the Security Centre. This panel will show live website details whenever a page is open.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        return
    }
    val host = AirTrafficControl.hostOf(tab.url)
    val ps = vm.pageShield[tab.id]
    val origin = runCatching { Uri.parse(tab.url).let { "${it.scheme}://${it.authority}" } }.getOrDefault("")
    val pid = state.profileIdOfSpace(tab.spaceId)
    val rules = state.permissions.filter { it.profileId == pid && it.origin == origin }
    val certificate by produceState<CertificateReport?>(null, tab.url) { value = inspectCertificate(tab.url) }
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = { vm.siteInfoOpen = false }) {
        LazyColumn(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Text(host ?: tab.url, fontSize = 18.sp) }
            item {
                val https = tab.url.startsWith("https://")
                val local = host == "localhost" || host?.endsWith(".local") == true
                Text(when { https -> "🔒 Secure connection (HTTPS). Certificate details are available below."; local -> "Local address"; else -> "⚠ Not secure: this page uses HTTP, so others on the network can read or change it." }, fontSize = 13.sp, color = if (https) GOOD else WARN)
                if (ps?.upgradedToHttps == true) Text("Upgraded from HTTP to HTTPS by HTTPS-First.", fontSize = 12.sp)
            }
            item { H("Website certificate", "A certificate proves a website is who it says it is. This shows what Android received from the site. It never lets you skip a certificate warning.") }
            item {
                when {
                    !tab.url.startsWith("https://", true) -> HCard { Text("Not secure · this page does not use HTTPS, so there is no certificate to look at.", color = WARN) }
                    certificate == null -> HCard { Column { Text("Checking the website's security certificate…"); LinearProgressIndicator(Modifier.fillMaxWidth()) } }
                    certificate?.leaf == null -> HCard { Column { Text("Certificate status: Invalid or unverified", color = WARN, style = MaterialTheme.typography.titleMedium); Text(certificate?.error ?: "The website didn't show a certificate that Android trusts.", style = MaterialTheme.typography.bodySmall); Text("No certificate details are presented as valid when the connection cannot be verified.", style = MaterialTheme.typography.bodySmall) } }
                    else -> CertificateDetails(certificate!!)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Protection for this site", Modifier.weight(1f))
                    Switch(vm.siteShieldOn(host), { host?.let(vm::toggleSiteShield) }, enabled = host != null)
                }
                if (!vm.siteShieldOn(host)) InfoNote(title = "Protection is off for this site", body = "Protection is off for this site: no tracker blocking, no hiding of your phone's details, and no cleaning of links. Warnings about dangerous sites and bad certificates still work.")
            }
            item { H("Blocked on this page") }
            val kinds = ShieldEventKind.values().filter { (ps?.of(it) ?: 0) > 0 }
            if (kinds.isEmpty()) item { Text("Nothing blocked or changed on this page so far.", fontSize = 13.sp) }
            items(kinds) { k -> Row { Text(k.label, Modifier.weight(1f), fontSize = 13.sp); Text("${ps?.of(k)}", fontSize = 13.sp) } }
            if (ps != null && ps.blockedHosts.isNotEmpty() && !tab.isPrivate) item { Text("Hosts: " + ps.blockedHosts.take(8).joinToString(), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)) }
            item { Text("Blocked cookies can't be counted on Android. Third-party cookies are ${if (vm.shieldConfigFor(tab).toggles.thirdPartyCookies && vm.siteShieldOn(host)) "blocked" else "allowed"} here.", fontSize = 12.sp) }
            item { H("Permissions for this site") }
            if (rules.isEmpty()) item { Text("No saved permissions. Sensitive ones always ask first.", fontSize = 13.sp) }
            items(rules) { r -> Text("${PermissionKinds.of(r.kind)?.label ?: r.kind}: ${r.mode}${if (r.expiresAt > 0) " (until ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(r.expiresAt))})" else ""}", fontSize = 13.sp) }
            item { H("Add-ons that can use this page") }
            val exts = vm.extensionsWithAccess(tab.url)
            if (exts.isEmpty()) item { Text("None.", fontSize = 13.sp) } else items(exts) { e -> Text("${e.name} ${e.version}", fontSize = 13.sp) }
            if (tab.isPrivate) item { Text("Private tab: extensions don't run and nothing is saved.", fontSize = 12.sp) }
            item { TextButton({ vm.siteInfoOpen = false; vm.manage = ManageSection.Permissions }) { Text("Site settings & Security Centre →") } }
        }
    }
}

@Composable
private fun CertificateDetails(report: CertificateReport) {
    val cert = report.leaf ?: return
    val context = LocalContext.current
    fun field(section: String, key: String) = report.value(section, key).ifBlank { "Not specified" }
    fun date(value: java.util.Date) = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.MEDIUM).format(value)
    val valid = runCatching { cert.checkValidity(); true }.getOrDefault(false)
    val dns = field("san", "dns")
    val validity = if (valid) "Valid" else field("expired", "status")
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        CertificateGroup("A. Connection security overview", listOf(
            "Connection status" to if (report.secure) "Secure" else "Not secure",
            "Security indicator" to if (report.secure) "Lock · Secure connection checked" else "Warning · Connection not verified",
            "Website domain" to (android.net.Uri.parse(report.url).host ?: "Unknown"),
            "Connection message" to if (report.secure) "The connection is secure: Android accepted the website's certificate and name." else "Hydrogen couldn't make a trusted secure connection.",
            "HTTPS status" to "HTTPS", "Encryption" to "This connection is encrypted."
        ))
        CertificateGroup("B. Certificate overview", listOf(
            "Certificate status" to validity, "Issued to" to cert.subjectX500Principal.name, "Signed by" to cert.issuerX500Principal.name,
            "Certificate details" to "X.509 v3 · Serial " + cert.serialNumber.toString(16).uppercase(),
            "Learn more" to "The details below come from the website's security certificate."
        ))
        CertificateGroup("C. Certificate identity", listOf(
            "Common Name (CN)" to field("subject", "CN"), "Organisation (O)" to field("subject", "O"),
            "Organisational Unit (OU)" to field("subject", "OU"), "Country (C)" to field("subject", "C"),
            "State / Province (ST)" to field("subject", "ST"), "Locality (L)" to field("subject", "L"),
            "Subject Alternative DNS names" to dns
        ))
        CertificateGroup("D. Certificate issuer", listOf(
            "Issuer CN" to field("issuer", "CN"), "Issuer O" to field("issuer", "O"), "Issuer OU" to field("issuer", "OU"),
            "Issuer C" to field("issuer", "C"), "Issuer ST" to field("issuer", "ST"), "Issuer L" to field("issuer", "L")
        ))
        CertificateGroup("E. Certificate validity", listOf(
            "Valid from" to date(cert.notBefore), "Valid until" to date(cert.notAfter),
            "Expiration status" to field("expired", "status"), "Validity period" to field("period", "days") + " days"
        ))
        CertificateGroup("F. Cryptographic information", listOf(
            "Public key / algorithm / size" to field("publicKey", "key"), "Signature algorithm" to field("signatureAlgorithm", "algorithm"),
            "Certificate signature" to field("signature", "bytes"), "Key usage" to field("keyUsage", "usage"),
            "Extended key usage" to field("extendedUsage", "usage"), "Basic constraints" to field("basicConstraints", "constraints")
        ))
        CertificateGroup("G. Certificate identification", listOf(
            "Serial number" to field("serial", "number"), "Subject Key Identifier (SKI)" to field("ski", "value"),
            "Authority Key Identifier (AKI)" to field("aki", "value"), "SHA-256 fingerprint" to field("sha256", "value"),
            "SHA-1 fingerprint" to field("sha1", "value")
        ))
        CertificateGroup("H. Certificate authority & transparency", listOf(
            "Certificate policies / OIDs (encoded extension)" to field("policies", "oids"),
            "CRL distribution points" to field("crl", "urls"), "Authority Information Access" to field("aia", "urls"),
            "Revocation check address (OCSP)" to field("ocsp", "url"), "CA issuers URL" to field("caIssuers", "url"),
            "Certificate Transparency" to field("ct", "status"), "Signed Certificate Timestamps (SCTs)" to field("scts", "value")
        ))
        CertificateGroup("I. Certificate chain", listOf(
            "Leaf / server certificate" to cert.subjectX500Principal.name, "Root and intermediate certificates" to field("chain", "certificates"),
            "Chain validation" to if (report.secure) "Android accepted this certificate." else "Not verified",
            "Trust-chain status" to field("trust", "status")
        ))
        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.rfc-editor.org/rfc/rfc5280"))) } }) { Text("Learn more about certificates") }
        InfoNote(title = "Missing details", body = "Android doesn't share some certificate details with apps, so a few fields may be missing.")
    }
}

@Composable
private fun CertificateGroup(title: String, rows: List<Pair<String, String>>) {
    var expanded by remember(title) { mutableStateOf(title.startsWith("A.") || title.startsWith("B.")) }
    HCard {
        Row(Modifier.fillMaxWidth().springClickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, if (expanded) "Collapse" else "Expand")
        }
        if (expanded) rows.forEach { (label, value) -> Column(Modifier.fillMaxWidth().padding(top = HSpace.x2)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SelectionContainer { Text(value, style = MaterialTheme.typography.bodySmall) }
        } }
    }
}
// ───────────────────────── full-page interstitial ─────────────────────────

@Composable
fun SecurityInterstitial(vm: BrowserViewModel, tabId: String, b: SecurityBlock) {
    var details by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val danger = b.kind in setOf("cert", "malware", "phishing", "unwanted", "billing")
    Surface(Modifier.fillMaxSize(), color = if (danger) Color(0xFF7A1F1F) else Color(0xFF5B4A1A)) {
        Column(Modifier.fillMaxSize().padding(24.dp).safeDrawingPadding(), verticalArrangement = Arrangement.Center) {
            Text(if (danger) "⛔" else "⚠️", fontSize = 48.sp)
            Text(b.title, fontSize = 24.sp, color = Color.White, modifier = Modifier.padding(top = 8.dp))
            Text(b.explanation, fontSize = 15.sp, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.padding(top = 12.dp))
            Text(b.host, fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(20.dp))
            Button({ vm.blockBack(tabId) }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)) { Text("Back to safety") }
            TextButton({ details = !details }) { Text(if (details) "Hide details" else "Why was this blocked?", color = Color.White) }
            if (details) {
                b.details.forEach { Text("• $it", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f)) }
                if (b.proceed != null) {
                    Spacer(Modifier.height(8.dp))
                    if (!confirm) TextButton({ confirm = true }) { Text("I understand the risk — continue anyway", color = Color(0xFFFFB4AB)) }
                    else Button({ vm.blockProceed(tabId) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E))) { Text("Continue to ${b.host} (unsafe)") }
                } else Text("Bypassing is disabled in Strict mode.", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
fun PrivateLockScreen(vm: BrowserViewModel) {
    Surface(Modifier.fillMaxSize(), color = Color(0xFF1B1B1F)) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🔒", fontSize = 56.sp)
            Text("Private tabs are locked", fontSize = 20.sp, color = Color.White, modifier = Modifier.padding(top = 8.dp))
            Text("Unlock with your fingerprint, face or device PIN.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 8.dp))
            Button({ vm.unlockPrivate() }) { Text("Unlock") }
            TextButton({ vm.clearAllPrivate() }) { Text("Clear all private sessions", color = Color(0xFFFFB4AB)) }
            Text("Private browsing doesn't hide your activity from websites, your network or your internet provider.", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(top = 16.dp))
        }
    }
}

@Composable
fun SavePasswordDialog(vm: BrowserViewModel, p: com.thebrowser.SavePrompt) {
    AlertDialog(
        onDismissRequest = vm::dismissSavePrompt, title = { Text("Save password?") },
        text = { Text("Save the login for ${AirTrafficControl.hostOf(p.origin)}${if (p.username.isNotBlank()) " (${p.username})" else ""}? It is encrypted with a key in the device's secure hardware and needs your fingerprint, face or PIN to use.") },
        confirmButton = { TextButton({ vm.acceptSavePrompt(false) }) { Text("Save") } },
        dismissButton = { Row { TextButton({ vm.acceptSavePrompt(true) }) { Text("Never for this site") }; TextButton(vm::dismissSavePrompt) { Text("Not now") } } },
    )
}

@Composable
fun DownloadWarningDialog(vm: BrowserViewModel, w: com.thebrowser.DownloadWarning) {
    AlertDialog(
        onDismissRequest = { vm.downloadWarning = null }, title = { Text("This download may be risky") },
        text = { Column { Text(w.fileName, fontSize = 14.sp); w.findings.forEach { Text("• $it", fontSize = 13.sp) }; Text("Hydrogen can't scan the file's contents. Only continue if you trust the site.", fontSize = 12.sp) } },
        confirmButton = { TextButton({ vm.downloadWarning = null; w.proceed() }) { Text("Download anyway") } },
        dismissButton = { TextButton({ vm.downloadWarning = null }) { Text("Cancel") } },
    )
}

@Composable
fun FillChooserDialog(vm: BrowserViewModel, list: List<Credential>) {
    AlertDialog(
        onDismissRequest = { vm.fillChoices = emptyList() }, title = { Text("Choose a login") },
        text = { Column { list.forEach { c -> TextButton({ vm.fill(c) }) { Text(c.username.ifBlank { "(no username)" }) } } } },
        confirmButton = { TextButton({ vm.fillChoices = emptyList() }) { Text("Cancel") } },
    )
}

// ───────────────────────── permission centre ─────────────────────────

/** Plain-language reason shown behind the (i) for permissions Hydrogen can't offer. */
private fun whyUnavailable(id: String): String {
    val engine = "Hydrogen shows websites using Android System WebView, the web engine built into your phone. "
    return engine + when (id) {
        "notifications" -> "That engine can't deliver website notifications to apps like Hydrogen, so there is nothing to allow."
        "clipboard" -> "It gives Hydrogen no way to ask you before a site reads what you copied, so sites are not allowed to read it."
        "auto_downloads" -> "It passes downloads to Hydrogen one at a time and has no separate switch for several downloads."
        "background_sync" -> "That engine doesn't run website tasks once you leave the page."
        "motion" -> "It doesn't give Hydrogen a switch to control motion sensors."
        "usb", "bluetooth", "serial" -> "That engine doesn't support websites connecting to hardware this way."
        "screen_capture" -> "That engine doesn't support websites recording the screen."
        else -> "That engine doesn't offer this to apps."
    }
}

@Composable
fun PermissionsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pid = state.activeSpace.profileId
    var tab by remember { mutableStateOf(0) }
    ScrollableTabRow(tab, edgePadding = 0.dp) {
        listOf("Defaults", "Sites", "History").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
    }
    when (tab) {
        0 -> LazyColumn {
            item { InfoNote(title = "Default permissions", body = "What a site gets when you haven't decided yet. Camera, microphone and location are never granted silently.") }
            items(PermissionKinds.all) { k ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(k.label, Modifier.weight(1f), fontSize = 15.sp)
                        if (k.support == "unsupported") {
                            Text("Not available in Hydrogen", fontSize = 11.sp, color = GREY)
                            InfoIcon("Why isn't ${k.label} available?", whyUnavailable(k.id))
                        }
                    }
                    if (k.support == "unsupported") Text(k.note, fontSize = 11.sp)
                    else {
                        val cur = PermissionKinds.defaultMode(k.id, state.settings.permissionDefaults)
                        val options = if (k.support == "prompted") listOf("ask" to "Ask", "block" to "Block") else listOf("allow" to "Allow", "block" to "Block")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { options.forEach { (id, l) -> HChip(cur == id, { vm.setPermissionDefault(k.id, id) }, { Text(l) }) } }
                        if (k.note.isNotBlank()) Text(k.note, fontSize = 11.sp)
                    }
                }
            }
            item {
                H("How long permissions last")
                InfoNote(title = "Permission time limits", body = "Temporary permissions last ${state.settings.permissionExpiryHours} hours. Camera, microphone, location and music-device permissions are taken back if you don't use them for ${state.settings.inactivityRevokeDays} days.")
                OutlinedButton({ vm.resetAllPermissions() }, Modifier.padding(top = 8.dp)) { Text("Reset all site permissions") }
            }
        }
        1 -> {
            val origins = state.permissions.filter { it.profileId == pid }.groupBy { it.origin }
            LazyColumn {
                if (origins.isEmpty()) item { Text("No saved site permissions in this Profile.", Modifier.padding(top = 12.dp)) }
                origins.forEach { (origin, list) ->
                    item(key = origin) {
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) { Text(origin.substringAfter("://"), Modifier.weight(1f), fontSize = 15.sp); TextButton({ vm.resetSitePermissions(pid, origin) }) { Text("Reset") } }
                                list.forEach { r ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${PermissionKinds.of(r.kind)?.label ?: r.kind}" + if (r.expiresAt > 0) " (until ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(r.expiresAt))})" else "", Modifier.weight(1f), fontSize = 13.sp)
                                        listOf("allow" to "Allow", "ask" to "Ask", "block" to "Block").forEach { (m, l) -> HChip(r.mode == m, { vm.setSitePermission(pid, origin, r.kind, m) }, { Text(l, fontSize = 11.sp) }, Modifier.padding(start = 4.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        else -> LazyColumn {
            item { Row { Text("Website permission history", Modifier.weight(1f), fontSize = 12.sp); TextButton({ vm.clearPermissionLog() }) { Text("Clear") } } }
            items(state.permissionLog.filter { it.profileId == pid }) { e ->
                Text("${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(e.time))} · ${e.origin.substringAfter("://")} · ${PermissionKinds.of(e.kind)?.label ?: e.kind} · ${e.decision} (${e.source})", fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}

// ───────────────────────── password manager ─────────────────────────

@Composable
fun PasswordsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val list = vm.credentials
    var edit by remember { mutableStateOf<Credential?>(null) }
    var pass by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(setOf<String>()) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { u -> vm.exportPasswords(pass)?.let { txt -> context.contentResolver.openOutputStream(u)?.use { it.write(txt.toByteArray()) }; vm.message = if (pass.isBlank()) "Exported. This file contains passwords in PLAIN TEXT: delete it after use." else "Exported (encrypted)." } }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { u -> vm.importPasswords(context.contentResolver.openInputStream(u)?.bufferedReader()?.readText().orEmpty(), pass) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) { Text("Offer to save passwords", Modifier.weight(1f)); Switch(state.settings.passwordManager, { v -> vm.updateSettings { it.copy(passwordManager = v) }; vm.refreshShield() }) }
    InfoNote(title = "Saved passwords", body = "Saved passwords are kept locked by your phone's security. You may need your fingerprint, face or PIN to open them. Passwords are never sent to Gemini.")
    vm.vaultError?.let { Text(it, color = WARN, fontSize = 12.sp) }
    if (list == null) {
        Button({ vm.unlockVault() }, Modifier.padding(top = 8.dp)) { Text(if (vm.vault.exists()) "Unlock passwords" else "Set up password manager") }
        if (vm.vault.exists()) OutlinedButton({ vm.wipeVault() }, Modifier.padding(top = 4.dp)) { Text("Delete all saved passwords") }
        return
    }
    val weak = list.filter { PasswordTools.isWeak(it.password) }.map { it.id }.toSet()
    val reused = PasswordTools.reused(list)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp).horizontalScroll(rememberScrollState())) {
        Button({ edit = Credential("", "https://", "", PasswordTools.generate()) }) { Text("Add") }
        OutlinedButton({ vm.checkBreaches() }) { Text("Check for breaches") }
        OutlinedButton({ vm.lockVault() }) { Text("Lock") }
    }
    Text("${weak.size} weak · ${reused.size} reused" + (vm.breachResult?.let { " · $it" } ?: ""), fontSize = 12.sp, color = if (weak.isNotEmpty() || reused.isNotEmpty()) WARN else GOOD)
    LazyColumn(Modifier.heightIn(max = 300.dp)) {
        items(list, key = { it.id }) { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).springClickable { edit = c }) {
                    Text(c.origin.substringAfter("://"), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(c.username.ifBlank { "(no username)" } + if (c.id in weak) " · weak" else "" + if (c.id in reused) " · reused" else "", fontSize = 11.sp, color = if (c.id in weak || c.id in reused) WARN else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    if (c.id in show) Text(c.password, fontSize = 12.sp)
                }
                IconButton({ show = if (c.id in show) show - c.id else show + c.id }) { Text(if (c.id in show) "🙈" else "👁") }
                IconButton({ vm.deleteCredential(c.id) }) { Icon(Icons.Default.Delete, "Delete") }
            }
        }
    }
    H("Import or export passwords", "Move passwords between Hydrogen and Chrome or Firefox using a spreadsheet-style file (CSV). Keep exported files safe: anyone who has a file without a password can read it.")
    OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("Password for the file (optional; needed again to open it)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        OutlinedButton({ importer.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) }) { Text("Import") }
        OutlinedButton({ exporter.launch("hydrogen-passwords.csv") }) { Text("Export") }
    }
    InfoNote(title = "Export safety", body = "Without a passphrase an export is plain text. Passkeys can't be exported by an app.")

    edit?.let { c0 ->
        var origin by remember(c0.id) { mutableStateOf(c0.origin) }; var user by remember(c0.id) { mutableStateOf(c0.username) }; var pw by remember(c0.id) { mutableStateOf(c0.password) }
        var len by remember { mutableStateOf(20f) }
        AlertDialog(
            onDismissRequest = { edit = null }, title = { Text(if (c0.id.isEmpty()) "Add login" else "Edit login") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(origin, { origin = it }, label = { Text("Website (https://…)") }, singleLine = true)
                    OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(pw, { pw = it }, label = { Text("Password") }, singleLine = true)
                    val s = PasswordTools.strength(pw)
                    Text("Strength: " + listOf("very weak", "weak", "fair", "good", "strong")[s], fontSize = 12.sp, color = if (s <= 1) WARN else GOOD)
                    Row(verticalAlignment = Alignment.CenterVertically) { Slider(len, { len = it }, valueRange = 12f..40f, modifier = Modifier.weight(1f)); Text("${len.toInt()}") }
                    TextButton({ pw = PasswordTools.generate(len.toInt()) }) { Text("Generate secure password") }
                }
            },
            confirmButton = { TextButton({ vm.saveCredential(c0.copy(id = c0.id.ifEmpty { java.util.UUID.randomUUID().toString() }, origin = origin.trim().trimEnd('/'), username = user, password = pw)); edit = null }, enabled = origin.startsWith("http") && pw.isNotEmpty()) { Text("Save") } },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel") } },
        )
    }
}
