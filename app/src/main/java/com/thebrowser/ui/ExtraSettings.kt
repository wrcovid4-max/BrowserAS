package com.thebrowser.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.view.autofill.AutofillManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel

private data class CompatibleApp(val label: String, val packageName: String)

@Composable
fun FavouritesSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profileId = state.activeSpace.profileId
    val items = state.bookmarks.filter { it.profileId == profileId && it.favourite }
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Favourites", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); InfoIcon("About favourites", "Favourites are saved in the current Profile. They stay saved even after you close the tab.") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(HSpace.x2), modifier = Modifier.padding(top = HSpace.x3)) {
            if (items.isEmpty()) item { Text("No favourites in this Profile yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(items, key = { it.id }) { favourite ->
                HCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = HSpace.x3).clickable {
                            vm.manage = null
                            vm.navigate(favourite.url, inNewTab = true)
                        }) {
                            Text(favourite.title.ifBlank { favourite.url }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(favourite.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { vm.toggleBookmarkFavourite(favourite.id) }) {
                            Icon(Icons.Default.Star, "Remove favourite", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DefaultAppsSection(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val autofill = context.getSystemService(AutofillManager::class.java)
    Column(verticalArrangement = Arrangement.spacedBy(HSpace.x2)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Default apps", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); InfoIcon("About default apps", "Choose which installed app opens music, maps and documents. Android will choose an app for file types that are not supported.") }
        AppChoiceCard(vm, "music", "Music", "Preferred app for audio and music files.",
            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://example/audio"), "audio/*"))
        AppChoiceCard(vm, "navigation", "Navigation", "Preferred app for map and navigation links.",
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=Pakistan")))
        AppChoiceCard(vm, "documents", "Documents & writing", "Preferred app for documents, PDFs and text files.",
            Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://example/document"), "application/pdf"))
        SettingCard("Password manager", "Password autofill providers are controlled by Android. Hydrogen cannot silently replace the system's selected autofill service.") {
            Text(if (autofill?.hasEnabledAutofillServices() == true) "An autofill service is enabled in Android." else "No Android autofill service is currently enabled.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(Uri.parse("package:" + context.packageName))) }
                    .onFailure { context.startActivity(Intent(AndroidSettings.ACTION_SETTINGS)) }
            }, modifier = Modifier.fillMaxWidth()) { Text("Choose password manager") }
        }
    }
}

@Composable
private fun AppChoiceCard(vm: BrowserViewModel, key: String, title: String, info: String, probe: Intent) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val apps = remember(key) {
        context.packageManager.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { resolve ->
                val name = resolve.loadLabel(context.packageManager)?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                CompatibleApp(name, resolve.activityInfo.packageName)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    val selected = state.settings.defaultApps[key]
    val selectedName = apps.firstOrNull { it.packageName == selected }?.label ?: "System default"
    var expanded by remember { mutableStateOf(false) }
    SettingCard(title, info) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(selectedName, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { expanded = true }, enabled = apps.isNotEmpty()) { Text("Choose app") }
            DropdownMenu(expanded, { expanded = false }) {
                DropdownMenuItem(text = { Text("System default") }, onClick = {
                    vm.updateSettings { it.copy(defaultApps = it.defaultApps - key) }
                    expanded = false
                })
                apps.forEach { app ->
                    DropdownMenuItem(text = { Text(app.label) }, onClick = {
                        vm.updateSettings { it.copy(defaultApps = it.defaultApps + (key to app.packageName)) }
                        expanded = false
                    })
                }
            }
        }
        if (apps.isEmpty()) Text("No compatible installed apps were found.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
