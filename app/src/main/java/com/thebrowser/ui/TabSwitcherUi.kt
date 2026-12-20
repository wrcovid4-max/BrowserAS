package com.thebrowser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.features.LayoutMode
import com.thebrowser.core.features.TabSwitcher as TabLogic
import com.thebrowser.core.features.WindowLayout
import com.thebrowser.core.model.Tab

/**
 * Tab switcher: grid or list, search, sort, multi-select, Duplicate Tab, keyboard navigation, tablet-aware columns.
 * The vertical-sidebar and horizontal-strip tab layouts are separate and unchanged. The list logic lives in core (TabSwitcher).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabSwitcher(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val f = state.settings.features
    val widthDp = LocalConfiguration.current.screenWidthDp
    val mode = WindowLayout.mode(widthDp, hasFold = false, foldFlat = false, desktopWhenUnfolded = f.desktopLayoutWhenUnfolded)
    var query by remember { mutableStateOf("") }
    var selection by remember { mutableStateOf(TabLogic.Selection()) }
    var focused by remember { mutableIntStateOf(0) }
    val base = state.tabs.filter { (it.spaceId == state.activeSpaceId || it.isPrivate) && !it.hidden }
    val tabs = TabLogic.visible(base, query, f.tabSwitcherSort)
    val grid = f.tabSwitcherView == "grid"
    val columns = if (grid) TabLogic.columnsFor(widthDp) else 1
    val focus = remember { FocusRequester() }
    LaunchedEffect(base.map { it.id }) { kotlinx.coroutines.delay(180); vm.captureThumbs(); selection = selection.retain(base) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    fun open(t: Tab) { vm.tabSwitcherOpen = false; vm.selectTab(t.id) }

    Dialog(onDismissRequest = { vm.tabSwitcherOpen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.safeDrawingPadding().padding(horizontal = WindowLayout.marginDp(mode).dp, vertical = 12.dp)
                    .focusRequester(focus).focusable()
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val k = when (e.key) { Key.DirectionLeft -> TabLogic.Key.Left; Key.DirectionRight -> TabLogic.Key.Right; Key.DirectionUp -> TabLogic.Key.Up; Key.DirectionDown -> TabLogic.Key.Down; Key.MoveHome -> TabLogic.Key.Home; Key.MoveEnd -> TabLogic.Key.End; else -> null }
                        when {
                            k != null && tabs.isNotEmpty() -> { focused = TabLogic.move(focused, k, tabs.size, columns); true }
                            (e.key == Key.Enter || e.key == Key.NumPadEnter) && tabs.isNotEmpty() -> { open(tabs[focused.coerceIn(0, tabs.lastIndex)]); true }
                            e.key == Key.Delete || e.key == Key.Backspace && query.isEmpty() -> { tabs.getOrNull(focused)?.let { vm.closeTab(it.id) }; true }
                            e.key == Key.Spacebar && tabs.isNotEmpty() -> { selection = selection.toggle(tabs[focused.coerceIn(0, tabs.lastIndex)].id); true }
                            e.isCtrlPressed && e.key == Key.A -> { selection = selection.selectAll(tabs); true }
                            else -> false
                        }
                    },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ vm.tabSwitcherOpen = false }) { Icon(Icons.Default.Close, "Close") }
                    Text(if (selection.active) "${selection.ids.size} selected" else "${state.activeSpace.emoji} ${state.activeSpace.name} · ${tabs.size} ${if (tabs.size == 1) "tab" else "tabs"}", Modifier.weight(1f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton({ vm.updateFeatures { it.copy(tabSwitcherView = if (grid) "list" else "grid") } }) { if (grid) Icon(Icons.Default.List, "Switch to list") else Text("▦", fontSize = 20.sp) }
                    var sortOpen by remember { mutableStateOf(false) }
                    Box {
                        IconButton({ sortOpen = true }) { Text("⇅", fontSize = 20.sp) }
                        DropdownMenu(sortOpen, { sortOpen = false }) {
                            listOf("recent" to "Most recent", "title" to "Title", "domain" to "Website", "opened" to "Order opened").forEach { (id, label) ->
                                DropdownMenuItem({ Text(if (f.tabSwitcherSort == id) "✓ $label" else label) }, { vm.updateFeatures { it.copy(tabSwitcherSort = id) }; sortOpen = false })
                            }
                        }
                    }
                }
                if (selection.active) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton({ selection = selection.selectAll(tabs) }) { Text("Select all") }
                        TextButton({ vm.pinTabs(selection.ids, true); selection = selection.clear() }) { Text("Pin") }
                        TextButton({ vm.pinTabs(selection.ids, false); selection = selection.clear() }) { Text("Unpin") }
                        TextButton({ vm.closeTabs(selection.ids); selection = selection.clear() }) { Text("Close") }
                        TextButton({ selection = selection.clear() }) { Text("Done") }
                    }
                } else {
                    OutlinedTextField(query, { query = it; focused = 0 }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search open tabs") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ vm.tabSwitcherOpen = false; vm.organizeTabs() }) { Text("Organize") }
                        TextButton({ vm.tabSwitcherOpen = false; vm.newTab() }) { Text("+ Tab") }
                        TextButton({ vm.tabSwitcherOpen = false; vm.openPrivateWindow() }) { Text("+ Private") }
                    }
                }
                if (tabs.isEmpty()) Text(if (query.isBlank()) "No open tabs." else "No tabs match \"$query\".", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (grid) LazyVerticalGrid(GridCells.Fixed(columns), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    gridItems(tabs, key = { it.id }) { t -> TabCard(vm, t, true, t.id == state.activeTabId, tabs.indexOf(t) == focused, t.id in selection.ids, selection.active, { selection = selection.toggle(t.id) }) { open(t) } }
                } else LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tabs, key = { it.id }) { t -> TabCard(vm, t, false, t.id == state.activeTabId, tabs.indexOf(t) == focused, t.id in selection.ids, selection.active, { selection = selection.toggle(t.id) }) { open(t) } }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCard(vm: BrowserViewModel, t: Tab, grid: Boolean, active: Boolean, keyFocus: Boolean, selected: Boolean, selecting: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val hide = t.isPrivate && vm.privateLocked
    val domain = TabLogic.domainOf(t)
    val borderColour = when { selected -> cs.tertiary; active -> cs.primary; keyFocus -> cs.outline; else -> Color.Transparent }
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(HRadius.card)
    val click = Modifier.clip16().border(if (selected || active || keyFocus) 2.dp else 0.dp, borderColour, shape)
        .combinedClickable(onClick = { if (selecting) onToggle() else onOpen() }, onLongClick = onToggle)
    @Composable fun Avatar(size: Int) = Box(Modifier.size(size.dp).background(cs.primaryContainer, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) { Text((domain.firstOrNull() ?: 'H').uppercase(), fontSize = (size / 2).sp, color = cs.onPrimaryContainer) }
    @Composable fun Menu() = DropdownMenu(menu, { menu = false }) {
        DropdownMenuItem({ Text("Duplicate tab") }, { menu = false; vm.duplicateTab(t.id) })
        DropdownMenuItem({ Text(if (t.pinned) "Unpin" else "Pin") }, { menu = false; vm.pinTabs(setOf(t.id), !t.pinned) })
        DropdownMenuItem({ Text(if (selected) "Deselect" else "Select") }, { menu = false; onToggle() })
        DropdownMenuItem({ Text("Close tab") }, { menu = false; vm.closeTab(t.id) })
    }
    if (grid) Card(Modifier.then(click)) {
        Column {
            Box(Modifier.fillMaxWidth().height(150.dp).background(cs.surfaceVariant), contentAlignment = Alignment.Center) {
                val bmp = if (hide) null else vm.thumbs[t.id]
                if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(domain.ifBlank { t.displayTitle }, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(12.dp))
                if (active) Box(Modifier.align(Alignment.TopStart).padding(6.dp).background(cs.primary, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) { Text("Active", color = cs.onPrimary, fontSize = 10.sp) }
                if (selecting) Checkbox(selected, { onToggle() }, Modifier.align(Alignment.TopEnd))
            }
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(18); Spacer(Modifier.width(6.dp))
                if (t.isPrivate) Text("Private · ", fontSize = 11.sp, color = cs.primary)
                Text(if (hide) "Private tab (locked)" else t.displayTitle, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                Box { IconButton({ menu = true }, Modifier.size(32.dp)) { Icon(Icons.Default.MoreVert, "Tab actions", Modifier.size(16.dp)) }; Menu() }
                IconButton({ vm.closeTab(t.id) }, Modifier.size(32.dp)) { Icon(Icons.Default.Close, "Close tab", Modifier.size(14.dp)) }
            }
        }
    } else Row(Modifier.fillMaxWidth().then(click).background(if (active) cs.secondaryContainer else cs.surface).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (selecting) Checkbox(selected, { onToggle() })
        Avatar(28); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (hide) "Private tab (locked)" else t.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(if (hide) "" else domain, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = cs.onSurfaceVariant)
        }
        if (t.isPrivate) Text("Private", fontSize = 11.sp, color = cs.primary)
        if (t.pinned) Text("📌", fontSize = 14.sp)
        Box { IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Tab actions") }; Menu() }
        IconButton({ vm.closeTab(t.id) }) { Icon(Icons.Default.Close, "Close tab") }
    }
}

private fun Modifier.clip16(): Modifier = this.then(Modifier.clip(RoundedCornerShape(HRadius.card)))
