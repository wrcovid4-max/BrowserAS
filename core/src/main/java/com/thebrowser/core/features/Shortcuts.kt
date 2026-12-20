package com.thebrowser.core.features

data class ShortcutDef(val id: String, val label: String, val group: String, val keys: String, val ctrl: Boolean, val shift: Boolean, val alt: Boolean, val key: String)

/** Keyboard shortcut table, used both to handle key events and to render the discoverable reference sheet (Ctrl+/ or Ctrl+?). */
object Shortcuts {
    private fun s(id: String, label: String, group: String, key: String, ctrl: Boolean = true, shift: Boolean = false, alt: Boolean = false): ShortcutDef {
        val parts = buildList { if (ctrl) add("Ctrl"); if (shift) add("Shift"); if (alt) add("Alt"); add(key.uppercase()) }
        return ShortcutDef(id, label, group, parts.joinToString(" + "), ctrl, shift, alt, key.lowercase())
    }
    /** Must stay in step with BrowserViewModel.onShortcut: this is both the reference sheet and the lookup used by tests. */
    val all = listOf(
        s("new_tab", "New tab", "Tabs", "t"), s("close_tab", "Close tab", "Tabs", "w"), s("reopen_tab", "Reopen closed tab", "Tabs", "t", shift = true),
        s("new_private", "New private window", "Tabs", "n", shift = true), s("duplicate_tab", "Duplicate tab", "Tabs", "d", alt = true),
        s("tab_switcher", "Tab switcher", "Tabs", "tab"), s("tab_switcher_e", "Tab switcher (alternative)", "Tabs", "e"),
        s("focus_address", "Address bar / command bar", "Navigation", "l"), s("focus_address_k", "Address bar (alternative)", "Navigation", "k"),
        s("reload", "Reload", "Navigation", "r"), s("reload_unblocked", "Reload without blocking", "Navigation", "r", shift = true),
        s("back", "Back", "Navigation", "left", ctrl = false, alt = true), s("forward", "Forward", "Navigation", "right", ctrl = false, alt = true),
        s("find", "Find in page", "Page", "f"), s("bookmark", "Bookmark page", "Page", "d"), s("summarise", "Summarise page", "Page", "s", shift = true),
        s("zoom_in", "Zoom in", "Page", "="), s("zoom_out", "Zoom out", "Page", "-"), s("zoom_reset", "Reset zoom", "Page", "0"),
        s("gemini", "AI panel", "Hydrogen", "g", shift = true), s("sidebar", "Show / hide sidebar", "Hydrogen", "b", shift = true),
        s("history", "History", "Hydrogen", "h"), s("agent_centre", "Agent Centre", "Hydrogen", "j"), s("spaces", "Spaces", "Hydrogen", ","),
        s("recap", "Browsing recaps", "Hydrogen", "y", shift = true), s("shortcuts", "Keyboard shortcuts", "Hydrogen", "/"),
    )
    fun match(key: String, ctrl: Boolean, shift: Boolean, alt: Boolean): ShortcutDef? =
        all.firstOrNull { it.key == key.lowercase() && it.ctrl == ctrl && it.shift == shift && it.alt == alt }
    fun grouped(): Map<String, List<ShortcutDef>> = all.groupBy { it.group }
    fun duplicates(): List<String> = all.groupBy { Triple(it.key, it.ctrl to it.shift, it.alt) }.filter { it.value.size > 1 }.map { e -> e.value.joinToString { it.id } }
}
