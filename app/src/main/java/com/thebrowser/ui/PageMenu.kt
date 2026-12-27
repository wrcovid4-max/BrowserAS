package com.thebrowser.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thebrowser.BrowserViewModel
import com.thebrowser.ManageSection
import com.thebrowser.TelemetryStore
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.model.Tab

internal class MenuItemSpec(val label: String, val enabled: Boolean = true, val reason: String? = null, val settingsSlot: Boolean = false, val onClick: () -> Unit)

/**
 * The browser menu. Phones get a bottom sheet (quick actions on top, then grouped rows); wide screens get a 280–320dp popover.
 * Both show exactly the same commands, so nothing is lost on either layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PageMenu(vm: BrowserViewModel, wide: Boolean, tab: Tab?, loading: Boolean, pdfOpen: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state = vm.state.collectAsStateWithLifecycle().value
    val hasPage = tab != null && tab.url.isNotBlank()
    val hidden = vm.hiddenCountForActiveSite()
    val share = {
        tab?.url?.takeIf { it.isNotBlank() }?.let {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, it), "Share"))
        }
        Unit
    }

    // A customised menu is used everywhere. Until the person changes it, websites keep the full grouped menu.
    val groups = if (!hasPage || state.settings.features.homeMenuIncluded != null) listOf(homeMenuSpecs(vm, state, tab, hasPage, wide, pdfOpen, share, hidden))
        else menuGroups(vm, state, tab, hasPage, wide, pdfOpen, share, hidden)

    if (wide) {
        DropdownMenu(
            expanded = true, onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = 280.dp, max = 320.dp).heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.7f).dp),
            shape = RoundedCornerShape(HRadius.menu),
        ) {
            groups.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = HSpace.x1), color = MaterialTheme.colorScheme.outlineVariant)
                g.forEach { m -> DropdownMenuItem(text = { MenuItemTitle(m) }, onClick = { onDismiss(); if (m.enabled) { if (tab?.isPrivate != true) TelemetryStore.record(context, "usage", m.label); m.onClick() } }, enabled = m.enabled || m.reason != null) }
            }
        }
    } else {
        ModalBottomSheet(onDismissRequest = onDismiss) {
            Column(
                Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.7f).dp).verticalScroll(rememberScrollState())
                    .navigationBarsPadding().padding(horizontal = HSpace.x2).padding(bottom = HSpace.x4),
            ) {
                val id = tab?.id
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = HSpace.x2), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Quick(Icons.Default.ArrowBack, "Back", id != null && vm.canBack[id] == true) { onDismiss(); vm.back() }
                    Quick(Icons.Default.ArrowForward, "Forward", id != null && vm.canForward[id] == true) { onDismiss(); vm.forward() }
                    Quick(if (loading) Icons.Default.Close else Icons.Default.Refresh, if (loading) "Stop" else "Reload", hasPage) { onDismiss(); if (loading) vm.stopLoading() else vm.reload() }
                    Quick(Icons.Default.Star, "Bookmark", hasPage, highlight = vm.isBookmarked(tab)) { onDismiss(); vm.toggleBookmark() }
                    Quick(Icons.Default.Share, "Share", hasPage) { onDismiss(); share() }
                    Quick(Icons.Default.Star, "Helium", true) { onDismiss(); vm.geminiOpen = !vm.geminiOpen }
                }
                groups.forEach { g ->
                    HorizontalDivider(Modifier.padding(vertical = HSpace.x1, horizontal = HSpace.x2), color = MaterialTheme.colorScheme.outlineVariant)
                    g.forEach { m -> MenuRow(m, onLong = { onDismiss(); vm.startToolbarEdit(idOfMenu(m.label)) }) { onDismiss(); if (tab?.isPrivate != true) TelemetryStore.record(context, "usage", m.label); m.onClick() } }
                }
            }
        }
    }
}

/** Every command in the menu, in groups. The toolbar uses the same list, so any command can be placed in a toolbar slot. */
internal fun menuGroups(
    vm: BrowserViewModel, state: com.thebrowser.core.model.BrowserState, tab: Tab?, hasPage: Boolean, wide: Boolean,
    pdfOpen: () -> Unit, share: () -> Unit, hidden: Int,
): List<List<MenuItemSpec>> {
    val page = buildList {
        add(MenuItemSpec("Find in page", hasPage, if (hasPage) null else "Open a website first.") { vm.findOpen = true })
        add(MenuItemSpec("Hide Distracting Items", hasPage && vm.engine.supportsContentScripts, if (!hasPage) "Open a website first." else if (!vm.engine.supportsContentScripts) "This browser engine can't run the page tools this needs." else null) { vm.startHideMode() })
        if (hidden > 0) add(MenuItemSpec("Show hidden items ($hidden)") { tab?.url?.let { AirTrafficControl.hostOf(it) }?.let(vm::showHiddenItems) })
        add(MenuItemSpec("Reader view", hasPage, if (hasPage) null else "Open an article first.") { vm.openReader() })
        if (wide) add(MenuItemSpec("Share link") { share() })
        add(MenuItemSpec("Send page to another device", hasPage, if (hasPage) null else "Open a website first.") { vm.sendPageToDevice() })
        add(MenuItemSpec("Print page", !vm.engine.displayName.startsWith("Gecko", true), if (vm.engine.displayName.startsWith("Gecko", true)) "Printing doesn't work with the Firefox engine yet." else null) { vm.print() })
        add(MenuItemSpec("Save for offline reading", hasPage, if (hasPage) null else "Open a website first.") { vm.saveOffline() })
        add(MenuItemSpec("Clip to research note", hasPage, if (hasPage) null else "Open a website first.") { vm.clipToNote(null) })
        add(MenuItemSpec("View archived copy", hasPage, if (hasPage) null else "Open a website first.") { tab?.url?.takeIf { it.startsWith("http") }?.let { vm.navigate("https://web.archive.org/web/" + it, inNewTab = true) } })
        add(MenuItemSpec("Open in small window", hasPage, if (hasPage) null else "Open a website first.") { tab?.url?.takeIf { it.isNotBlank() }?.let(vm::openFloating) })
        add(MenuItemSpec("Write with AI", hasPage, if (hasPage) null else "Open a website first.") { vm.openWriting() })
        add(MenuItemSpec("Add to home screen as app", hasPage, if (hasPage) null else "Open a website first.") { vm.pinWebApp() })
        add(MenuItemSpec("Split view", wide, if (wide) "Long-press a tab in the sidebar and choose Open in split." else "Split view needs a wider screen, like an unfolded phone or a tablet.") { vm.message = if (wide) "Long-press a tab in the sidebar → Open in split." else "Split view needs a wider screen." })
        add(MenuItemSpec("Watch price & stock", hasPage, if (hasPage) null else "Open a product page first.") { vm.watchCurrentPage() })
        add(MenuItemSpec("Open PDF") { pdfOpen() })
    }
    val tabs = buildList {
        add(MenuItemSpec("Organize tabs by topic", true, null) { vm.organizeTabs() })
        add(MenuItemSpec("New private window") { vm.openPrivateWindow() })
        if (state.tabs.any { it.isPrivate }) add(MenuItemSpec("Lock private tabs") { vm.lockPrivate() })
        add(MenuItemSpec("Reopen closed tab") { vm.reopenClosed() })
    }
    val browser = buildList {
        add(MenuItemSpec("Ask Helium") { vm.geminiOpen = !vm.geminiOpen })
        add(MenuItemSpec(if (vm.isPageFavourite(tab)) "Remove from favourites" else "Add to favourites", hasPage) { vm.togglePageFavourite() })
        add(MenuItemSpec("Downloads") { vm.manage = ManageSection.Downloads })
        add(MenuItemSpec("Security & Privacy Centre") { vm.manage = ManageSection.Security })
        add(MenuItemSpec("Track Your Order") { vm.ordersOpen = true })
        add(MenuItemSpec("Hydrogen Recap") { vm.manage = ManageSection.Recap })
        add(MenuItemSpec("Customize toolbar") { vm.startToolbarEdit(null) })
        val chosen = ManageSection.values().firstOrNull { it.name.equals(state.settings.features.menuSettingsPage, ignoreCase = true) }
        // If a page was picked in Customise Home Menu, its name takes the place of "Settings" and it opens that page.
        add(MenuItemSpec(chosen?.label ?: "Settings", settingsSlot = true) { vm.manage = chosen ?: ManageSection.Appearance })
    }
    return listOf(page, tabs, browser)
}

@Composable
private fun RowScope.Quick(icon: ImageVector, label: String, enabled: Boolean, highlight: Boolean = false, onClick: () -> Unit) {
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        highlight -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        Modifier.width(70.dp).clip(RoundedCornerShape(HRadius.control)).springClickable(enabled = enabled, onClick = onClick).padding(vertical = HSpace.x3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, Modifier.size(24.dp), tint = tint)
        Spacer(Modifier.height(HSpace.x1))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MenuRow(m: MenuItemSpec, onLong: () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = HSize.menuRow).clip(RoundedCornerShape(HRadius.control)).combinedClickable(enabled = m.enabled, onClick = onClick, onLongClick = onLong).padding(horizontal = HSpace.x4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MenuItemTitle(m, Modifier.weight(1f).padding(vertical = HSpace.x2))
    }
}


/** One menu label per row; the information action sits beside it instead of below it. */
@Composable
private fun MenuItemTitle(m: MenuItemSpec, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            m.label,
            Modifier.weight(1f).padding(end = HSpace.x1),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (m.enabled) 1f else 0.62f),
        )
        InfoIcon(m.label, menuInfo(m.label))
    }
}


/** What each menu command does. Always available behind the (i), whether or not a website is open. */
private fun menuInfo(label: String): String = when {
    label.startsWith("Hide Distracting") -> "Tap parts of a page you don't want to see, like banners, pop-ups or side panels, and they stay hidden on that website next time. You can bring them back any time."
    label.startsWith("Show hidden") -> "Shows the parts of this website you hid earlier, or hides them again. Works on the website that is open."
    label == "Find in page" -> "Search for a word or phrase on the page you are reading and jump between the matches."
    label == "Reader view" -> "Shows the article in a clean, simple layout with bigger text and no clutter. You can change the text size and background."
    label == "Save for offline reading" -> "Saves a copy of the page text to your Reading list so you can read it later without internet."
    label == "Clip to research note" -> "Adds the selected text, or the page, with its address to a research note so you can collect what you find."
    label == "Print page" -> "Prints the page or saves it as a PDF using your phone's print options."
    label == "Share link" -> "Sends the address of this page to another app or person, with tracking parts removed."
    label == "Open in small window" -> "Opens this page in a small window that floats over the browser. Drag it by its title bar, resize it from the corner, and press Open as tab to make it a normal tab."
    label == "Organize tabs by topic" -> "Groups your open tabs by subject, for example all your Travel tabs together, like Safari and Dia do. You see the groups first and can rename them. It can use the AI, which only sees page titles and website names, or simple rules on this phone that send nothing."
    label.startsWith("Write with AI") -> "Click into a text box on the page first. The AI can rewrite, shorten, improve or draft the text. You read the result and choose whether to put it in the box. It is never sent or submitted for you."
    label == "Send page to another device" -> "Sends this page's address through your phone's share sheet, for example Nearby Share, a message or email, so you choose exactly which device or person gets it."
    label == "Customize toolbar" -> "Change the five buttons at the top of the browser. Press and hold any command in this menu to pick it up, then tap the toolbar button it should replace. Press and hold a toolbar button, then drag it, to change the order."
    label == "View archived copy" -> "Opens the saved copy of this page from the Internet Archive (Wayback Machine). Useful if the page changed or disappeared."
    label.startsWith("Add to home screen") -> "Adds this website to your phone's home screen like an app. It opens in its own window."
    label == "Split view" -> "Shows two pages side by side on a wide screen."
    label.startsWith("Open PDF") -> "Opens a PDF file from your phone so you can read, search and mark it up."
    label == "New private window" -> "Opens a separate Private window that doesn't remember history, cookies or searches. Closing it erases everything."
    label == "Lock private tabs" -> "Locks your private tabs behind your phone's screen lock so nobody else can open them."
    label == "Reopen closed tab" -> "Brings back the tab you closed most recently."
    label == "Hydrogen Recap" -> "Your time spent, websites visited, searches, weekly and yearly recaps, and achievements. All of it stays on this phone."
    label == "Track Your Order" -> "Orders you chose to save, and products you're watching for price drops and stock."
    label == "Watch price & stock" -> "Tells you when this product gets cheaper or comes back in stock."
    label == "Bookmark this page" || label == "Remove bookmark" -> "Saves this page to your bookmarks, or takes it out again."
    label == "Copy link" -> "Copies the address of this page so you can paste it somewhere else."
    label == "Reload page" -> "Loads this page again."
    label == "Summarise this page" -> "Gives a short summary from the AI assistant. It sends the page text to the AI company you chose."
    label == "Show all tabs" -> "Opens the tab switcher."
    label == "Dark websites" -> "Turns dark mode for websites on or off. Open tabs reload."
    label == "Downloads" -> "Shows files you downloaded and lets you open, share or delete them."
    label == "Ask Helium" || label == "Ask AI" -> "Opens the AI assistant. It can summarise the page, answer questions about it, compare tabs and help you write. It only sends what you approve."
    label.startsWith("Security") -> "Shows what Hydrogen blocked, checks your security settings and lets you change how strongly you are protected."
    label == "Settings" -> "All of the browser's settings: appearance, privacy, AI, agents, sync and more."
    else -> "Opens $label."
}
