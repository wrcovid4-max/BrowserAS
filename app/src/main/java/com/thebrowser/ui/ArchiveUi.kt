package com.thebrowser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel

/** Tabs that were unused for a while. Searchable by title or address; tap one to bring it back. */
@Composable
fun ArchiveSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val days = state.settings.autoArchiveDays
    var q by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        SettingCard("Archive unused tabs", "Tabs you have not opened for the chosen number of days move here automatically, so your tab list stays short. Pinned tabs, favourites, private tabs and the tab you are on are never archived. You can search this list and bring any tab back. Set to 0 to turn this off.") {
            Text(if (days == 0) "Off" else "After $days days without opening", fontSize = 13.sp)
            Slider(days.toFloat(), { v -> vm.updateSettings { it.copy(autoArchiveDays = v.toInt()) } }, valueRange = 0f..90f)
            if (days > 0) OutlinedButton({ vm.archiveStaleTabs() }) { Text("Archive unused tabs now") }
        }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Search the archive") }, singleLine = true)
        val list = state.archived.filter { q.isBlank() || it.tab.title.contains(q, true) || it.tab.url.contains(q, true) }
        if (list.isEmpty()) InfoNote(title = "Archive", body = if (state.archived.isEmpty()) "Nothing is archived yet." else "Nothing matches your search.")
        LazyColumn {
            items(list, key = { it.tab.id }) { c ->
                Row(Modifier.fillMaxWidth().springClickable { vm.manage = null; vm.restoreArchived(c.tab.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.tab.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.tab.url, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton({ vm.manage = null; vm.restoreArchived(c.tab.id) }) { Text("Restore") }
                    IconButton({ vm.deleteArchived(c.tab.id) }) { Icon(Icons.Default.Close, "Delete from archive") }
                }
            }
        }
    }
}
