package com.thebrowser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.atc.AirTrafficControl
import kotlinx.coroutines.launch

/** #6: collections that update themselves from a feed (RSS / Atom). New items are marked until you read them. */
@Composable
fun FeedsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        TitleWithInfo("Collections", "A collection follows a website's feed (RSS or Atom) and refreshes itself while the browser is open, about every 30 minutes, and whenever you press Refresh. New items are marked until you open or clear them. Hydrogen fetches the feed address directly, so that website can see your connection. Only add feeds you trust.")
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name (optional)") })
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Feed address, https://…") }, keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ vm.addFeed(name, url); name = ""; url = "" }, enabled = url.isNotBlank()) { Text("Add collection") }
            OutlinedButton({ vm.refreshAllFeeds() }, enabled = state.feeds.isNotEmpty()) { Text("Refresh now") }
        }
        if (state.feeds.isEmpty()) InfoNote(title = "Collections", body = "No collections yet. Paste the address of a site's RSS or Atom feed to start one.")
        LazyColumn {
            state.feeds.forEach { f ->
                item(key = "h-${f.id}") {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name + (f.items.count { it.isNew }.takeIf { it > 0 }?.let { "  ·  $it new" } ?: ""), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            f.error?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
                        }
                        TextButton({ vm.markFeedRead(f.id) }) { Text("Mark read") }
                        TextButton({ scope.launch { vm.refreshFeed(f.id) } }) { Text("Refresh") }
                        IconButton({ vm.removeFeed(f.id) }) { Icon(Icons.Default.Close, "Remove collection") }
                    }
                }
                items(f.items.take(30), key = { "${f.id}-${it.id}" }) { it2 ->
                    Row(Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.navigate(it2.link, inNewTab = true) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (it2.isNew) Text("● ", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                        Text(it2.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** #8: one place for the things you have made in the browser. */
@Composable
fun LibrarySection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { TitleWithInfo("Library", "Everything you have made or saved in the browser, in one place: website changes, research notes, saved articles, collections, bookmarks and the archive. Open any of them from here.") }
        item {
            SettingCard("Website changes", "Parts of websites you chose to hide. Reset a website to bring everything back.") {
                if (state.hiddenElements.isEmpty()) Text("None yet.", fontSize = 13.sp)
                state.hiddenElements.filterValues { it.isNotEmpty() }.forEach { (host, sel) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("$host · ${sel.size} hidden", Modifier.weight(1f), fontSize = 13.sp)
                        TextButton({ vm.update { it.copy(hiddenElements = it.hiddenElements - host) } }) { Text("Reset") }
                    }
                }
            }
        }
        val rows = listOf(
            Triple("Research notes", state.notes.size, ManageSection.Notes),
            Triple("Saved articles", state.articles.size, ManageSection.Reading),
            Triple("Collections", state.feeds.size, ManageSection.Collections),
            Triple("Bookmarks", state.bookmarks.size, ManageSection.Bookmarks),
            Triple("Archive", state.archived.size, ManageSection.Archive),
        )
        items(rows) { (label, count, section) ->
            Row(Modifier.fillMaxWidth().springClickable { vm.manage = section }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f)); Text("$count", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** #18: search with a picture from the page. */
@Composable
fun ImageMenuDialog(vm: BrowserViewModel, url: String) {
    val context = LocalContext.current
    val enc = android.net.Uri.encode(url)
    AlertDialog(
        onDismissRequest = { vm.imageMenu = null },
        title = { Text("Picture") },
        text = {
            Column {
                Text("Search with this picture to find where it comes from or similar ones. The picture's address is sent to the search site you pick.", fontSize = 12.sp)
                TextButton({ vm.imageMenu = null; vm.navigate("https://lens.google.com/uploadbyurl?url=$enc", inNewTab = true) }) { Text("Search with Google Lens") }
                TextButton({ vm.imageMenu = null; vm.navigate("https://www.bing.com/images/search?view=detailv2&iss=sbi&q=imgurl:$enc", inNewTab = true) }) { Text("Search with Bing") }
                TextButton({ vm.imageMenu = null; vm.navigate(url, inNewTab = true) }) { Text("Open picture") }
                TextButton({ (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Image", url)); vm.imageMenu = null; vm.message = "Picture address copied." }) { Text("Copy picture address") }
            }
        },
        confirmButton = { TextButton({ vm.imageMenu = null }) { Text("Close") } },
    )
}

/** #26: share a tab group as a copy. */
@Composable
fun GroupShareDialog(vm: BrowserViewModel, groupId: String) {
    var canEdit by remember { mutableStateOf(true) }
    var pass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { vm.groupShare = null },
        title = { Text("Share tab group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("This sends a copy of the group's pages through your phone's share sheet. Whoever opens it gets their own copy, so it is not live and you cannot take it back later.", fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HChip(!canEdit, { canEdit = false }, { Text("View copy") })
                    HChip(canEdit, { canEdit = true }, { Text("Editable copy") })
                }
                InfoNote(title = "View or editable", body = "A view copy is labelled \"(view only)\". It is a label to help the other person, not a lock: once a copy is on someone's phone, they can change their own copy.")
                OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Password (optional)") }, visualTransformation = PasswordVisualTransformation())
                InfoNote(title = "Password", body = "If you set a password, only people who know it can open the group. Tell them the password in a different way than you send the group.")
            }
        },
        confirmButton = { TextButton({ val g = groupId; vm.groupShare = null; vm.shareGroup(g, canEdit, pass) }) { Text("Share") } },
        dismissButton = { TextButton({ vm.groupShare = null }) { Text("Cancel") } },
    )
}

@Composable
fun GroupImportDialog(vm: BrowserViewModel, text: String) {
    var pass by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { vm.groupImport = null },
        title = { Text("Add shared tab group?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(result ?: "Someone shared a group of pages with you. It is added to this Space as your own copy. Nothing opens until you tap a tab.", fontSize = 13.sp)
                if (result == null) OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Password (if it has one)") }, visualTransformation = PasswordVisualTransformation())
            }
        },
        confirmButton = {
            if (result == null) TextButton({ val r = vm.importGroup(text, pass); if (r.startsWith("Added")) { vm.message = r; vm.groupImport = null } else result = r }) { Text("Add") }
            else TextButton({ result = null }) { Text("Try again") }
        },
        dismissButton = { TextButton({ vm.groupImport = null }) { Text("Cancel") } },
    )
}

/** #15: AI writing help for the text box you are in. Nothing is inserted until you choose, and nothing is ever submitted. */
@Composable
fun WritingDialog(vm: BrowserViewModel, w: BrowserViewModel.WritingState) {
    var original by remember(w.tabId, w.original) { mutableStateOf(w.original) }
    var custom by remember { mutableStateOf("") }
    var result by remember(w.result) { mutableStateOf(w.result) }
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = { vm.writing = null },
        title = { Text("Write with AI") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("Text from the box (edit it, or leave it empty to have something drafted):", fontSize = 12.sp) }
                item { OutlinedTextField(original, { original = it }, Modifier.fillMaxWidth(), maxLines = 5) }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Rewrite" to "Rewrite this so it is clearer.", "Shorten" to "Make this shorter and keep the meaning.", "Improve" to "Improve the wording and fix mistakes.", "Friendlier" to "Rewrite this in a friendlier tone.", "More formal" to "Rewrite this in a more formal tone.")
                            .forEach { (l, ins) -> AssistChip({ vm.generateWriting(ins, original) }, { Text(l) }, enabled = !w.busy && original.isNotBlank()) }
                    }
                }
                item { OutlinedTextField(custom, { custom = it }, Modifier.fillMaxWidth(), label = { Text("Or say what you want") }, maxLines = 3) }
                item { Button({ vm.generateWriting(custom, original) }, enabled = !w.busy && custom.isNotBlank()) { Text(if (w.busy) "Working…" else "Send to AI") } }
                item { InfoNote(title = "What is sent", body = "The text above and what you ask for are sent to the AI company you chose in Settings → AI. Nothing else from the page is sent. Nothing is put in the website's box until you tap Insert, and it is never submitted for you.") }
                w.error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) } }
                if (result.isNotBlank()) {
                    item { Text("Result (you can edit it):", fontSize = 12.sp) }
                    item { OutlinedTextField(result, { result = it }, Modifier.fillMaxWidth(), maxLines = 8) }
                }
            }
        },
        confirmButton = { if (result.isNotBlank()) TextButton({ vm.insertWriting(result) }) { Text("Insert into box") } },
        dismissButton = {
            Row {
                if (result.isNotBlank()) TextButton({ (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Text", result)); vm.message = "Copied." }) { Text("Copy") }
                TextButton({ vm.writing = null }) { Text("Close") }
            }
        },
    )
}
