package com.thebrowser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thebrowser.ManageSection

/** Every setting you can look for, with words people might type. Tapping a result opens the section it is in. */
internal data class SettingEntry(val title: String, val keywords: String, val section: ManageSection)

private val INDEX = listOf(
    // --- added with the missing-features pass ---
    SettingEntry("App Icon", "launcher icon logo preview apply rename colour gallery", ManageSection.AppIcon),
    SettingEntry("Customise Home menu", "home page three dot menu notes archives privacy appearance control centre plus minus reorder", ManageSection.Layout),
    SettingEntry("Expand long links automatically", "address bar multi line expand url long paste edit", ManageSection.Layout),
    SettingEntry("Tab switcher view", "grid list tabs thumbnails sort search open tabs duplicate multi select", ManageSection.TabsDevices),
    SettingEntry("Always Private Mode", "private incognito every tab", ManageSection.Privacy),
    SettingEntry("Disable History", "history do not record", ManageSection.Privacy),
    SettingEntry("Disable Bookmarks", "bookmarks do not save", ManageSection.Privacy),
    SettingEntry("Private Spaces", "private space dedicated", ManageSection.Privacy),
    SettingEntry("Keep adult websites out of history", "adult nsfw history", ManageSection.Privacy),
    SettingEntry("Reload without blocking", "long press reload shield unblock ctrl shift r", ManageSection.Security),
    SettingEntry("Left-handed mode", "left hand mirror toolbar", ManageSection.TabsDevices),
    SettingEntry("Foldable and tablet layout", "fold unfold desktop layout tablet", ManageSection.TabsDevices),
    SettingEntry("Keyboard shortcuts", "keyboard keys hotkeys ctrl reference", ManageSection.TabsDevices),
    SettingEntry("Trackpad gestures", "trackpad mouse swipe", ManageSection.TabsDevices),
    SettingEntry("Site search shortcuts", "yt keyword custom search double space", ManageSection.Browsing),
    SettingEntry("Mini Player", "player video audio controls floating popup turn off disable", ManageSection.Browsing),
    SettingEntry("Playback speed", "video audio speed media", ManageSection.Browsing),
    SettingEntry("Reader font, justified text and Night theme", "reader mono serif justify night black", ManageSection.Browsing),
    SettingEntry("Telemetry", "telemetry crash usage performance privacy data", ManageSection.Privacy),
    SettingEntry("Auto VPN", "vpn wireguard openvpn connect", ManageSection.Privacy),
    SettingEntry("Open articles in Reader view (auto-reader)", "auto reader article clean automatic", ManageSection.Browsing),
    SettingEntry("Block cookie banners", "cookies consent banners scripts blocking", ManageSection.Security),
    SettingEntry("Open links in apps", "app links open in app share receive links", ManageSection.Browsing),
    SettingEntry("Shared sync format", "mac ios cross device versioned bookmarks spaces conflicts duplicates", ManageSection.Sync),
    SettingEntry("Clean up storage", "cache free space cleanup cookies thumbnails passwords kept", ManageSection.Privacy),
    SettingEntry("Recap notifications", "notify weekly annual achievement notifications", ManageSection.Recap),
    SettingEntry("Pinch to summarise", "pinch gesture summarise summary", ManageSection.Browsing),
    SettingEntry("Website font and size", "font family text size minimum website per site", ManageSection.SiteLook),
    SettingEntry("Website colours and dark pages", "background text colour dark webpage contrast reset", ManageSection.SiteLook),
    SettingEntry("Site settings", "per site blocking permissions camera microphone location trackers ads", ManageSection.SiteLook),
    SettingEntry("Hydrogen Weekly", "recap weekly week statistics wrapped", ManageSection.Recap),
    SettingEntry("Hydrogen Annual", "recap annual year wrapped awards personality", ManageSection.Recap),
    SettingEntry("My Achievements", "badges achievements collection", ManageSection.Recap),
    SettingEntry("Recap privacy and data", "turn off recaps delete recap data", ManageSection.Recap),
    SettingEntry("Dark mode for websites", "force dark websites night", ManageSection.SiteLook),
    SettingEntry("Default page zoom", "text size bigger smaller zoom", ManageSection.SiteLook),
    SettingEntry("Theme", "dark light mode colour night", ManageSection.Appearance),
    SettingEntry("Font", "typeface text style roboto", ManageSection.Appearance),
    SettingEntry("Accent colour", "color highlight", ManageSection.Appearance),
    SettingEntry("Background", "wallpaper picture gradient colour", ManageSection.Appearance),
    SettingEntry("Use my wallpaper colours", "dynamic material you", ManageSection.Appearance),
    SettingEntry("Translucent sidebar", "blur side panel", ManageSection.Appearance),
    SettingEntry("Tint with my Space's colour", "space colour", ManageSection.Appearance),
    SettingEntry("Tab layout", "vertical horizontal tabs sidebar", ManageSection.TabsDevices),
    SettingEntry("Tab hover preview", "preview thumbnail memory", ManageSection.TabsDevices),
    SettingEntry("App icon", "launcher icon logo variations seasonal christmas disco autumn sky orange green", ManageSection.Appearance),
    SettingEntry("Show recent pages on Home", "recents recent home page", ManageSection.Layout),
    SettingEntry("Show fun facts while loading", "did you know loading screen", ManageSection.Layout),
    SettingEntry("Full screen while scrolling", "immersive hide toolbar status bar", ManageSection.Layout),
    SettingEntry("Toolbar (five buttons)", "customize toolbar buttons order drag", ManageSection.Layout),
    SettingEntry("Toolbar buttons", "show hide home back forward", ManageSection.Layout),
    SettingEntry("Network speed in the toolbar", "wifi wi-fi speed internet mbps", ManageSection.Layout),
    SettingEntry("Passkeys", "passkey webauthn sign in", ManageSection.Passwords),
    SettingEntry("Hide distracting items", "element picker ads banners", ManageSection.Browsing),
    SettingEntry("Search bar position", "address bar top bottom move thumb", ManageSection.Layout),
    SettingEntry("Search bar style", "address bar compact slim page colour website colour", ManageSection.Layout),
    SettingEntry("Loading bar colour", "progress bar page loading wavy colour color", ManageSection.Layout),
    SettingEntry("Import from another browser", "switch migrate move chrome safari arc dia firefox edge brave bookmarks history passwords export", ManageSection.Import),
    SettingEntry("Do not sell or share my data", "global privacy control gpc opt out sell ccpa california privacy signal", ManageSection.Security),
    SettingEntry("Search engine", "google duckduckgo bing default search", ManageSection.Browsing),
    SettingEntry("Search suggestions", "autocomplete", ManageSection.Browsing),
    SettingEntry("Block Google AI Overviews", "ai overview google search summary gemini answer", ManageSection.Browsing),
    SettingEntry("Open well-known sites directly", "youtube gmail type site name", ManageSection.Browsing),
    SettingEntry("Preview links in a small window", "link preview long press", ManageSection.Browsing),
    SettingEntry("Open links from other apps in a small window", "little window external", ManageSection.Browsing),
    SettingEntry("Spelling help in text boxes", "spellcheck spell check language", ManageSection.Browsing),
    SettingEntry("Summarise with a gesture", "three finger tap two finger hold summary", ManageSection.Browsing),
    SettingEntry("Spaces", "workspaces home work", ManageSection.Spaces),
    SettingEntry("Profiles", "accounts cookies separate logins", ManageSection.Profiles),
    SettingEntry("Air Traffic Control", "rules open links route", ManageSection.Routing),
    SettingEntry("Extensions", "add-ons userscripts", ManageSection.Extensions),
    SettingEntry("Default apps", "password manager default browser", ManageSection.DefaultApps),
    SettingEntry("Protection level", "standard aggressive custom shield trackers", ManageSection.Security),
    SettingEntry("Secure connections (HTTPS)", "https upgrade", ManageSection.Security),
    SettingEntry("Hide my network address (WebRTC)", "webrtc ip leak", ManageSection.Security),
    SettingEntry("Block lists", "filters ads trackers", ManageSection.Security),
    SettingEntry("Sites with protection turned off", "exceptions allow list", ManageSection.Security),
    SettingEntry("Security Check", "audit review", ManageSection.Security),
    SettingEntry("Allow screenshots", "screen capture recording secure", ManageSection.Privacy),
    SettingEntry("Private browsing", "incognito private tab", ManageSection.Privacy),
    SettingEntry("Lock private tabs", "biometric fingerprint", ManageSection.Privacy),
    SettingEntry("Secure DNS", "private dns doh", ManageSection.Privacy),
    SettingEntry("Cookies", "clear cookies", ManageSection.Privacy),
    SettingEntry("How long permissions last", "camera microphone location expiry", ManageSection.Permissions),
    SettingEntry("Passwords", "import export saved logins", ManageSection.Passwords),
    SettingEntry("Bookmarks", "saved pages", ManageSection.Bookmarks),
    SettingEntry("Favourites", "favorites shortcuts home", ManageSection.Favourites),
    SettingEntry("History", "timeline visited pages clear", ManageSection.History),
    SettingEntry("Downloads", "files open pdf", ManageSection.Downloads),
    SettingEntry("Research notes", "clips board", ManageSection.Notes),
    SettingEntry("Reading list", "saved articles offline", ManageSection.Reading),
    SettingEntry("Archive unused tabs", "inactive old tabs", ManageSection.Archive),
    SettingEntry("Collections", "rss atom feed", ManageSection.Collections),
    SettingEntry("Library", "website changes notes articles", ManageSection.Library),
    SettingEntry("AI", "gemini assistant chat", ManageSection.Ai),
    SettingEntry("Daily Hydrogen reading style", "font size background colour paper news", ManageSection.DailyHydrogen),
    SettingEntry("Daily Hydrogen story order", "topics politics sport technology reorder interests reading habits", ManageSection.DailyHydrogen),
    SettingEntry("Daily Hydrogen pop-up", "daily business news popup morning newspaper", ManageSection.DailyHydrogen),
    SettingEntry("Daily Hydrogen newspaper", "turn off disable news paper home button", ManageSection.DailyHydrogen),
    SettingEntry("Custom currency", "exchange rate add currency code", ManageSection.DailyHydrogen),
    SettingEntry("Translate target language", "translation", ManageSection.Ai),
    SettingEntry("Agents", "outside ai apps muse claude duet gpt dots mcp port", ManageSection.Agents),
    SettingEntry("Agent Centre", "tasks memory integrations", ManageSection.AgentCentre),
    SettingEntry("Sync", "backup export import sync now devices tabs", ManageSection.Sync),
    SettingEntry("About", "version engine licences", ManageSection.About),
)

@Composable
internal fun SettingsSearchResults(query: String, onPick: (ManageSection) -> Unit) {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    val hits = INDEX.filter { e -> val hay = (e.title + " " + e.keywords + " " + e.section.label).lowercase(); words.all { it in hay } }
    if (hits.isEmpty()) {
        Text("No settings match \"$query\".", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(hits) { e ->
            Column(Modifier.fillMaxWidth().springClickable { onPick(e.section) }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(e.title, style = MaterialTheme.typography.bodyLarge)
                Text("${e.section.group} › ${e.section.label}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
