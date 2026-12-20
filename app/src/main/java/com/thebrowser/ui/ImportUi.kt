package com.thebrowser.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.util.BrowserImport
import com.thebrowser.core.util.BrowserImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val IMPORT_SOURCES = listOf("Chrome", "Safari", "Arc", "Dia", "Firefox", "Edge", "Brave", "Other")

/** How to get your data out of each browser. Menu names change between versions, so the screen says so. */
private fun howTo(source: String): String = when (source) {
    "Chrome" -> "Bookmarks: on a computer, open Chrome's Bookmark Manager, tap ⋮ and choose Export bookmarks. History: Google Takeout can export your Chrome history; choose the BrowserHistory file from it. Passwords: open Google Password Manager, go to Settings and choose Export."
    "Safari" -> "On a Mac, use File → Export → Bookmarks. Newer versions of Safari also have File → Export Browsing Data to File, which makes a ZIP you can pick here as it is. Passwords: in the Passwords app choose File → Export All Passwords."
    "Arc" -> "Hydrogen reads Arc's sidebar file, StorableSidebar.json (on a Mac it is in Library/Application Support/Arc). Your pinned and saved tabs come in as bookmarks. This is best effort: Arc can change that file at any time, and history is not available from it."
    "Dia" -> "Dia is built on Chromium. If Dia offers a bookmarks export, choose that file. If it does not, export from the browser you used before Dia and import that file here."
    "Firefox" -> "Bookmarks: Library → Bookmarks → Manage → Import and Backup → Export Bookmarks to HTML. Passwords: open about:logins, tap the ⋯ menu and choose Export Logins. Firefox has no history export, so history cannot be brought over."
    "Edge" -> "Favourites: open the Favorites menu, tap ⋯ and choose Export favorites. Passwords: Settings → Profiles → Passwords → ⋯ → Export passwords."
    "Brave" -> "Same as Chrome: Bookmark Manager → Export bookmarks, and Settings → Autofill → Passwords → Export."
    else -> "Hydrogen reads bookmark HTML files, Chromium Bookmarks files, Firefox bookmark backups, history JSON, password CSV files and ZIP files that hold any of those."
}

private const val MAX_READ = 64 * 1024 * 1024

private fun readOne(context: Context, uri: Uri, profileId: String): BrowserImportResult {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment ?: "file"
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(32 * 1024)
            var total = 0
            while (true) {
                val n = input.read(buf); if (n < 0) break
                total += n
                if (total > MAX_READ) return BrowserImportResult(notes = listOf("$name is larger than 64 MB, so it was skipped."))
                out.write(buf, 0, n)
            }
            BrowserImport.parse(name, out.toByteArray(), profileId)
        } ?: BrowserImportResult(notes = listOf("$name could not be opened."))
    }.getOrElse { BrowserImportResult(notes = listOf("$name could not be read.")) }
}

@Composable
fun ImportSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf("Chrome") }
    var result by remember { mutableStateOf<BrowserImportResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var wantBookmarks by remember { mutableStateOf(true) }
    var wantHistory by remember { mutableStateOf(true) }
    var wantPasswords by remember { mutableStateOf(false) }
    val pid = state.activeSpace.profileId
    val spaceName = state.activeSpace.name

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { uris.fold(BrowserImportResult()) { acc, u -> acc + readOne(context, u, pid) } }
                result = res
                wantBookmarks = res.bookmarks.isNotEmpty(); wantHistory = res.history.isNotEmpty(); wantPasswords = false
                busy = false
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        item { InfoNote(title = "Switching to Hydrogen", body = "Bring your bookmarks, history and saved passwords from another browser. Export them from that browser (steps below), choose the files here, and check what was found before anything is added. Everything stays on this device. Items you already have are skipped. They are added to your current Profile ($spaceName).") }
        item {
            SettingCard("1. Which browser are you coming from?", howTo(source)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                    IMPORT_SOURCES.forEach { b -> HChip(source == b, { source = b }, { Text(b) }) }
                }
                Text("Menu names can differ between versions of each browser.", Modifier.padding(top = HSpace.x2), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SettingCard("2. Choose the exported files", "You can pick several at once: bookmark files, history files, password files, or a ZIP. Hydrogen looks at what is inside each file, not at its name.") {
                Button({ picker.launch(arrayOf("*/*")) }, enabled = !busy) { Text(if (busy) "Reading…" else "Choose files") }
            }
        }
        result?.let { r ->
            item {
                SettingCard("3. Check and import", if (r.isEmpty) "Nothing Hydrogen could read was found. See the notes below." else "Switch off anything you do not want. Nothing is added until you tap Import.") {
                    if (r.bookmarks.isNotEmpty()) SettingSwitch("Bookmarks (${r.bookmarks.size})", "Folders are kept.", wantBookmarks, { wantBookmarks = it })
                    if (r.history.isNotEmpty()) SettingSwitch("History (${r.history.size})", "Newest 5,000 entries are kept in total.", wantHistory, { wantHistory = it })
                    if (r.passwords.isNotEmpty()) SettingSwitch("Passwords (${r.passwords.size})", "Saved into Hydrogen's encrypted password vault. You may be asked to confirm it is you. Password files are plain text: delete the file after importing.", wantPasswords, { wantPasswords = it })
                    if (r.bookmarks.isNotEmpty() || r.history.isNotEmpty()) {
                        val pv = remember(r, state.bookmarks, state.history, pid) {
                            com.thebrowser.core.features.ImportTools.preview(r, state.bookmarks.filter { it.profileId == pid }, state.history.filter { it.profileId == pid }.map { it.url to it.time / 60_000 }.toSet())
                        }
                        HorizontalDivider(Modifier.padding(vertical = HSpace.x2))
                        Text("Preview for $spaceName", style = MaterialTheme.typography.titleSmall)
                        Text("${pv.newBookmarks.size} new bookmarks, ${pv.duplicateBookmarks.size} already here (skipped)", style = MaterialTheme.typography.bodySmall)
                        Text("${pv.historyNew} new history entries, ${pv.historyDuplicates} already here (skipped)", style = MaterialTheme.typography.bodySmall)
                        if (pv.folders.isNotEmpty()) Text("Folders: ${pv.folders.take(8).joinToString()}${if (pv.folders.size > 8) "…" else ""}", style = MaterialTheme.typography.bodySmall)
                        pv.newBookmarks.take(5).forEach { Text("+ ${it.title.ifBlank { it.url }}", Modifier.padding(top = 2.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (pv.newBookmarks.size > 5) Text("…and ${pv.newBookmarks.size - 5} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    r.notes.distinct().forEach { Text("• $it", Modifier.padding(top = HSpace.x1), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (!r.isEmpty) Button(
                        { vm.importFromBrowser(r, wantBookmarks, wantHistory, wantPasswords); result = null },
                        Modifier.padding(top = HSpace.x2), enabled = (wantBookmarks && r.bookmarks.isNotEmpty()) || (wantHistory && r.history.isNotEmpty()) || (wantPasswords && r.passwords.isNotEmpty()),
                    ) { Text("Import") }
                }
            }
        }
    }
}
