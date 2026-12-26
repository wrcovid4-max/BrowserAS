package com.thebrowser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ShoppingStore
import com.thebrowser.core.features.Shopping
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun day(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))

/** "Track Your Order": saved orders, and products watched for price drops and stock. */
@Composable
fun OrdersScreen(vm: BrowserViewModel) {
    val data by ShoppingStore.data.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    fun open(url: String) { vm.ordersOpen = false; vm.navigate(url, inNewTab = true) }
    Dialog(onDismissRequest = { vm.ordersOpen = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x3, vertical = HSpace.x2), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.ordersOpen = false }) { Icon(Icons.Default.Close, "Close") }
                    Text("Track Your Order", style = MaterialTheme.typography.headlineSmall)
                }
                TabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Orders") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Price & stock alerts") })
                }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = HSpace.x4), verticalArrangement = Arrangement.spacedBy(HSpace.x3), contentPadding = PaddingValues(vertical = HSpace.x3)) {
                    if (tab == 0) {
                        item { SettingSwitch("Ask to track my orders", "When a shop shows an order confirmation, Hydrogen asks whether to save it here. Kept on this phone only. Private tabs are never included.", data.trackOrders, { v -> vm.setOrderTracking(v) }) }
                        item { OutlinedButton({ vm.addOrderFromPage() }) { Text("Add the current page as an order") } }
                        if (data.orders.isEmpty()) item { Text("No orders saved yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(data.orders, key = { it.id }) { o ->
                            HCard(Modifier.fillMaxWidth().clickable { open(o.url) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(o.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(listOf(o.site, if (o.number.isEmpty()) "" else "Order " + o.number, day(o.at)).filter { it.isNotEmpty() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Tap to see the status on the shop's page", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton({ vm.removeOrder(o.id) }) { Icon(Icons.Default.Delete, "Delete") }
                                }
                            }
                        }
                    } else {
                        item { Text("Open a product page, then choose \"Watch price & stock\" in the menu. Hydrogen checks about twice a day. If a page has no readable price, its text is sent to Gemini to find it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        item { Row(horizontalArrangement = Arrangement.spacedBy(HSpace.x2)) {
                            OutlinedButton({ vm.watchCurrentPage() }) { Text("Watch current page") }
                            OutlinedButton({ vm.checkPricesNow() }) { Text("Check now") }
                        } }
                        if (data.watches.isEmpty()) item { Text("Nothing watched yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(data.watches, key = { it.id }) { w ->
                            HCard(Modifier.fillMaxWidth().clickable { open(w.url) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(w.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        val price = w.price?.let { Shopping.money(it, w.currency) } ?: "Price unknown"
                                        val stock = when (w.inStock) { true -> "In stock"; false -> "Out of stock"; null -> "Stock unknown" }
                                        Text("$price · $stock", style = MaterialTheme.typography.bodyMedium)
                                        if (w.checked > 0) Text("Checked " + day(w.checked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (w.note.isNotEmpty()) Text(w.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                    IconButton({ vm.removeWatch(w.id) }) { Icon(Icons.Default.Delete, "Stop watching") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Asked once for every order Hydrogen notices. */
@Composable
fun TrackOrderDialog(vm: BrowserViewModel) {
    val o = vm.orderPrompt ?: return
    AlertDialog(onDismissRequest = { vm.orderPrompt = null }, title = { Text("Track this order?") },
        text = { Text(o.site + (if (o.number.isEmpty()) "" else "\nOrder " + o.number) + "\nSaved on this phone only, under Track Your Order.") },
        confirmButton = { TextButton({ vm.trackOrder() }) { Text("Track") } },
        dismissButton = { TextButton({ vm.orderPrompt = null }) { Text("No") } })
}

/** Confirm before adding bookmarks someone else sent. */
@Composable
fun FolderImportDialog(vm: BrowserViewModel) {
    val folder = vm.folderImport ?: return
    AlertDialog(onDismissRequest = { vm.folderImport = null }, title = { Text("Add shared folder?") },
        text = { Text("\"${folder.first}\" has ${folder.second.size} links, including " + folder.second.take(3).joinToString { it.first.take(40) } + ".") },
        confirmButton = { TextButton({ vm.addSharedFolder() }) { Text("Add") } },
        dismissButton = { TextButton({ vm.folderImport = null }) { Text("Cancel") } })
}

/** "Links" set to Ask: the tapped link could open in an installed app. */
@Composable
fun AppLinkDialog(vm: BrowserViewModel) {
    val p = vm.appLinkPrompt ?: return
    AlertDialog(onDismissRequest = { vm.appLinkPrompt = null }, title = { Text("Open in ${p.appName}?") },
        text = { Text(p.url, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        confirmButton = { TextButton({ vm.answerAppLink(true) }) { Text("Open app") } },
        dismissButton = { TextButton({ vm.answerAppLink(false) }) { Text("Stay in Hydrogen") } })
}
