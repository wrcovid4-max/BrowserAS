package com.thebrowser.ui

import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.features.*
import com.thebrowser.core.model.PermissionKinds

// ------------------------------------------------------------------ keyboard shortcuts reference

@Composable
fun ShortcutsSheet(onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, confirmButton = { TextButton(onDismiss) { Text("Close") } }, title = { Text("Keyboard shortcuts") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Shortcuts.grouped().forEach { (group, list) ->
                Text(group.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                list.forEach { s -> Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text(s.label, Modifier.weight(1f), fontSize = 14.sp); Text(s.keys, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            }
            Text("Press Ctrl + / any time to open this list.", Modifier.padding(top = 12.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    })
}

@Composable private fun Tri(label: String, value: Boolean?, onChange: (Boolean?) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        listOf<Pair<Boolean?, String>>(null to "Default", true to "On", false to "Off").forEach { (v, l) -> HChip(value == v, { onChange(v) }, { Text(l, fontSize = 12.sp) }, Modifier.padding(start = 4.dp)) }
    }
}

// ------------------------------------------------------------------ Tabs, devices & search

/** Settings → Tabs & input. */
@Composable
fun TabsDevicesSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        item { TabLayoutCard(vm) }
        item { SettingCard("Tab switcher", "Choose how open tabs are shown and ordered. Your sidebar and tab-strip layouts are not affected.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("grid" to "Grid", "list" to "List").forEach { (id, l) -> HChip(f.tabSwitcherView == id, { upd { it.copy(tabSwitcherView = id) } }, { Text(l) }) } }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("recent" to "Recent", "title" to "Title", "domain" to "Website", "opened" to "Order opened").forEach { (id, l) -> HChip(f.tabSwitcherSort == id, { upd { it.copy(tabSwitcherSort = id) } }, { Text(l) }) } }
        } }
        item { TabHoverCards(vm) }
        item { SettingCard("Devices & input", "Layouts follow the window size and fold state reported by Android, never a device model.") {
            SettingSwitch("Left-handed mode", "Mirrors the main controls to the left side.", f.leftHanded, { v -> upd { it.copy(leftHanded = v) } })
            SettingSwitch("Desktop layout when unfolded", "On a foldable that is open flat and wide enough, use the desktop layout.", f.desktopLayoutWhenUnfolded, { v -> upd { it.copy(desktopLayoutWhenUnfolded = v) } })
            SettingSwitch("Keyboard shortcuts", "Ctrl-based shortcuts with a hardware keyboard.", f.keyboardShortcuts, { v -> upd { it.copy(keyboardShortcuts = v) } })
            SettingSwitch("Trackpad gestures", "Swipe sideways with two fingers on a trackpad to go back or forward. Scrolling always works.", f.trackpadGestures, { v -> upd { it.copy(trackpadGestures = v) } })
            TextButton({ vm.shortcutsOpen = true }) { Text("Show keyboard shortcuts") }
        } }
    }
}

@Composable
internal fun PrivacyDataCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    SettingCard("History, bookmarks and private mode", "Private browsing data never reaches history, bookmarks, recaps or sync.") {
        SettingSwitch("Always Private Mode", "Every new tab opens as a private tab.", f.alwaysPrivate, { v -> upd { it.copy(alwaysPrivate = v) } })
        SettingSwitch("Disable History", "Hydrogen stops recording the pages you visit (recaps stop counting too).", f.disableHistory, { v -> upd { it.copy(disableHistory = v) } })
        SettingSwitch("Disable Bookmarks", "Turns off adding new bookmarks. Existing ones stay.", f.disableBookmarks, { v -> upd { it.copy(disableBookmarks = v) } })
        SettingSwitch("Keep adult websites out of history", "Adult websites, and searches for adult words on Google or any other site, are never added to history or recaps.", f.excludeAdultFromHistory, { v -> upd { it.copy(excludeAdultFromHistory = v) } })
        Text("Private Spaces: everything opened in them is private and never synced.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        state.spaces.forEach { sp -> SettingSwitch("${sp.emoji} ${sp.name}", "Make this Space a Private Space.", sp.id in f.privateSpaceIds, { v -> upd { it.copy(privateSpaceIds = if (v) it.privateSpaceIds + sp.id else it.privateSpaceIds - sp.id) } }) }
    }
}

@Composable
internal fun SiteShortcutsCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    var kw by remember { mutableStateOf("") }; var nm by remember { mutableStateOf("") }; var tpl by remember { mutableStateOf("") }; var shortcutNote by remember { mutableStateOf("") }
    SettingCard("Site shortcuts", "Type a keyword to open a website, or a keyword, a space and your search: \"yt cats\" searches YouTube. To make a searching shortcut, put %s where the search words go.") {
        SettingSwitch("Double-tap space for site search", "Type a keyword and tap space twice to start a site search.", f.doubleTapSpaceSiteSearch, { v -> upd { it.copy(doubleTapSpaceSiteSearch = v) } })
        f.siteSearchShortcuts.forEach { s -> Row(verticalAlignment = Alignment.CenterVertically) { Text("${s.keyword} → ${s.name}", Modifier.weight(1f)); TextButton({ upd { it.copy(siteSearchShortcuts = it.siteSearchShortcuts - s) } }) { Text("Remove") } } }
        OutlinedTextField(kw, { kw = it.lowercase() }, label = { Text("Keyword (letters, 1–12)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(nm, { nm = it }, label = { Text("Name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(tpl, { tpl = it }, label = { Text("Website address (add %s to search it)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button({
            val n = SiteSearch.prepare(kw, nm, tpl)
            if (SiteSearch.valid(n)) {
                upd { it.copy(siteSearchShortcuts = SiteSearch.add(it.siteSearchShortcuts, n)) }; kw = ""; nm = ""; tpl = ""
                shortcutNote = "Added. Type \"${n.keyword}\" in the search box to use it."
            } else shortcutNote = "Not added. The keyword needs 1 to 12 letters or numbers with no spaces, and the website address can't be empty."
        }) { Text("Add shortcut") }
        if (shortcutNote.isNotEmpty()) Text(shortcutNote, fontSize = 13.sp)
    }
}

@Composable
internal fun ReaderMediaCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    SettingCard("Reader & media", "Reader mode text and the speed of video and audio.") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("default" to "Default", "serif" to "Serif", "mono" to "Monospace").forEach { (id, l) -> HChip(f.readerFont == id, { upd { it.copy(readerFont = id) } }, { Text(l) }) } }
        SettingSwitch("Justified reader text", "Even left and right edges in Reader mode.", f.readerJustify, { v -> upd { it.copy(readerJustify = v) } })
        SettingSwitch("Mini Player", "Shows play/pause, 10-second skips and speed for the video or audio on the page you are viewing. It only reads the page's own player.", f.miniPlayer, { v -> upd { it.copy(miniPlayer = v) } })
        Text("Playback speed", Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { PlaybackSpeed.options.forEach { sp -> HChip(f.playbackSpeed == sp, { upd { it.copy(playbackSpeed = sp) }; vm.reapplySiteAppearance() }, { Text(PlaybackSpeed.label(sp)) }) } }
    }
}

@Composable
internal fun BlockingCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    SettingCard("Blocking", "Extra blocking on top of your protection level. Per-site choices are in Website appearance & site settings.") {
        SettingSwitch("Block cookie banners", "Hides cookie consent pop-ups where possible.", f.blockCookieBanners, { v -> upd { it.copy(blockCookieBanners = v) } })
        Text("Long-press Reload (or Ctrl + Shift + R) to reload a page once without blocking.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun LinksCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    SettingCard("Links", "What happens when a link could open in another app.") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("ask" to "Ask", "open_in_app" to "Open in app", "stay_in_browser" to "Stay in Hydrogen").forEach { (id, l) -> HChip(f.appLinks == id, { upd { it.copy(appLinks = id) } }, { Text(l) }) } }
    }
}

@Composable
internal fun SharedSyncCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) { runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; upd { it.copy(sharedSyncUri = u.toString()) } } }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) { runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; upd { it.copy(sharedSyncUri = u.toString()) } } }
    SettingCard("Shared sync format", "A versioned file that Hydrogen on Android, iOS and macOS can share. There is no Mac companion or server in this app: the file moves through a folder you already sync.") {
        SettingSwitch("Bookmarks", "Include bookmarks.", f.syncBookmarks, { v -> upd { it.copy(syncBookmarks = v) } })
        SettingSwitch("Spaces", "Include Spaces (never Private Spaces).", f.syncSpaces, { v -> upd { it.copy(syncSpaces = v) } })
        SettingSwitch("Compatible settings", "Include only settings that mean the same on every platform.", f.syncSettings, { v -> upd { it.copy(syncSettings = v) } })
        Text(f.sharedSyncUri?.let { "File chosen." } ?: "No file chosen.", fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ pick.launch(arrayOf("application/json", "*/*")) }, Modifier.weight(1f)) { Text("Choose file", maxLines = 1) }
            OutlinedButton({ create.launch("hydrogen-sync.json") }, Modifier.weight(1f)) { Text("New file", maxLines = 1) }
        }
        Button({ vm.message = vm.sharedSyncNow() }, Modifier.fillMaxWidth(), enabled = f.sharedSyncUri != null) { Text("Sync now") }
    }
}

@Composable
internal fun CleanUpCard(vm: BrowserViewModel) {
    var cleanup by remember { mutableStateOf(setOf<ImportTools.Storage>()) }
    SettingCard("Clean up storage", "Frees space. Saved passwords, passkeys and logins are never removed.") {
        listOf(ImportTools.Storage.WebCache, ImportTools.Storage.Thumbnails, ImportTools.Storage.DownloadsList, ImportTools.Storage.RecapData, ImportTools.Storage.Cookies).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(s in cleanup, { on -> cleanup = if (on) cleanup + s else cleanup - s }); Text(s.label, fontSize = 14.sp) }
        }
        Button({ vm.message = vm.cleanupStorage(cleanup); cleanup = emptySet() }, enabled = cleanup.isNotEmpty()) { Text("Clean up") }
    }
}

@Composable
internal fun RecapNotifyCard(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    fun upd(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.recapNotifyCheck() }
    val ctx = LocalContext.current
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    SettingCard("Recap notifications", "Off by default. Each kind is separate. Notices appear the next time you open Hydrogen; nothing is sent from your device.") {
        fun needPerm() { if (android.os.Build.VERSION.SDK_INT >= 33 && !com.thebrowser.RecapNotifier.allowed(ctx)) perm.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        SettingSwitch("Weekly recaps", "Tell me when my Hydrogen Weekly is ready.", f.recapNotifyWeekly, { v -> if (v) needPerm(); upd { it.copy(recapNotifyWeekly = v) } })
        SettingSwitch("Annual recap", "Tell me when my Hydrogen Annual is ready.", f.recapNotifyAnnual, { v -> if (v) needPerm(); upd { it.copy(recapNotifyAnnual = v) } })
        SettingSwitch("Achievement unlocks", "Tell me when I unlock a badge.", f.recapNotifyAchievements, { v -> if (v) needPerm(); upd { it.copy(recapNotifyAchievements = v) } })
    }
}

// ------------------------------------------------------------------ Website appearance & site settings

@Composable
private fun AppearanceEditor(a: SiteAppearance, onChange: (SiteAppearance) -> Unit) {
    val fonts = listOf("" to "Page's own", "Georgia" to "Georgia", "Verdana" to "Verdana", "'Courier New'" to "Courier", "'Trebuchet MS'" to "Trebuchet")
    Text("Font family", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { fonts.forEach { (v, l) -> HChip(a.fontFamily == v, { onChange(a.copy(fontFamily = v)) }, { Text(l) }) } }
    Text("Text size: ${a.fontScalePercent}%", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Slider(a.fontScalePercent.toFloat(), { onChange(a.copy(fontScalePercent = (it / 10).toInt() * 10)) }, valueRange = 50f..300f)
    Text("Minimum text size: ${if (a.minFontPx == 0) "off" else "${a.minFontPx} px"}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Slider(a.minFontPx.toFloat(), { onChange(a.copy(minFontPx = it.toInt().let { v -> if (v < 8) 0 else v })) }, valueRange = 0f..32f)
    OutlinedTextField(a.backgroundColor, { onChange(a.copy(backgroundColor = it.trim())) }, label = { Text("Background colour (#RRGGBB)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = a.backgroundColor.isNotEmpty() && !Regex("#[0-9a-fA-F]{6}").matches(a.backgroundColor))
    OutlinedTextField(a.textColor, { onChange(a.copy(textColor = it.trim())) }, label = { Text("Text colour (#RRGGBB)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = a.textColor.isNotEmpty() && !Regex("#[0-9a-fA-F]{6}").matches(a.textColor))
    SettingSwitch("Dark webpages", "Darkens pages for night reading. Photos and video keep their real colours.", a.darkPage, { onChange(a.copy(darkPage = it)) })
}

@Composable
fun SiteLookSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    val host = state.activeTab?.url?.let { com.thebrowser.core.atc.AirTrafficControl.hostOf(it) }?.removePrefix("www.")
    fun apply(g: (FeatureSettings) -> FeatureSettings) { vm.updateFeatures(g); vm.reapplySiteAppearance() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        allSitesItems(vm, state)
        item { SettingCard("Website appearance (all sites)", "Changes how websites look. Hydrogen's own font and theme are set in Appearance and are not affected.") {
            AppearanceEditor(f.globalAppearance) { a -> apply { it.copy(globalAppearance = a) } }
            TextButton({ apply { SiteAppearanceCss.reset(it, null) } }) { Text("Reset all website appearance") }
        } }
        if (host != null) {
            val cur = f.siteAppearance[host] ?: SiteAppearance()
            item { SettingCard("Site settings: $host", "Overrides for this site only. Anything you leave on its default follows the settings above.") {
                Text("Appearance", style = MaterialTheme.typography.titleSmall)
                AppearanceEditor(cur) { a -> apply { SiteAppearanceCss.setForSite(it, host, a) } }
                TextButton({ apply { SiteAppearanceCss.reset(it, host) } }) { Text("Reset appearance for $host") }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Blocking", style = MaterialTheme.typography.titleSmall)
                val c = SiteBlocking.controlsFor(f, host) ?: SiteControls()
                fun site(g: (SiteControls) -> SiteControls) = vm.updateFeatures { SiteBlocking.update(it, host, g) }
                Tri("Trackers", c.blockTrackers) { v -> site { it.copy(blockTrackers = v) } }
                Tri("Ads", c.blockAds) { v -> site { it.copy(blockAds = v) } }
                Tri("Cookie banners", c.blockCookieBanners) { v -> site { it.copy(blockCookieBanners = v) } }
                Tri("Block pop-ups", c.blockPopups) { v -> site { it.copy(blockPopups = v) } }
                Tri("Scripts", c.blockScripts) { v -> site { it.copy(blockScripts = v) } }
                Tri("Third-party cookies", c.blockThirdPartyCookies) { v -> site { it.copy(blockThirdPartyCookies = v) } }
                SettingSwitch("Protection off for this site", "Turns Hydrogen's blocking off on this site (the same switch as the shield menu).", !vm.siteShieldOn(host), { vm.toggleSiteShield(host) })
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Permissions", style = MaterialTheme.typography.titleSmall)
                PermissionKinds.all.filter { it.support != "unsupported" }.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(k.label, Modifier.weight(1f))
                        listOf("ask" to "Ask", "allow" to "Allow", "block" to "Block").forEach { (id, l) -> HChip((c.permissionOverrides[k.id] ?: "ask") == id, { site { SiteBlocking.setPermission(it, k.id, id) } }, { Text(l, fontSize = 12.sp) }, Modifier.padding(start = 4.dp)) }
                    }
                }
            } }
        } else item { Text("Open a website to change its own settings.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        val sites = (f.siteAppearance.keys + f.siteControls.keys).sorted()
        if (sites.isNotEmpty()) item { SettingCard("Sites with their own settings", "Sites you changed.") {
            sites.forEach { h -> Row(verticalAlignment = Alignment.CenterVertically) { Text(h, Modifier.weight(1f)); TextButton({ apply { SiteAppearanceCss.reset(it, h).copy(siteControls = it.siteControls - h) } }) { Text("Reset") } } }
        } }
    }
}
