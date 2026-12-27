package com.thebrowser.ui

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.BrowserViewModel
import com.thebrowser.core.model.BrowserState
import com.thebrowser.core.model.Tab

/** The five toolbar buttons on a phone: any built-in button or any command from the menu, in any order. */
internal val DEFAULT_TOOLBAR = listOf("sidebar", "home", "tabs", "bookmark", "more")

/** Always exactly five slots, and the menu button ("more") is always one of them so the menu can never be lost. */
internal fun List<String>.fixedSlots(): List<String> {
    val l = (this + DEFAULT_TOOLBAR).distinct().take(5).toMutableList()
    if ("more" !in l) l[4] = "more"
    return l
}

internal fun idOfMenu(label: String): String = when {
    label.startsWith("Show hidden") -> "show_hidden"
    label.endsWith("favourites") -> "favourite"
    label == "Ask Helium" -> "ask_hydrogen"
    label == "Remove bookmark" -> "bookmark_this_page"
    else -> label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
}

private val glyphs = mapOf(
    "hide_distracting_items" to "🙈", "show_hidden" to "👁", "find_in_page" to "🔎", "reader_view" to "📖", "save_for_offline_reading" to "💾",
    "clip_to_research_note" to "📎", "print_page" to "🖨", "share_link" to "↗", "open_in_small_window" to "🪟", "organize_tabs_by_topic" to "🗂",
    "write_with_ai" to "✍", "send_page_to_another_device" to "📤", "view_archived_copy" to "🕰", "add_to_home_screen_as_app" to "📲",
    "split_view" to "◫", "open_pdf" to "📄", "new_private_window" to "🕶", "lock_private_tabs" to "🔒", "reopen_closed_tab" to "↩",
    "downloads" to "⬇", "ask_gemini" to "✦", "favourite" to "♥", "security_privacy_centre" to "🛡", "settings" to "⚙", "customize_toolbar" to "🧰", "hydrogen_recap" to "🏆", "watch_price_stock" to "🔔", "track_your_order" to "📦",
)

internal class ToolbarCmd(val id: String, val label: String, val enabled: Boolean, val onClick: () -> Unit)

/** Built-in buttons plus every menu command, by id. */
@Composable
internal fun rememberToolbarCommands(vm: BrowserViewModel, state: BrowserState, tab: Tab?, loading: Boolean, hasPage: Boolean, pdfOpen: () -> Unit, onMenu: () -> Unit): Map<String, ToolbarCmd> {
    val context = LocalContext.current
    val share = {
        tab?.url?.takeIf { it.isNotBlank() }?.let { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, it), "Share")) }
        Unit
    }
    val id = tab?.id
    val map = LinkedHashMap<String, ToolbarCmd>()
    map["sidebar"] = ToolbarCmd("sidebar", "Sidebar", true, onMenu)
    map["home"] = ToolbarCmd("home", "Home", true) { vm.goHome() }
    map["back"] = ToolbarCmd("back", "Back", id != null && vm.canBack[id] == true) { vm.back() }
    map["forward"] = ToolbarCmd("forward", "Forward", id != null && vm.canForward[id] == true) { vm.forward() }
    map["reload"] = ToolbarCmd("reload", if (loading) "Stop" else "Reload", hasPage) { if (loading) vm.stopLoading() else vm.reload() }
    map["bookmark"] = ToolbarCmd("bookmark", "Bookmark", hasPage) { vm.toggleBookmark() }
    map["share"] = ToolbarCmd("share", "Share", hasPage) { share() }
    map["tabs"] = ToolbarCmd("tabs", "Tabs", true) { vm.captureThumbs(); vm.tabSwitcherOpen = true }
    map["more"] = ToolbarCmd("more", "Menu", true) { }
    (menuGroups(vm, state, tab, hasPage, false, pdfOpen, share, vm.hiddenCountForActiveSite()).flatten() + extraMenuSpecs(vm, state, tab, hasPage)).forEach { m ->
        val mid = (if (m.settingsSlot) "settings" else idOfMenu(m.label))
        if (mid !in map) map[mid] = ToolbarCmd(mid, m.label, m.enabled, m.onClick)
    }
    return map
}

/**
 * Phone toolbar: [slot 1][slot 2] address [slot 3][slot 4][slot 5].
 * In edit mode the slots are outlined: tap one to put the picked-up command there, or press and hold one and drag to reorder.
 */
@Composable
internal fun PhoneToolbarRow(
    vm: BrowserViewModel, state: BrowserState, tab: Tab?, loading: Boolean, tabCount: Int,
    cmds: Map<String, ToolbarCmd>, address: @Composable RowScope.() -> Unit, moreButton: @Composable () -> Unit,
) {
    val slots = state.settings.toolbarSlots.fixedSlots()
    Row(Modifier.fillMaxWidth().padding(horizontal = HSpace.x1, vertical = HSpace.x1), verticalAlignment = Alignment.CenterVertically) {
        val left = state.settings.features.leftHanded // left-handed mode mirrors the order of the buttons
        for (j in 0..4) {
            val i = if (left) 4 - j else j
            if (j == 2) address()
            key(slots[i]) { ToolbarSlot(vm, slots[i], i, cmds[slots[i]], tab, loading, tabCount, moreButton) }
        }
    }
    if (vm.toolbarEditing) ToolbarEditBar(vm, cmds)
}

@Composable
private fun ToolbarSlot(vm: BrowserViewModel, id: String, index: Int, cmd: ToolbarCmd?, tab: Tab?, loading: Boolean, tabCount: Int, moreButton: @Composable () -> Unit) {
    val editing = vm.toolbarEditing
    val thresholdPx = with(LocalDensity.current) { 40.dp.toPx() }
    val currentIndex by rememberUpdatedState(index)
    val cs = MaterialTheme.colorScheme
    val dragModifier = if (editing) Modifier
        .border(1.dp, cs.primary, RoundedCornerShape(12.dp))
        .pointerInput(id) {
            var acc = 0f
            detectDragGesturesAfterLongPress(
                onDragStart = { acc = 0f },
                onDrag = { change, drag ->
                    change.consume()
                    acc += drag.x
                    if (acc > thresholdPx && currentIndex < 4) { vm.moveSlot(currentIndex, currentIndex + 1); acc = 0f }
                    else if (acc < -thresholdPx && currentIndex > 0) { vm.moveSlot(currentIndex, currentIndex - 1); acc = 0f }
                },
            )
        } else Modifier
    Box(Modifier.size(HSize.touch).then(dragModifier), contentAlignment = Alignment.Center) {
        val enabled = cmd?.enabled ?: true
        when (id) {
            "tabs" -> TabCounter(tabCount) { cmd?.onClick?.invoke() }
            "more" -> moreButton()
            else -> IconButton(onClick = { cmd?.onClick?.invoke() }, enabled = enabled, modifier = Modifier.size(HSize.touch)) {
                when (id) {
                    "sidebar" -> Icon(Icons.Default.Menu, "Sidebar")
                    "home" -> Icon(Icons.Default.Home, "Home", Modifier.size(HSize.icon))
                    "back" -> Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    "forward" -> Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward")
                    "reload" -> Icon(if (loading) Icons.Default.Close else Icons.Default.Refresh, if (loading) "Stop" else "Reload")
                    "bookmark" -> Icon(Icons.Default.Star, "Bookmark", tint = if (vm.isBookmarked(tab)) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.7f))
                    "share" -> Icon(Icons.Default.Share, "Share")
                    else -> Text(glyphs[id] ?: (cmd?.label ?: id).take(2), fontSize = 20.sp, maxLines = 1, softWrap = false)
                }
            }
        }
        // In edit mode taps place the picked-up command instead of running the button.
        if (editing) Box(Modifier.matchParentSize().springClickable { vm.onSlotTapped(index) })
    }
}

@Composable
private fun ToolbarEditBar(vm: BrowserViewModel, cmds: Map<String, ToolbarCmd>) {
    val held = vm.toolbarHeld
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Row(Modifier.fillMaxWidth().padding(start = HSpace.x3, end = HSpace.x1), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (held != null) "Tap a button to replace it with ${cmds[held]?.label ?: "this"}." else "Press and hold a button, then drag it to change the order.",
                Modifier.weight(1f), fontSize = 13.sp,
            )
            TextButton({ vm.resetToolbar() }) { Text("Reset") }
            TextButton({ vm.endToolbarEdit() }) { Text("Done") }
        }
    }
}
