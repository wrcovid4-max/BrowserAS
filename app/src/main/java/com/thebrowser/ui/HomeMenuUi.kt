package com.thebrowser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.core.features.HomeMenu

/** Label and glyph for every option the Home menu can hold. Existing options keep the labels they always had. */
internal val HOME_MENU_INFO: Map<String, Pair<String, String>> = mapOf(
    "find_in_page" to ("Find in page" to "🔎"), "hide_distracting_items" to ("Hide Distracting Items" to "🙈"), "show_hidden" to ("Show hidden items" to "👁"),
    "reader_view" to ("Reader view" to "📖"), "share_link" to ("Share link" to "↗"), "send_page_to_another_device" to ("Send page to another device" to "📤"),
    "print_page" to ("Print page" to "🖨"), "save_for_offline_reading" to ("Save for offline reading" to "💾"), "clip_to_research_note" to ("Clip to research note" to "📎"),
    "view_archived_copy" to ("View archived copy" to "🕰"), "open_in_small_window" to ("Open in small window" to "🪟"), "write_with_ai" to ("Write with AI" to "✍"),
    "add_to_home_screen_as_app" to ("Add to home screen as app" to "📲"), "split_view" to ("Split view" to "◫"), "open_pdf" to ("Open PDF" to "📄"),
    "organize_tabs_by_topic" to ("Organize tabs by topic" to "🗂"), "new_private_window" to ("New private window" to "🕶"), "lock_private_tabs" to ("Lock private tabs" to "🔒"),
    "reopen_closed_tab" to ("Reopen closed tab" to "↩"), "ask_hydrogen" to ("Ask Helium" to "✦"), "favourite" to ("Add to favourites" to "♥"), "downloads" to ("Downloads" to "⬇"),
    "security_privacy_centre" to ("Security & Privacy Centre" to "🛡"), "customize_toolbar" to ("Customize toolbar" to "🧰"), "hydrogen_recap" to ("Hydrogen Recap" to "🏆"), "watch_price_stock" to ("Watch price & stock" to "🔔"), "track_your_order" to ("Track Your Order" to "📦"), "settings" to ("Settings" to "⚙"),
    "notes" to ("Notes" to "📝"), "appearance_settings" to ("Appearance Settings" to "🎨"), "archives" to ("Archives" to "🗄"), "privacy_settings" to ("Privacy Settings" to "🔐"),
    "daily_hydrogen" to ("Daily Hydrogen" to "📰"),
)
private fun settingsSectionForMenuId(id: String): ManageSection? =
    if (!id.startsWith("settings_page_")) null else ManageSection.values().firstOrNull {
        "settings_page_" + it.name.lowercase() == id
    }
private fun label(id: String) = settingsSectionForMenuId(id)?.label ?: HOME_MENU_INFO[id]?.first ?: id
private fun glyph(id: String) = if (settingsSectionForMenuId(id) != null) "⚙" else HOME_MENU_INFO[id]?.second ?: "•"

/** The Home page's menu as set by the person: the included options in order, resolved to real actions. Items that don't apply right now are skipped. */
internal fun homeMenuSpecs(vm: BrowserViewModel, state: com.thebrowser.core.model.BrowserState, tab: com.thebrowser.core.model.Tab?, hasPage: Boolean, wide: Boolean, pdfOpen: () -> Unit, share: () -> Unit, hidden: Int): List<MenuItemSpec> {
    val full = menuGroups(vm, state, tab, hasPage, wide, pdfOpen, share, hidden).flatten()
    val pageEntry = full.firstOrNull { it.chosenPage }
    val all = full.filterNot { it.chosenPage }.associateBy { idOfMenu(it.label) }.toMutableMap()
    all["share_link"] = MenuItemSpec("Share link", hasPage, if (hasPage) null else "Open a website first.") { share() }
    all["notes"] = MenuItemSpec("Notes") { vm.manage = ManageSection.Notes }
    all["appearance_settings"] = MenuItemSpec("Appearance Settings") { vm.manage = ManageSection.Appearance }
    all["archives"] = MenuItemSpec("Archives") { vm.manage = ManageSection.Archive }
    all["privacy_settings"] = MenuItemSpec("Privacy Settings") { vm.manage = ManageSection.Privacy }
    all["daily_hydrogen"] = MenuItemSpec("Daily Hydrogen") { vm.manage = ManageSection.DailyHydrogen }
    ManageSection.values().forEach { section ->
        all["settings_page_${section.name.lowercase()}"] = MenuItemSpec(section.label) { vm.manage = section }
    }
    val included = HomeMenu.included(state.settings.features.homeMenuIncluded)
    // Keep Settings as the parent destination and show the one configured page as a
    // separate, clearly labelled shortcut. The page shortcut is never allowed to multiply.
    val items = included.mapNotNull { id ->
        val section = settingsSectionForMenuId(id)
        if (section != null) MenuItemSpec("${section.label} Tab") { vm.manage = section }
        else all[id]
    }
    // Never leave the person without a way back into Settings.
    val canReachSettings = included.any { it == "settings" || it.startsWith("settings_page_") }
    val menu = (if (canReachSettings) items else items + listOfNotNull(all["settings"])).toMutableList()
    if (pageEntry != null && menu.none { it.label == pageEntry.label || it.label == "${pageEntry.label} Tab" }) {
        val after = menu.indexOfFirst { it.label == "Settings" }
        menu.add(if (after < 0) menu.size else after + 1, pageEntry)
    }
    return menu
}

@Composable
private fun Control(plus: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(28.dp).background(if (plus) Color(0xFF34C759) else Color(0xFFFF3B30), CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = if (plus) "Add to menu" else "Remove from menu" },
        contentAlignment = Alignment.Center,
    ) { Text(if (plus) "+" else "−", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp) }
}

/** "Settings" with a choice underneath: one Settings page that also gets its own entry in the menu. */
@Composable
private fun SettingsRowLabel(chosen: String, choose: (String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val current = ManageSection.values().firstOrNull { it.name.equals(chosen, ignoreCase = true) }
    Column(modifier) {
        Text("Settings", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        Box {
            Row(Modifier.clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
                Text("Also show: " + (current?.label ?: "No page"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.Default.ArrowDropDown, "Choose a Settings page", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                DropdownMenuItem(text = { Text("No page") }, onClick = { choose(""); open = false },
                    trailingIcon = { if (current == null) Icon(Icons.Default.Check, "Selected") })
                HomeMenu.settingsPages.mapNotNull(::settingsSectionForMenuId).forEach { section ->
                    DropdownMenuItem(text = { Text(section.label) }, onClick = { choose(section.name); open = false },
                        trailingIcon = { if (current == section) Icon(Icons.Default.Check, "Selected") })
                }
            }
        }
    }
}

/** Settings → Appearance → Customise Home menu. Edit mode in the style of the classic iOS Control Center: − and + buttons, drag to reorder, live preview. */
@Composable
fun HomeMenuEditor(vm: BrowserViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val included = HomeMenu.included(state.settings.features.homeMenuIncluded)
    val available = HomeMenu.available(included).filterNot { it.startsWith("settings_page_") }
    val includedNow by rememberUpdatedState(included)
    fun save(list: List<String>) = vm.updateFeatures { it.copy(homeMenuIncluded = list) }
    val chosenPage = state.settings.features.menuSettingsPage
    fun choosePage(name: String) = vm.updateFeatures { f ->
        // Older versions added a second "… Tab" entry; the choice now lives on Settings itself.
        val list = f.homeMenuIncluded?.let { l -> l.filterNot { it.startsWith("settings_page_") }.let { if (l.size != it.size) HomeMenu.add(it, "settings") else it } }
        f.copy(menuSettingsPage = name, homeMenuIncluded = list)
    }
    val pageName = ManageSection.values().firstOrNull { it.name.equals(chosenPage, true) }?.label
    val rowDp = 56.dp
    val rowPx = with(LocalDensity.current) { rowDp.toPx() }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ vm.manage = ManageSection.Appearance }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to Appearance") }
            Text("Customise Home Menu", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton({ save(HomeMenu.default()); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }) { Text("Reset") }
        }
        LazyColumn(Modifier.weight(1f).widthIn(max = 640.dp).align(Alignment.CenterHorizontally).fillMaxWidth(), contentPadding = PaddingValues(bottom = HSpace.x6)) {
            item {
                Text("PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = HSpace.x2, top = HSpace.x2, bottom = HSpace.x1))
                Surface(shape = RoundedCornerShape(HRadius.menu), tonalElevation = 2.dp, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()).padding(vertical = HSpace.x1)) {
                        if (included.isEmpty()) Text("The menu is empty. Tap + below to add options.", Modifier.padding(HSpace.x4), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        included.forEach { id -> Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x4, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Text(glyph(id), Modifier.width(30.dp)); Text(label(id), style = MaterialTheme.typography.bodyLarge) }
                            if (id == "settings" && pageName != null && included.none { label(it) == pageName }) Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x4, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Text("⚙", Modifier.width(30.dp)); Text(pageName, style = MaterialTheme.typography.bodyLarge) }
                        }
                    }
                }
                Text("INCLUDED OPTIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = HSpace.x2, top = HSpace.x6, bottom = HSpace.x1))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            items(included, key = { "i:$it" }) { id ->
                val lifted = dragging == id
                Row(
                    Modifier.fillMaxWidth().height(rowDp).animateItem().zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { translationY = if (lifted) dy else 0f }
                        .then(if (lifted) Modifier.shadow(8.dp).background(MaterialTheme.colorScheme.surface) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Control(plus = false) { save(HomeMenu.remove(included, id)); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    Spacer(Modifier.width(HSpace.x3)); Text(glyph(id), Modifier.width(28.dp), fontSize = 18.sp)
                    if (id == "settings") SettingsRowLabel(chosenPage, ::choosePage, Modifier.weight(1f))
                    else Text(label(id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Box(
                        Modifier.size(48.dp, rowDp).semantics { contentDescription = "Drag to reorder ${label(id)}" }.pointerInput(id) {
                            detectDragGestures(
                                onDragStart = { dragging = id; dy = 0f; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDrag = { change, d ->
                                    change.consume(); dy += d.y
                                    val n = HomeMenu.rowsCrossed(dy, rowPx)
                                    if (n != 0) {
                                        val from = includedNow.indexOf(id)
                                        save(HomeMenu.move(includedNow, from, from + n)); dy -= n * rowPx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = { dragging = null; dy = 0f }, onDragCancel = { dragging = null; dy = 0f },
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text("≡", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            item {
                Text("AVAILABLE OPTIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = HSpace.x2, top = HSpace.x6, bottom = HSpace.x1))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (available.isEmpty()) Text("Everything is already in the menu.", Modifier.padding(HSpace.x4), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(available, key = { "a:$it" }) { id ->
                Column(Modifier.fillMaxWidth().animateItem()) {
                    Row(Modifier.fillMaxWidth().height(rowDp), verticalAlignment = Alignment.CenterVertically) {
                        Control(plus = true) {
                        val next = if (id == "settings") {
                            HomeMenu.add(included.filterNot { it.startsWith("settings_page_") }, id)
                        } else HomeMenu.add(included, id)
                        save(next)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                        Spacer(Modifier.width(HSpace.x3)); Text(glyph(id), Modifier.width(28.dp), fontSize = 18.sp)
                        if (id == "settings") SettingsRowLabel(chosenPage, ::choosePage, Modifier.weight(1f))
                        else Text(label(id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    }
                    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            item { Text("This menu is used on the Home page and on websites.", Modifier.padding(HSpace.x4), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
