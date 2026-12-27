package com.thebrowser.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent as AndroidIntent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.ai.SecretStore
import com.thebrowser.core.util.SearchEngines
import com.thebrowser.core.sync.SyncScope
import kotlinx.coroutines.launch

@Composable
fun ManagePanel(vm: BrowserViewModel, section: ManageSection) {
    val sections = ManageSection.values().filter { it != ManageSection.Recap } // Recap has its own screen
    var sectionMenuOpen by remember { mutableStateOf(false) }
    var settingsQuery by remember { mutableStateOf("") }
    // decorFitsSystemWindows = false lets safeDrawingPadding handle the keyboard, so the header and the search box stay put
    // and the list shrinks, instead of the whole window sliding up with its top cut off.
    Dialog(onDismissRequest = { vm.manage = null }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        SideEffect { dialogWindow?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE) }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = HSpace.x3, vertical = HSpace.x2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton({ vm.manage = null }) { Icon(Icons.Default.Close, "Close") }
                    Text(
                        section.label,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box {
                        TextButton(onClick = { sectionMenuOpen = true }) {
                            Text("Sections")
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = sectionMenuOpen,
                            onDismissRequest = { sectionMenuOpen = false },
                        ) {
                            sections.forEachIndexed { i, item ->
                                if (i == 0 || sections[i - 1].group != item.group) {
                                    if (i > 0) HorizontalDivider()
                                    DropdownMenuItem(text = { Text(item.group, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }, onClick = {}, enabled = false)
                                }
                                DropdownMenuItem(
                                    text = { Text(item.label) },
                                    leadingIcon = {
                                        if (item == section) Icon(Icons.Default.Check, contentDescription = null)
                                    },
                                    onClick = { sectionMenuOpen = false; vm.manage = item },
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                // History has its own "Search history" box, so the settings search is not shown there (two search bars were confusing).
                val showSettingsSearch = section != ManageSection.History
                if (showSettingsSearch) OutlinedTextField(
                    settingsQuery, { settingsQuery = it }, Modifier.fillMaxWidth().padding(horizontal = HSpace.x3, vertical = 6.dp), singleLine = true,
                    placeholder = { Text("Search settings") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = { if (settingsQuery.isNotEmpty()) IconButton({ settingsQuery = "" }) { Icon(Icons.Default.Close, "Clear") } },
                )
                if (showSettingsSearch && settingsQuery.isNotBlank()) SettingsSearchResults(settingsQuery) { vm.manage = it; settingsQuery = "" } else {
                    // Not selectable on purpose: dialogs opened from here would join the selection and crash Compose.
                    Column(Modifier.fillMaxSize().padding(horizontal = HSpace.x4, vertical = HSpace.x3)) {
                    when (section) {
                        ManageSection.Security -> SecuritySection(vm)
                        ManageSection.Permissions -> PermissionsSection(vm)
                        ManageSection.Passwords -> Column(Modifier.verticalScroll(rememberScrollState())) { PasskeysCard(vm); PasswordsSection(vm) }
                        ManageSection.Spaces -> SpacesSection(vm)
                        ManageSection.Profiles -> ProfilesSection(vm)
                        ManageSection.Routing -> RoutingSection(vm)
                        ManageSection.Bookmarks -> BookmarksSection(vm)
                        ManageSection.Favourites -> FavouritesSection(vm)
                        ManageSection.DefaultApps -> DefaultAppsSection(vm)
                        ManageSection.History -> HistorySection(vm)
                        ManageSection.Downloads -> DownloadsSection(vm)
                        ManageSection.Notes -> NotesSection(vm)
                        ManageSection.Reading -> ReadingSection(vm)
                        ManageSection.Archive -> ArchiveSection(vm)
                        ManageSection.Collections -> FeedsSection(vm)
                        ManageSection.Library -> LibrarySection(vm)
                        ManageSection.Import -> ImportSection(vm)
                        ManageSection.Extensions -> ExtensionsSection(vm)
                        ManageSection.Sync -> Column(Modifier.verticalScroll(rememberScrollState())) { SyncSection(vm); SharedSyncCard(vm) }
                        ManageSection.Privacy -> PrivacySection(vm)
                        ManageSection.Browsing -> BrowsingSection(vm)
                        ManageSection.Ai -> AiSection(vm)
                        ManageSection.Agents -> AgentsSection(vm)
                        ManageSection.AgentCentre -> AgentCentreScreen(vm)
                        ManageSection.Appearance -> AppearanceSection(vm)
                        ManageSection.Layout -> ToolbarHomeSection(vm)
                        ManageSection.DailyHydrogen -> DailyHydrogenSection()
                        ManageSection.About -> AboutSection(vm)
                        ManageSection.Recap -> RecapSection(vm)
                        ManageSection.AppIcon -> AppIconScreen(vm)
                        ManageSection.HomeMenu -> HomeMenuEditor(vm)
                        ManageSection.SiteLook -> SiteLookSection(vm)
                        ManageSection.TabsDevices -> TabsDevicesSection(vm)
                    }
                    }
                }
            }
        }
    }
}

@Composable private fun Label(text: String) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = HSpace.x6, bottom = HSpace.x2))

@Composable
private fun SpacesSection(vm: BrowserViewModel) = SpacesList(vm)

@Composable
private fun ProfilesSection(vm: BrowserViewModel) = ProfilesList(vm)

@Composable
private fun RoutingSection(vm: BrowserViewModel) = RulesList(vm)

@Composable
private fun BookmarksSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var q by remember { mutableStateOf("") }
    var folderFor by remember { mutableStateOf<String?>(null) }
    val pid = state.activeSpace.profileId
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        uri?.let { context.contentResolver.openOutputStream(it)?.use { o -> o.write(vm.exportBookmarksHtml().toByteArray()) }; vm.message = "Bookmarks exported." }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            val html = context.contentResolver.openInputStream(it)?.bufferedReader()?.readText().orEmpty()
            vm.message = "Imported ${vm.importBookmarksHtml(html)} new bookmarks."
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ importer.launch(arrayOf("text/html", "*/*")) }) { Text("Import (HTML)") }
        OutlinedButton({ exporter.launch("hydrogen-bookmarks.html") }) { Text("Export (HTML)") }
    }
    var shareMenu by remember { mutableStateOf(false) }
    var addFolder by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val folders = state.bookmarks.filter { it.profileId == pid && it.folder.isNotBlank() }.map { it.folder }.distinct().sorted()
        Box {
            OutlinedButton({ if (folders.isEmpty()) vm.message = "Put some bookmarks in a folder first: tap \"No folder\" beside a bookmark." else shareMenu = true }) { Text("Share a folder") }
            DropdownMenu(shareMenu, { shareMenu = false }) {
                folders.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { shareMenu = false; vm.shareFolder(name) }) }
            }
        }
        OutlinedButton({ addFolder = true }) { Text("Add shared folder") }
    }
    if (addFolder) {
        var pasted by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { addFolder = false }, title = { Text("Add shared folder") },
            text = { OutlinedTextField(pasted, { pasted = it }, Modifier.fillMaxWidth(), label = { Text("Paste what you were sent") }, maxLines = 6) },
            confirmButton = { TextButton({ addFolder = false; vm.offerSharedFolder(pasted) }) { Text("Next") } },
            dismissButton = { TextButton({ addFolder = false }) { Text("Cancel") } })
    }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Search bookmarks") }, singleLine = true)
    val list = state.bookmarks.filter { it.profileId == pid && (q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true)) }
    LazyColumn(Modifier.padding(top = 8.dp)) {
        if (list.isEmpty()) item { Text("No bookmarks in this Profile.") }
        items(list, key = { it.id }) { b ->
            Row(Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.navigate(b.url, inNewTab = true) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(b.title.ifBlank { b.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(b.url, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton({ vm.toggleBookmarkFavourite(b.id) }) { Icon(Icons.Default.Star, if (b.favourite) "Remove from favourites" else "Add to favourites", tint = if (b.favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                TextButton({ folderFor = b.id }) { Text(b.folder.ifBlank { "No folder" }, fontSize = 11.sp) }
                IconButton({ vm.removeBookmark(b.id) }) { Icon(Icons.Default.Delete, "Delete") }
            }
        }
    }
    folderFor?.let { id ->
        NameDialog("Folder name (blank = none)", state.bookmarks.firstOrNull { it.id == id }?.folder.orEmpty(), "Save", { folderFor = null }) { vm.moveBookmarkToFolder(id, it); folderFor = null }
    }
}

@Composable
private fun HistorySection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val pid = state.activeSpace.profileId
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Search history") }, singleLine = true)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val now = System.currentTimeMillis()
        AssistChip({ vm.clearHistory(pid, now - 3_600_000L) }, { Text("Clear last hour") })
        AssistChip({ vm.clearHistory(pid, now - 86_400_000L) }, { Text("Clear 24 hours") })
        AssistChip({ vm.clearHistory(pid, now - 7 * 86_400_000L) }, { Text("Clear 7 days") })
        AssistChip({ vm.clearHistory(pid, null) }, { Text("Clear all") })
    }
    // Filtering and sorting happen once per change, not on every frame while scrolling.
    val history = state.history
    val mine = remember(history, pid) { history.filter { it.profileId == pid }.sortedByDescending { it.time } }
    val list = remember(mine, q) { (if (q.isBlank()) mine else mine.filter { it.title.contains(q, true) || it.url.contains(q, true) }).take(300) }
    if (q.isNotBlank()) OutlinedButton({ vm.findInHistoryWithAi(q, mine) }) { Text("Describe it to the AI instead") }
    HistoryTimeline(vm, list)
}

@Composable
private fun PrivacySection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    val context = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { TitleWithInfo("Privacy settings", "Blocking trackers, protecting websites and block lists are in the Security section. Website permissions, like camera and location, have their own section.") }
        item { SettingSwitch("Allow screenshots", "When this is off, Android blocks screenshots and screen recordings of the browser, and the browser looks blank in your recent apps. Turn it off to keep what you are reading private.", s.allowScreenshots, { v -> vm.updateSettings { it.copy(allowScreenshots = v) } }) }
        item { Label("Private browsing") }
        item { PrivacyDataCard(vm) }
        item { SettingSwitch("Lock private tabs when I leave the app", "Opening them again needs your fingerprint, face or phone PIN.", s.privateAutoLock, { v -> vm.updateSettings { it.copy(privateAutoLock = v) } }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.lockPrivate() }) { Text("Lock now") }
                OutlinedButton({ vm.clearAllPrivate() }) { Text("Clear all private sessions") }
            }
            InfoNote(title = "Private tabs", body = "Private tabs are erased when you close the last one. They don't save history, cookies, site data or passwords. They don't hide what you do from websites, your Wi-Fi or your internet provider.")
        }
        item { CleanUpCard(vm) }
        item { Label("Secure DNS") }
        item {
            InfoNote(title = "Private DNS", body = "Private DNS hides which websites you look up from other people on the network. Hydrogen follows the Private DNS setting of your phone. You can change it in your phone's network settings, and the Security Check tells you if it is on.")
            OutlinedButton({ runCatching { context.startActivity(AndroidIntent(AndroidSettings.ACTION_WIRELESS_SETTINGS)) } }) { Text("Open network settings") }
        }
        item { Label("Cookies (current Profile)") }
        item { OutlinedButton({ vm.clearCookies(state.activeSpace.profileId) }) { Text("Clear cookies") } }
        item { AutoVpnCard(vm) }
        item { TelemetryCard() }
        item { InfoNote(title = "Always on", body = "Hydrogen always checks for dangerous websites, blocks unsafe content and pop-ups, and asks you before a website uses your camera, microphone or location.") }
    }
}

/** Search, links and how pages behave. (Moved out of Privacy so each section holds one kind of setting.) */
@Composable
private fun BrowsingSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    val context = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { Label("Search engine") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SearchEngines.all.forEach { (id, v) -> HChip(s.searchEngine == id, { vm.updateSettings { it.copy(searchEngine = id) } }, { Text(v.first) }) }
            }
        }
        item { SettingSwitch("Search suggestions", "Shows ideas as you type. What you type is sent to your search engine so it can suggest things.", s.searchSuggestions, { v -> vm.updateSettings { it.copy(searchSuggestions = v) } }) }
        item { SettingSwitch("Open well-known sites directly", "Typing just a site name, like youtube or gmail, opens that site instead of showing search results. Anything it does not recognise is searched as usual.", s.searchToPage, { v -> vm.updateSettings { it.copy(searchToPage = v) } }) }
        item { SettingSwitch("Block Google AI Overviews", "Stops Google from putting an AI-written answer above your search results. Google searches open in its plain Web view: just the links, without AI Overviews. Images, News and the other tabs work as usual. It only affects Google.", s.blockAiOverviews, { v -> vm.updateSettings { it.copy(blockAiOverviews = v) } }) }
        item { SiteShortcutsCard(vm) }
        item { Label("Links") }
        item { SettingSwitch("Preview links in a small window", "Press and hold a link to read it in a small window on top of the page, without leaving it. From there you can open it as a normal tab.", s.linkPreviews, { v -> vm.updateSettings { it.copy(linkPreviews = v) } }) }
        item { SettingSwitch("Open links from other apps in a small window", "Links you tap in other apps open in a small pop-up window instead of a full tab.", s.littleWindowForExternal, { v -> vm.updateSettings { it.copy(littleWindowForExternal = v) } }) }
        item { LinksCard(vm) }
        item { Label("Reading and media") }
        item { SettingSwitch("Open articles in Reader view", "When you open a news story or blog post, it shows in the clean Reader view by itself. Close it to see the normal page.", s.features.autoReader, { v -> vm.updateFeatures { it.copy(autoReader = v) } }) }
        item { ReaderMediaCard(vm) }
        item { Label("Page tools") }
        item { HiddenItemsCard(vm) }
        item { Label("Find in page colour") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FindJs.palette.forEach { (name, c) ->
                    HChip(s.findColor == name, { vm.updateSettings { it.copy(findColor = name) } }, {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(c.first)), androidx.compose.foundation.shape.CircleShape))
                            Text(" " + name.replaceFirstChar { it.uppercase() })
                        }
                    })
                }
            }
        }
        item { InfoNote(title = "Find in page colour", body = "The colour that highlights what you search for with Find in page. The match you are on is a stronger shade. This finder looks at the text of the page itself, not inside embedded frames.") }
        item { SettingSwitch("Google Docs focus mode", "In Google Docs, pick your font and size first. Once you start typing, the Docs toolbars, menus and ruler go away, and the browser toolbar and status bar hide too, so only the page is left. A small menu button at the top right brings everything back. It works on docs.google.com documents only.", s.docsFocusMode, { v -> vm.updateSettings { it.copy(docsFocusMode = v) } }) }
        item { Label("Spelling help in text boxes") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("default" to "Phone default", "on" to "On", "off" to "Off").forEach { (id, l) -> HChip(s.spellMode == id, { vm.updateSettings { it.copy(spellMode = id) } }, { Text(l) }) }
            }
        }
        item {
            val ctx = LocalContext.current
            Column {
                OutlinedTextField(s.spellLang, { v -> vm.updateSettings { it.copy(spellLang = v.trim().take(12)) } }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Language (for example en-GB, ur, fr)") }, enabled = s.spellMode == "on")
                InfoNote(title = "Spelling help", body = "Turns the spell-check underline on or off in website text boxes, and can set the language it checks. The suggestions themselves come from your phone's spell checker, so it must be switched on in Android: Settings → System → Languages & input → Spell checker.")
                OutlinedButton({ runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Open keyboard settings") }
            }
        }
        item { Label("Summarise with a gesture") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("off" to "Off", "three_tap" to "Three-finger tap", "two_long" to "Two-finger hold", "pinch" to "Pinch in").forEach { (id, l) -> HChip(s.summaryGesture == id, { vm.updateSettings { it.copy(summaryGesture = id) } }, { Text(l) }) }
            }
        }
        item { InfoNote(title = "Summarise with a gesture", body = "Touch the page with three fingers at once, or hold two fingers still for a moment, to get a short summary from the AI assistant. It sends the page text to your chosen AI company, and you will see what is sent first. It does not work in private tabs.") }
    }
}

/** The network speed readout: part of the toolbar settings. */
internal fun androidx.compose.foundation.lazy.LazyListScope.appearanceExtraItems(vm: BrowserViewModel, s: com.thebrowser.core.model.Settings) {
        item { Label("Network speed in the toolbar") }
        item {
            val n = s.netSpeed
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("off" to "Off", "link" to "Wi-Fi link rate", "measured" to "Measured speed").forEach { (id, l) -> HChip(n.mode == id, { vm.updateSettings { it.copy(netSpeed = it.netSpeed.copy(mode = id)) } }, { Text(l) }) }
            }
            InfoNote(title = "Wi-Fi speed", body = when (n.mode) { "link" -> "Shows how fast your phone is connected to your Wi-Fi router. This is not your real internet speed, and nothing is downloaded."; "measured" -> "Downloads a small test file every ${n.intervalSeconds} seconds to measure your real internet speed. The test website can see your IP address, and it uses some data."; else -> "The speed display is off." })
            if (n.mode != "off") SettingSwitch("Only check on Wi-Fi", "Skips the speed check on mobile data so it doesn't use your data plan.", n.wifiOnly, { v -> vm.updateSettings { it.copy(netSpeed = it.netSpeed.copy(wifiOnly = v)) } })
            if (n.mode == "measured") OutlinedTextField(n.testUrl, { v -> vm.updateSettings { it.copy(netSpeed = it.netSpeed.copy(testUrl = v.trim())) } }, Modifier.fillMaxWidth(), label = { Text("HTTPS test file URL") }, singleLine = true)
            if (vm.netSpeed.detail.isNotBlank() && n.mode != "off") Text(vm.netSpeed.detail, fontSize = 11.sp)
        }
}

@Composable
private fun AboutSection(vm: BrowserViewModel) {
    Text("Hydrogen 0.2.0", fontSize = 18.sp)
    Text("Active engine: ${vm.engine.displayName}", Modifier.padding(top = 6.dp))
    EngineSwitch(vm)
    Text(if (vm.engine.supportsIsolatedProfiles) "Separate profiles: supported" else "Separate Profiles: not available with this browser engine", fontSize = 13.sp)
    Label("Not built yet")
    InfoNote(title = "Not available yet", body = "Not available yet: some advanced Chrome add-ons, signing in to sync across devices, changing Private DNS inside Hydrogen, and saving article pictures for offline reading.")
}


@Composable
private fun DownloadsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            runCatching { context.contentResolver.takePersistableUriPermission(it, AndroidIntent.FLAG_GRANT_READ_URI_PERMISSION or AndroidIntent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            vm.updateSettings { s -> s.copy(downloadTreeUri = it.toString()) }
        }
    }
    SettingSwitch("Open PDFs inside Hydrogen", "Lets you read, draw on, fill in and sign PDFs, then save a copy. Turn this off to download PDFs instead.", state.settings.openPdfInViewer, { v -> vm.updateSettings { it.copy(openPdfInViewer = v) } })
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (state.settings.downloadTreeUri == null) "Saved to: Downloads" else "Saved to: your chosen folder", Modifier.weight(1f), fontSize = 13.sp)
        TextButton({ picker.launch(null) }) { Text("Choose folder") }
        if (state.settings.downloadTreeUri != null) TextButton({ vm.updateSettings { it.copy(downloadTreeUri = null) } }) { Text("Reset") }
    }
    LazyColumn {
        if (vm.downloads.items.isEmpty()) item { Text("No downloads yet.") }
        items(vm.downloads.items.toList(), key = { it.id }) { d ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(d.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (d.status == "running" || d.status == "paused") {
                    if (d.total > 0) LinearProgressIndicator(progress = { (d.received.toFloat() / d.total).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Text("${d.status}${d.error?.let { " — $it" }.orEmpty()} · ${d.received / 1024} KB${if (d.total > 0) " of ${d.total / 1024} KB" else ""}", fontSize = 11.sp)
                Row {
                    when (d.status) {
                        "running" -> TextButton({ vm.downloads.pause(d.id) }) { Text("Pause") }
                        "paused", "failed" -> TextButton({ vm.downloads.resume(d.id) }) { Text("Resume") }
                        "done" -> d.savedUri?.let { u ->
                            TextButton({
                                runCatching {
                                    val category = if (d.mime?.startsWith("audio/") == true) "music" else "documents"
                                    val preferred = state.settings.defaultApps[category]
                                    val open = AndroidIntent(AndroidIntent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(u), d.mime ?: "*/*").addFlags(AndroidIntent.FLAG_GRANT_READ_URI_PERMISSION)
                                    if (preferred != null) open.setPackage(preferred)
                                    context.startActivity(open)
                                }.onFailure { vm.message = "The selected app cannot open this file. Choose another app in Settings → Default apps." }
                            }) { Text("Open") }
                        }
                    }
                    if (d.status == "running" || d.status == "paused") TextButton({ vm.downloads.cancel(d.id) }) { Text("Cancel") }
                    TextButton({ vm.downloads.remove(d.id) }) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
private fun NotesSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pid = state.activeSpace.profileId
    var editing by remember { mutableStateOf<String?>(null) }
    var newNote by remember { mutableStateOf(false) }
    val note = state.notes.firstOrNull { it.id == editing }
    if (note != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ editing = null }) { Text("‹ Notes") }
            Spacer(Modifier.weight(1f))
            TextButton({ vm.clipToNote(note.id) }) { Text("Clip current page") }
            TextButton({ vm.deleteNote(note.id); editing = null }) { Text("Delete") }
        }
        OutlinedTextField(note.title, { v -> vm.updateNote(note.id) { it.copy(title = v) } }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
        OutlinedTextField(note.body, { v -> vm.updateNote(note.id) { it.copy(body = v) } }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp), label = { Text("Notes") })
        Label("Research board — ${note.clips.size} clip(s)")
        LazyColumn {
            items(note.clips) { cl ->
                Column(Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.navigate(cl.url, inNewTab = true) }.padding(vertical = 6.dp)) {
                    Text(cl.title.ifBlank { cl.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (cl.text.isNotBlank()) Text("“${cl.text.take(160)}”", fontSize = 12.sp)
                    Text(cl.url, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    } else {
        Button({ newNote = true }) { Text("New note") }
        LazyColumn(Modifier.padding(top = 8.dp)) {
            items(state.notes.filter { it.profileId == pid }, key = { it.id }) { n ->
                Column(Modifier.fillMaxWidth().springClickable { editing = n.id }.padding(vertical = 8.dp)) {
                    Text(n.title, fontSize = 16.sp)
                    Text("${n.clips.size} clips · ${n.body.take(60)}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (newNote) NameDialog("New note", "", "Create", { newNote = false }) { editing = vm.addNote(it); newNote = false }
}

@Composable
private fun ReadingSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pid = state.activeSpace.profileId
    TitleWithInfo("Saved articles", "You can read saved articles without internet. Pictures in them still need internet.")
    LazyColumn(Modifier.padding(top = 8.dp)) {
        val list = state.articles.filter { it.profileId == pid }
        if (list.isEmpty()) item { Text("Nothing saved yet.") }
        items(list, key = { it.id }) { a ->
            Row(Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.openSaved(a.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${a.wordCount} words · ${AirTrafficControlHost.of(a.url)}", fontSize = 11.sp)
                }
                IconButton({ vm.deleteSaved(a.id) }) { Icon(Icons.Default.Delete, "Delete") }
            }
        }
    }
}

private object AirTrafficControlHost { fun of(url: String) = com.thebrowser.core.atc.AirTrafficControl.hostOf(url) ?: url }

@Composable
private fun ExtensionsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::installExtension) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            TitleWithInfo("Browser add-ons", "Add-ons are installed from ZIP files. They only run on websites you allow, and never in private tabs. Some advanced Chrome add-on features don't work in Hydrogen.")
            if (!vm.engine.supportsContentScripts) InfoNote(title = "Add-ons unavailable", body = "Your browser engine can't run add-ons right now. Update \"Android System WebView\" in the Play Store and try again.")
            Button({ picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) }, Modifier.padding(vertical = 8.dp), enabled = vm.engine.supportsContentScripts) { Text("Add / update extension (.zip)") }
        }
        items(state.extensions, key = { it.id }) { e ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${e.name} ${e.version}", Modifier.weight(1f), fontSize = 15.sp)
                        Switch(e.enabled, { vm.toggleExtension(e.id) }, enabled = e.granted && e.allowedPatterns.isNotEmpty())
                    }
                    Text("Publisher: ${e.publisher.ifBlank { "not stated" }} (self-declared in the extension, not verified)" + if (e.homepage.isNotBlank()) " · ${e.homepage}" else "", fontSize = 11.sp)
                    if (e.permissions.isNotEmpty()) Text("Permissions: ${e.permissions.joinToString()}", fontSize = 11.sp)
                    if (e.optionalPermissions.isNotEmpty()) Text("Optional (not grantable here): ${e.optionalPermissions.joinToString()}", fontSize = 11.sp)
                    if (e.findings.isNotEmpty()) { Text("Safety checks (a quick look, not a virus scan)", fontSize = 11.sp, color = MaterialTheme.colorScheme.error); e.findings.take(8).forEach { Text("• $it", fontSize = 11.sp) } }
                    if (e.unsupported.isNotEmpty()) Text("Won't work: ${e.unsupported.joinToString("; ")}", fontSize = 11.sp)
                    Text("Sites it may run on:", fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    if (e.hostPatterns.isEmpty()) Text("(none requested)", fontSize = 11.sp)
                    e.hostPatterns.forEach { pat ->
                        val broad = com.thebrowser.core.ext.ExtensionManifest.isBroad(pat)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(pat in e.allowedPatterns, { on -> vm.setExtensionPatterns(e.id, if (on) e.allowedPatterns + pat else e.allowedPatterns - pat) }, enabled = e.granted)
                            Text(pat + if (broad) "  ⚠ every website" else "", Modifier.padding(start = 8.dp), fontSize = 12.sp, color = if (broad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Row {
                        if (!e.granted) TextButton({ vm.extensionToApprove = e }) { Text("Review & enable") }
                        TextButton({ vm.removeExtension(e.id) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncSection(vm: BrowserViewModel) {
    val context = LocalContext.current
    var scope by remember { mutableStateOf(SyncScope()) }
    var pass by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { context.contentResolver.openOutputStream(it)?.use { o -> o.write(vm.exportSync(scope, pass).toByteArray()) }; status = "Exported." }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { status = vm.importSync(context.contentResolver.openInputStream(it)?.bufferedReader()?.readText().orEmpty(), pass) }
    }
    InfoNote(title = "Sync between devices", body = "Local-first, no account. Save a sync file into a folder you already sync (Google Drive, Dropbox, iCloud Drive via Files) and import it on another device. Merging adds missing items; existing items are kept.")
    Label("What to include")
    @Composable fun toggle(label: String, v: Boolean, set: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) { Switch(v, set); Text(label, Modifier.padding(start = 8.dp), fontSize = 13.sp) }
    toggle("Bookmarks", scope.bookmarks) { scope = scope.copy(bookmarks = it) }
    toggle("Spaces", scope.spaces) { scope = scope.copy(spaces = it) }
    toggle("Tab groups", scope.groups) { scope = scope.copy(groups = it) }
    toggle("Air Traffic rules", scope.rules) { scope = scope.copy(rules = it) }
    toggle("Reading list (index only)", scope.readingList) { scope = scope.copy(readingList = it) }
    toggle("Preferences", scope.settings) { scope = scope.copy(settings = it) }
    toggle("Notes (sensitive)", scope.notes) { scope = scope.copy(notes = it) }
    toggle("Browsing history (sensitive)", scope.history) { scope = scope.copy(history = it) }
    toggle("Open tabs (so your other devices can open them)", scope.openTabs) { scope = scope.copy(openTabs = it) }
    InfoNote(title = "What is not included", body = "Passwords, cookies, logins and your Gemini key are never included.")
    OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Password for the file (optional, locks the file)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        Button({ exporter.launch("hydrogen-sync.json") }) { Text("Export sync file") }
        OutlinedButton({ importer.launch(arrayOf("application/json", "*/*")) }) { Text("Import & merge") }
    }
    // One-tap sync: pick a file inside a folder you already sync, then press Sync now on each device.
    val st by vm.state.collectAsStateWithLifecycle()
    val pickNew = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; vm.updateSettings { s -> s.copy(syncFileUri = it.toString()) }; status = "Sync file chosen. Press Sync now." }
    }
    val pickOld = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; vm.updateSettings { s -> s.copy(syncFileUri = it.toString()) }; status = "Sync file chosen. Press Sync now." }
    }
    Label("Sync now")
    InfoNote(title = "Sync now", body = "Choose one file inside a folder that your other devices already share (Google Drive, Dropbox, Syncthing). Sync now reads that file, merges it into this browser, and writes the result back. Press it on each device whenever you want them to match. This is not live syncing and there is no Hydrogen server or account.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        OutlinedButton({ pickNew.launch("hydrogen-sync.json") }) { Text("Create sync file") }
        OutlinedButton({ pickOld.launch(arrayOf("application/json", "*/*")) }) { Text("Use existing file") }
        Button({ status = vm.syncNow(scope, pass) }, enabled = st.settings.syncFileUri != null) { Text("Sync now") }
    }
    if (st.remoteTabs.isNotEmpty()) {
        Label("Tabs on your other devices")
        st.remoteTabs.groupBy { it.device }.forEach { (device, tabs) ->
            Text(device, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            tabs.forEach { t -> Text(t.title.ifBlank { t.url }, Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.navigate(t.url, inNewTab = true) }.padding(vertical = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
    Label("Shared tab group")
    var pasted by remember { mutableStateOf("") }
    OutlinedTextField(pasted, { pasted = it }, Modifier.fillMaxWidth(), label = { Text("Paste a tab group someone sent you") }, maxLines = 3)
    Button({ if (pasted.isNotBlank()) { vm.groupImport = pasted.trim(); pasted = "" } }, enabled = pasted.isNotBlank()) { Text("Add group") }
    status?.let { Text(it, Modifier.padding(top = 8.dp), fontSize = 13.sp) }
}


/** One line of the history list: a day heading or a visit. Built once so scrolling never formats dates or groups lists. */
private sealed interface HistoryRow {
    data class Day(val key: String, val label: String) : HistoryRow
    data class Visit(val id: String, val title: String, val detail: String, val url: String) : HistoryRow
}

/**
 * History as a timeline: days as headings, a rail with a dot per visit, entries that fade in. Tap to revisit.
 *
 * Smoothness: rows are precomputed, the rail is drawn (no intrinsic-size measuring), and the entrance animation only changes
 * alpha and offset in the draw phase, so it never forces the list to re-layout. It plays for the first rows only, not every
 * time a row scrolls back into view.
 */
@Composable
private fun HistoryTimeline(vm: BrowserViewModel, list: List<com.thebrowser.core.model.HistoryEntry>) {
    val rows = remember(list) {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val dayFmt = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
        val timeFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        val out = ArrayList<HistoryRow>(list.size + 16)
        var lastDay: java.time.LocalDate? = null
        for (h in list) {
            val at = java.time.Instant.ofEpochMilli(h.time).atZone(zone)
            val day = at.toLocalDate()
            if (day != lastDay) {
                out += HistoryRow.Day("day-$day", when (day) { today -> "Today"; today.minusDays(1) -> "Yesterday"; else -> day.format(dayFmt) })
                lastDay = day
            }
            out += HistoryRow.Visit(h.id, h.title.ifBlank { h.url }, at.format(timeFmt) + " · " + h.url, h.url)
        }
        out
    }
    val rail = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.primary
    val dayColor = MaterialTheme.colorScheme.primary
    val played = remember { HashSet<String>() }
    LazyColumn(Modifier.padding(top = 8.dp)) {
        itemsIndexed(rows, key = { _, r -> if (r is HistoryRow.Day) r.key else (r as HistoryRow.Visit).id }, contentType = { _, r -> r::class }) { index, row ->
            when (row) {
                is HistoryRow.Day -> Text(row.label, style = MaterialTheme.typography.titleSmall, color = dayColor, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                is HistoryRow.Visit -> {
                    // Each row springs in the first time it appears (scale, fade and a small rise). Drawing only: no re-layout, so no lag.
                    val intro = remember(row.id) { played.add(row.id) }
                    val progress = remember(row.id) { androidx.compose.animation.core.Animatable(if (intro) 0f else 1f) }
                    if (intro) LaunchedEffect(row.id) {
                        if (index < 12) kotlinx.coroutines.delay(index * 28L)
                        progress.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = 260f))
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { val v = progress.value; alpha = v.coerceIn(0f, 1f); translationY = (1f - v) * 22.dp.toPx(); val sc = 0.94f + 0.06f * v; scaleX = sc; scaleY = sc }
                            .springClickable { vm.manage = null; vm.navigate(row.url, inNewTab = true) }
                            .drawBehind {
                                val x = 11.dp.toPx()
                                drawLine(rail, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), strokeWidth = 2.dp.toPx())
                                drawCircle(dot, radius = 4.5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, 15.dp.toPx()))
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Spacer(Modifier.width(22.dp))
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(row.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(row.detail, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton({ vm.deleteHistory(row.id) }) { Icon(Icons.Default.Close, "Delete entry") }
                    }
                }
            }
        }
    }
}
