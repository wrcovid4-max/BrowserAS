package com.thebrowser.core.features

import kotlinx.serialization.Serializable

/** Appearance of *websites* (not Hydrogen's own interface font/theme, which stay in ThemeSettings). Empty / 0 = leave the page alone. */
@Serializable
data class SiteAppearance(
    val fontFamily: String = "",      // CSS family name, e.g. "Georgia"; empty = page's own
    val fontScalePercent: Int = 100,  // 50..300
    val minFontPx: Int = 0,           // 0 = off, else 8..32
    val backgroundColor: String = "", // #RRGGBB or empty
    val textColor: String = "",
    val darkPage: Boolean = false,    // accessible dark presentation; media is not inverted
) {
    val isDefault get() = this == SiteAppearance()
}

@Serializable
data class SiteSearchShortcut(val keyword: String, val name: String, val urlTemplate: String) // template contains %s

/** Per-site content blocking / permission overrides. null = follow the global setting. */
@Serializable
data class SiteControls(
    val blockTrackers: Boolean? = null,
    val blockAds: Boolean? = null,
    val blockCookieBanners: Boolean? = null,
    val blockPopups: Boolean? = null,
    val blockScripts: Boolean? = null,
    val blockThirdPartyCookies: Boolean? = null,
    val protectionOff: Boolean = false,
    val permissionOverrides: Map<String, String> = emptyMap(), // permission kind → allow | ask | block
)

/**
 * Settings for the features added in the "missing features" pass. One nested object so older saved state loads unchanged
 * (every field has a default and the JSON decoder ignores unknown keys).
 */
@Serializable
data class FeatureSettings(
    // tabs
    val tabSwitcherView: String = "grid",          // grid | list
    val tabSwitcherSort: String = "recent",        // recent | title | domain | opened
    // privacy
    val alwaysPrivate: Boolean = false,
    val disableHistory: Boolean = false,
    val disableBookmarks: Boolean = false,
    val excludeAdultFromHistory: Boolean = true,
    val privateSpaceIds: List<String> = emptyList(),
    // device & input
    val leftHanded: Boolean = false,
    val desktopLayoutWhenUnfolded: Boolean = true,
    val keyboardShortcuts: Boolean = true,
    val trackpadGestures: Boolean = true,
    // search
    val siteSearchShortcuts: List<SiteSearchShortcut> = SiteSearch.defaults,
    val doubleTapSpaceSiteSearch: Boolean = true,
    // websites
    val globalAppearance: SiteAppearance = SiteAppearance(),
    val siteAppearance: Map<String, SiteAppearance> = emptyMap(),   // host → overrides
    val siteControls: Map<String, SiteControls> = emptyMap(),       // host → overrides
    // blocking (global additions)
    val blockCookieBanners: Boolean = false,
    val blockScriptsOnUntrusted: Boolean = false,
    // reader & media
    val readerFont: String = "default",            // default | serif | mono
    val readerJustify: Boolean = false,
    val autoReader: Boolean = false,               // open articles in Reader view by itself
    val recapMenuAdded: Boolean = false,
    val shoppingMenuAdded: Boolean = false,        // one-time: order tracking and price watch added to a customised menu
    val menuSettingsPage: String = "",              // which Settings page the menu's "Settings" opens; blank = the usual one
    val vpnMode: String = "off",                   // off | wireguard | openvpn | app
    val vpnName: String = "",                      // tunnel or profile name in that VPN app
    val vpnApp: String = "",                       // package of another VPN app to open           // one-time: "Hydrogen Recap" added to a customised menu
    val playbackSpeed: Float = 1f,
    val miniPlayer: Boolean = true,                // controls for the video/audio playing on the current page
    // app & ecosystem
    val appLinks: String = "ask",                  // ask | open_in_app | stay_in_browser
    // sync (what to include in the shared format)
    val syncBookmarks: Boolean = true,
    val syncSpaces: Boolean = true,
    val syncSettings: Boolean = true,
    val sharedSyncUri: String? = null,             // the file the shared (Android/iOS/macOS) sync document is kept in
    // recaps
    val recapNotifyWeekly: Boolean = false,        // all three are opt-in
    val recapNotifyAnnual: Boolean = false,
    val recapNotifyAchievements: Boolean = false,
    val appLinkOverrides: Map<String, String> = emptyMap(), // host → ask | open_in_app | stay_in_browser
    // address bar
    val autoExpandAddressBar: Boolean = true,      // expand the address bar by itself when a long link or text is pasted or typed
    // home menu (the three-dot menu on the Home page): null = the default list
    val homeMenuIncluded: List<String>? = null,
    // app icon names and colour tags the person chose (alias → value)
    val iconNames: Map<String, String> = emptyMap(),
    val iconColours: Map<String, String> = emptyMap(),
    // import
    val cleanupKeepPasswords: Boolean = true,      // always true in practice: cleanup never touches the vault; shown for clarity
)
