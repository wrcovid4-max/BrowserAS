package com.thebrowser.core.features

/**
 * The Home page's three-dot menu, as a customisable list. Options are identified by stable ids (the same ids the toolbar
 * uses for menu commands), so a saved order survives updates: unknown ids are dropped, new options simply appear under Available.
 */
object HomeMenu {
    /** Every option that existed before customisation, in their original order. This is also the default menu. */
    val existing = listOf(
        "find_in_page", "hide_distracting_items", "show_hidden", "reader_view", "share_link", "send_page_to_another_device", "print_page",
        "save_for_offline_reading", "clip_to_research_note", "view_archived_copy", "open_in_small_window", "write_with_ai",
        "add_to_home_screen_as_app", "split_view", "open_pdf", "organize_tabs_by_topic", "new_private_window", "lock_private_tabs",
        "reopen_closed_tab", "ask_hydrogen", "favourite", "downloads", "security_privacy_centre", "hydrogen_recap", "watch_price_stock", "track_your_order", "customize_toolbar", "settings",
    )
    /** Added with customisation. They start under Available. */
    val added = listOf(
        "notes", "appearance_settings", "archives", "privacy_settings", "daily_hydrogen",
        "bookmark_this_page", "copy_link", "reload_page", "summarise_this_page", "new_tab", "show_all_tabs", "go_to_home_page",
        "duplicate_this_tab", "close_this_tab", "bookmarks", "history", "reading_list", "passwords", "dark_websites",
    )
    /** Individual Settings destinations can be pinned to the Home menu. Keep ids stable for saved preferences. */
    val settingsPages = listOf(
        "appearance", "layout", "appicon", "homemenu", "sitelook", "browsing", "tabsdevices", "spaces", "profiles",
        "routing", "extensions", "defaultapps", "security", "privacy", "permissions", "passwords", "bookmarks",
        "favourites", "history", "downloads", "notes", "reading", "archive", "collections", "library", "import",
        "recap", "ai", "agents", "agentcentre", "sync", "dailyhydrogen", "about"
    ).map { "settings_page_$it" }
    val catalogue: List<String> = existing + added + settingsPages

    fun default(): List<String> = existing

    /**
     * What the editor offers to add, by heading. Shortcuts to individual Settings pages are left out on purpose
     * (one "Settings" entry can open any page); ids already saved in someone's menu keep working.
     */
    val groups: List<Pair<String, List<String>>> = listOf(
        "This page" to listOf(
            "find_in_page", "bookmark_this_page", "share_link", "copy_link", "reload_page", "summarise_this_page", "reader_view",
            "hide_distracting_items", "show_hidden", "favourite", "save_for_offline_reading", "clip_to_research_note", "print_page",
            "send_page_to_another_device", "open_in_small_window", "add_to_home_screen_as_app", "view_archived_copy", "watch_price_stock", "open_pdf",
        ),
        "Tabs" to listOf(
            "new_tab", "new_private_window", "show_all_tabs", "go_to_home_page", "reopen_closed_tab", "duplicate_this_tab", "close_this_tab",
            "organize_tabs_by_topic", "lock_private_tabs", "split_view",
        ),
        "Your library" to listOf(
            "bookmarks", "history", "downloads", "reading_list", "notes", "passwords", "archives", "daily_hydrogen", "hydrogen_recap", "track_your_order",
        ),
        "Tools" to listOf("ask_hydrogen", "write_with_ai", "dark_websites", "security_privacy_centre", "customize_toolbar", "settings"),
    )

    /** Settings pages offered under the Settings entry's "Specific page". */
    val pickablePages = listOf("Appearance", "Layout", "Browsing", "TabsDevices", "Privacy", "Security", "Passwords", "Sync")

    /** The saved list with anything unknown or repeated removed. null (never customised) gives the default. */
    fun included(saved: List<String>?): List<String> = if (saved == null) default() else saved.filter { it in catalogue }.distinct()

    fun available(included: List<String>): List<String> = catalogue.filter { it !in included }

    fun add(list: List<String>, id: String): List<String> = if (id in catalogue && id !in list) list + id else list
    fun remove(list: List<String>, id: String): List<String> = list - id

    fun move(list: List<String>, from: Int, to: Int): List<String> {
        if (from !in list.indices) return list
        val t = to.coerceIn(0, list.lastIndex)
        if (t == from) return list
        val m = list.toMutableList(); val x = m.removeAt(from); m.add(t, x); return m
    }

    /** Drag handling: how many rows a drag of [dyPx] has crossed, given each row's height. */
    fun rowsCrossed(dyPx: Float, rowPx: Float): Int = if (rowPx <= 0f) 0 else (dyPx / rowPx).let { if (it >= 0) kotlin.math.floor(it).toInt() else kotlin.math.ceil(it).toInt() }
}

/** Names and colour tags for launcher icons. A custom name or colour only changes how the icon is shown inside Hydrogen. */
object IconLabels {
    private val hex = Regex("#[0-9a-fA-F]{6}")
    fun name(f: FeatureSettings, alias: String, default: String): String = f.iconNames[alias]?.takeIf { it.isNotBlank() } ?: default
    fun rename(f: FeatureSettings, alias: String, newName: String): FeatureSettings {
        val n = newName.trim().take(24)
        return f.copy(iconNames = if (n.isEmpty()) f.iconNames - alias else f.iconNames + (alias to n))
    }
    /** null clears the colour; a value that is not #RRGGBB is ignored. */
    fun recolour(f: FeatureSettings, alias: String, colour: String?): FeatureSettings = when {
        colour == null -> f.copy(iconColours = f.iconColours - alias)
        hex.matches(colour) -> f.copy(iconColours = f.iconColours + (alias to colour.uppercase()))
        else -> f
    }
    fun reset(f: FeatureSettings, alias: String) = f.copy(iconNames = f.iconNames - alias, iconColours = f.iconColours - alias)
}
