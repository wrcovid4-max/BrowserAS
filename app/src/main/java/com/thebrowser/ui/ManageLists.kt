package com.thebrowser.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel

/** Spaces: a compact list. Tap a Space to open its colour, icon and Profile; the ⋮ menu has rename, save/share and delete. */
@Composable
fun SpacesList(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var rename by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var profileConsent by remember { mutableStateOf<Pair<String, String>?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var confirmClose by remember { mutableStateOf<String?>(null) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        items(state.spaces, key = { it.id }) { sp ->
            val open = expanded == sp.id
            var menu by remember { mutableStateOf(false) }
            val profile = state.profiles.firstOrNull { it.id == sp.profileId }?.name.orEmpty()
            HCard {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(HRadius.control)).springClickable { expanded = if (open) null else sp.id }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(HRadius.control)).background(Color(sp.colorArgb).copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Text(sp.emoji, fontSize = 20.sp)
                    }
                    HTitleSubtitle(sp.name, "${state.tabs.count { it.spaceId == sp.id }} tabs · $profile", Modifier.weight(1f).padding(horizontal = HSpace.x3))
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Space actions") }
                        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(HRadius.menu)) {
                            DropdownMenuItem({ Text("Switch to this Space") }, { menu = false; vm.switchSpace(sp.id) })
                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = sp.id })
                            DropdownMenuItem({ Text("Duplicate") }, { menu = false; vm.duplicateSpace(sp.id) })
                            DropdownMenuItem({ Text("Move up") }, { menu = false; vm.moveSpace(sp.id, -1) })
                            DropdownMenuItem({ Text("Move down") }, { menu = false; vm.moveSpace(sp.id, 1) })
                            DropdownMenuItem({ Text("Close all tabs") }, { menu = false; confirmClose = sp.id })
                            DropdownMenuItem({ Text("Save / share this Space") }, {
                                menu = false
                                vm.exportSpace(sp.id)?.let { json ->
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_TEXT, json), "Save Space"))
                                }
                            })
                            DropdownMenuItem({ Text("Delete") }, { menu = false; confirmDelete = sp.id })
                        }
                    }
                }
                if (open) {
                    Spacer(Modifier.height(HSpace.x3))
                    ColorRow(sp.colorArgb) { c -> vm.updateSpace(sp.id) { it.copy(colorArgb = c) } }
                    Spacer(Modifier.height(HSpace.x3))
                    EmojiRow(sp.emoji) { e -> vm.updateSpace(sp.id) { it.copy(emoji = e) } }
                    CustomLook(sp.emoji, sp.colorArgb) { e, c -> vm.updateSpace(sp.id) { it.copy(emoji = e, colorArgb = c) } }
                    Text("Search engine", Modifier.padding(top = HSpace.x3), style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                        listOf("" to "Default", "google" to "Google", "duckduckgo" to "DuckDuckGo", "bing" to "Bing", "brave" to "Brave").forEach { (id, label) ->
                            HChip(sp.searchEngine == id, { vm.updateSpace(sp.id) { it.copy(searchEngine = id) } }, { Text(label) })
                        }
                    }
                    Text("Profile", Modifier.padding(top = HSpace.x4, bottom = HSpace.x2), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                        state.profiles.forEach { p -> HChip(sp.profileId == p.id, { if (p.id != sp.profileId) profileConsent = sp.id to p.id }, { Text(p.name) }) }
                    }
                }
            }
        }
        item {
            OutlinedButton({
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                vm.message = if (vm.importSpace(text)) "Space restored as a new Space." else "Clipboard doesn't contain a saved Space."
            }, Modifier.fillMaxWidth()) { Text("Restore a Space from clipboard") }
            HGroupLabel("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                listOf("system", "light", "dark").forEach { m ->
                    HChip(state.settings.themeMode == m, { vm.updateSettings { it.copy(themeMode = m) } }, { Text(m.replaceFirstChar { c -> c.uppercase() }) })
                }
            }
        }
    }
    rename?.let { id ->
        NameDialog("Rename Space", state.spaces.firstOrNull { it.id == id }?.name.orEmpty(), "Save", { rename = null }) { n -> vm.updateSpace(id) { it.copy(name = n) }; rename = null }
    }
    confirmDelete?.let { id ->
        val sp = state.spaces.firstOrNull { it.id == id }
        AlertDialog(
            onDismissRequest = { confirmDelete = null }, title = { Text("Delete this Space?") },
            text = { Text("\"${sp?.name.orEmpty()}\" and all of its tabs will be closed. Bookmarks and history stay with the Profile.") },
            confirmButton = { TextButton({ vm.deleteSpace(id); confirmDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel") } },
        )
    }
    confirmClose?.let { id ->
        ConfirmDialog("Close all tabs?", "Every tab in this Space will be closed.", "Close tabs", { confirmClose = null }) { vm.closeSpaceTabs(id) }
    }
    profileConsent?.let { (spaceId, profileId) ->
        AlertDialog(
            onDismissRequest = { profileConsent = null }, title = { Text("Change this Space's Profile?") },
            text = { Text("Its tabs will reload under the new Profile and will be signed out of sites, because Profiles never share logins.") },
            confirmButton = { TextButton({ vm.updateSpace(spaceId) { it.copy(profileId = profileId) }; profileConsent = null }) { Text("Change") } },
            dismissButton = { TextButton({ profileConsent = null }) { Text("Cancel") } },
        )
    }
}

/** Profiles: same list style as Spaces. Isolation, persistence and deletion rules are unchanged. */
@Composable
fun ProfilesList(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var add by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf<String?>(null) }
    var wipe by remember { mutableStateOf<String?>(null) }
    var rename by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    InfoNote(
        title = "Profiles",
        body = if (vm.engine.supportsIsolatedProfiles) "Each Profile has its own cookies, storage and logins."
        else "Your browser engine can't keep Profiles separate. Update \"Android System WebView\" in the Play Store to add more.",
    )
    LazyColumn(Modifier.padding(top = HSpace.x3), verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
        items(state.profiles, key = { it.id }) { p ->
            var menu by remember { mutableStateOf(false) }
            HCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (p.emoji.isBlank() && p.colorArgb == 0L) LetterChip(p.name, 40)
                    else Box(Modifier.size(40.dp).clip(RoundedCornerShape(HRadius.control)).background(Color(if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb).copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Text(p.emoji.ifBlank { p.name.take(1).uppercase() }, fontSize = 20.sp) }
                    HTitleSubtitle(p.name, "${state.spaces.count { it.profileId == p.id }} Spaces · ${state.bookmarks.count { it.profileId == p.id }} bookmarks · ${state.history.count { it.profileId == p.id }} history", Modifier.weight(1f).padding(horizontal = HSpace.x3))
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Profile actions") }
                        DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(HRadius.menu)) {
                            DropdownMenuItem({ Text("Rename") }, { menu = false; rename = p.id })
                            DropdownMenuItem({ Text("Icon and colour") }, { menu = false; style = p.id })
                            DropdownMenuItem({ Text("New Space with this Profile") }, { menu = false; vm.createSpace(p.name, if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb, p.emoji.ifBlank { SpaceEmojis[0] }, p.id) })
                            DropdownMenuItem({ Text("Sign out everywhere (clear cookies)") }, { menu = false; wipe = "cookies:" + p.id })
                            DropdownMenuItem({ Text("Clear history") }, { menu = false; wipe = "history:" + p.id })
                            DropdownMenuItem({ Text("Delete") }, { menu = false; confirmDelete = p.id })
                        }
                    }
                }
            }
        }
        item { Button({ add = true }, enabled = vm.engine.supportsIsolatedProfiles) { Text("New Profile") } }
    }
    style?.let { id ->
        state.profiles.firstOrNull { it.id == id }?.let { p ->
            val color = if (p.colorArgb == 0L) SpaceColors[0] else p.colorArgb
            AlertDialog(onDismissRequest = { style = null }, title = { Text("Icon and colour") },
                text = { Column(verticalArrangement = Arrangement.spacedBy(HSpace.x3)) {
                    ColorRow(color) { vm.setProfileLook(id, p.emoji, it) }
                    EmojiRow(p.emoji) { vm.setProfileLook(id, it, color) }
                    CustomLook(p.emoji, color) { e, c -> vm.setProfileLook(id, e, c) }
                } },
                confirmButton = { TextButton({ style = null }) { Text("Done") } },
                dismissButton = { TextButton({ vm.setProfileLook(id, "", 0L); style = null }) { Text("Reset") } })
        }
    }
    wipe?.let { w ->
        val id = w.substringAfter(':'); val cookies = w.startsWith("cookies")
        ConfirmDialog(if (cookies) "Clear cookies?" else "Clear history?", if (cookies) "You'll be signed out of sites in this Profile." else "This Profile's browsing history will be removed.", "Clear", { wipe = null }) {
            if (cookies) vm.clearCookies(id) else vm.clearProfileHistory(id)
        }
    }
    if (add) NameDialog("New Profile", "", "Create", { add = false }) { vm.createProfile(it); add = false }
    rename?.let { id -> NameDialog("Rename Profile", state.profiles.firstOrNull { it.id == id }?.name.orEmpty(), "Save", { rename = null }) { vm.renameProfile(id, it); rename = null } }
    confirmDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null }, title = { Text("Delete this Profile?") },
            text = { Text("Its bookmarks, history and logins are removed from this device. Profiles used by a Space can't be deleted.") },
            confirmButton = { TextButton({ vm.deleteProfile(id); confirmDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel") } },
        )
    }
}

/** Air Traffic rules: compact entry form, then a clean list. Matching logic is unchanged (patterns, exceptions win). */
@Composable
fun RulesList(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var pattern by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(state.activeSpaceId) }
    var exception by remember { mutableStateOf(false) }
    var openInNewTab by remember { mutableStateOf(false) }
    var test by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    state.rules.firstOrNull { it.id == editing }?.let { r ->
        var text by remember(r.id) { mutableStateOf(r.pattern) }
        var space by remember(r.id) { mutableStateOf(r.spaceId) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Edit rule") },
            text = { Column {
                OutlinedTextField(text, { text = it }, label = { Text("Pattern") }, singleLine = true)
                if (!r.exception) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                    state.spaces.forEach { sp -> HChip(space == sp.id, { space = sp.id }, { Text("${sp.emoji} ${sp.name}") }) }
                }
            } },
            confirmButton = { TextButton({ vm.editRule(r.id, text, space); editing = null }) { Text("Save") } },
            dismissButton = { TextButton({ editing = null }) { Text("Cancel") } })
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item {
            SettingCard("Air Traffic Control", "Send links to the Space you choose. Exceptions always win, and moving a link to a different Profile always asks you first.") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable routing rules", Modifier.weight(1f))
                    Switch(state.settings.atcEnabled, { enabled -> vm.updateSettings { it.copy(atcEnabled = enabled) } })
                }
            }
        }
        item {
            HCard {
                Text("Test a link", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(test, { test = it }, Modifier.fillMaxWidth(), label = { Text("Paste a link or domain") }, singleLine = true)
                if (test.isNotBlank()) {
                    val url = if ("://" in test) test.trim() else "https://" + test.trim()
                    val d = com.thebrowser.core.atc.AirTrafficControl.decide(url, state.rules, state.spaces, state.activeSpaceId)
                    Text(when {
                        !state.settings.atcEnabled -> "Routing is off, so it opens where you are."
                        d is com.thebrowser.core.atc.AtcDecision.Route -> "Goes to ${d.space.emoji} ${d.space.name} (rule: ${d.rule.pattern})" + if (d.needsProfileConsent) ", after asking you" else ""
                        else -> "No routing: opens where you are."
                    }, Modifier.padding(top = HSpace.x2))
                }
            }
        }
        item {
            HCard {
                Text("Add routing rule", style = MaterialTheme.typography.titleMedium)
                InfoNote(title = "Link rules", body = "Send matching links from other apps, pop-ups and new tabs to a Space. Type example.com for one site, *.example.com for its sub-sites, or *example.com for both. Exceptions always win.")
            OutlinedTextField(
                pattern, { pattern = it }, Modifier.fillMaxWidth().padding(top = HSpace.x3), label = { Text("Domain pattern") }, singleLine = true,
                supportingText = { Text("example.com · *.example.com (subdomains) · example.com/path (one section). Top rule wins.") },
            )
            state.activeTab?.url?.let { com.thebrowser.core.atc.AirTrafficControl.hostOf(it) }?.let { host ->
                TextButton({ pattern = host.removePrefix("www.") }) { Text("Use current site: ${host.removePrefix("www.")}") }
            }
            Text("Open in", Modifier.padding(top = HSpace.x2, bottom = HSpace.x2), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                state.spaces.forEach { sp -> HChip(target == sp.id && !exception, { target = sp.id }, { Text("${sp.emoji} ${sp.name}") }, enabled = !exception) }
            }
            Row(Modifier.fillMaxWidth().padding(top = HSpace.x2), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Exception", style = MaterialTheme.typography.bodyLarge)
                    Text("Never route this domain", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(exception, { exception = it })
            }
            SettingSwitch("Open matching links in a new tab", "Opens matching links in a separate tab in that Space instead of replacing the page you are on.", openInNewTab, { openInNewTab = it }, enabled = !exception)
            Button({ vm.addRule(pattern, target, exception, openInNewTab); pattern = "" }, Modifier.fillMaxWidth().padding(top = HSpace.x3), enabled = pattern.isNotBlank()) { Text("Add rule") }
            if (state.rules.isNotEmpty()) HGroupLabel("Rules (${state.rules.size})")
            }
        }
        items(state.rules, key = { it.id }) { r ->
            val sp = state.spaces.firstOrNull { it.id == r.spaceId }
            HCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.pattern, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            if (r.exception) {
                                Spacer(Modifier.width(HSpace.x2))
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                    Text("Exception", Modifier.padding(horizontal = HSpace.x2, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                        Text(if (r.exception) "Never routed" else "Opens in ${sp?.emoji.orEmpty()} ${sp?.name.orEmpty()}${if (r.openInNewTab) " · New tab" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) { Switch(r.enabled, { vm.toggleRule(r.id) }, enabled = state.settings.atcEnabled); if (!r.exception) Row(verticalAlignment = Alignment.CenterVertically) { Text("New tab", style = MaterialTheme.typography.labelSmall); Checkbox(r.openInNewTab, { vm.toggleRuleNewTab(r.id) }, enabled = state.settings.atcEnabled) } }
                    Column {
                        IconButton({ vm.moveRule(r.id, -1) }) { Icon(Icons.Default.KeyboardArrowUp, "Higher priority") }
                        IconButton({ vm.moveRule(r.id, 1) }) { Icon(Icons.Default.KeyboardArrowDown, "Lower priority") }
                    }
                    IconButton({ editing = r.id }) { Icon(Icons.Default.Edit, "Edit rule") }
                    IconButton({ vm.deleteRule(r.id) }) { Icon(Icons.Default.Delete, "Delete rule") }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, body: String, action: String, onClose: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton({ onConfirm(); onClose() }) { Text(action) } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

/** Any emoji, plus any colour as a hex code. */
@Composable
private fun CustomLook(emoji: String, color: Long, onChange: (String, Long) -> Unit) {
    var hex by remember(color) { mutableStateOf("%06X".format(color and 0xFFFFFF)) }
    Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        OutlinedTextField(emoji, { onChange(it.take(8), color) }, Modifier.weight(1f), label = { Text("Any emoji") }, singleLine = true)
        OutlinedTextField(hex, { v ->
            hex = v.removePrefix("#").take(6)
            if (hex.length == 6) hex.toLongOrNull(16)?.let { onChange(emoji, 0xFF000000L or it) }
        }, Modifier.weight(1f), label = { Text("Colour hex") }, singleLine = true)
    }
}
