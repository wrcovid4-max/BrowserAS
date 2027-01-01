package com.thebrowser

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.KeyEvent
import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.thebrowser.core.ai.ModelGateway
import com.thebrowser.core.ai.SecretStore
import com.thebrowser.core.ai.Turn
import com.thebrowser.core.ai.UsageTracker
import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.ui.fixedSlots
import com.thebrowser.core.atc.AtcDecision
import com.thebrowser.core.engine.EngineListener
import com.thebrowser.core.engine.EngineSession
import com.thebrowser.core.engine.EngineSettings
import com.thebrowser.core.page.DistractionJs
import com.thebrowser.core.page.JsValue
import com.thebrowser.core.page.TabMemory
import com.thebrowser.core.page.TabMemoryJs
import com.thebrowser.core.model.*
import com.thebrowser.core.ext.MatchPattern
import com.thebrowser.core.features.HomeMenu
import android.os.Build
import org.json.JSONObject
import com.thebrowser.core.features.SharedFolder
import com.thebrowser.core.features.Shopping
import com.thebrowser.core.features.Order
import com.thebrowser.core.features.Watch
import android.os.SystemClock
import com.thebrowser.core.features.Telemetry
import com.thebrowser.core.features.AppLinks
import com.thebrowser.core.reader.Reader
import com.thebrowser.core.reader.ReaderArticle
import com.thebrowser.core.shield.*
import com.thebrowser.core.stats.PageShield
import com.thebrowser.core.stats.ProtectionStats
import com.thebrowser.core.vault.*
import android.webkit.URLUtil
import java.net.HttpURLConnection
import java.net.URL
import com.thebrowser.core.state.AppJson
import com.thebrowser.core.sync.Sync
import com.thebrowser.core.sync.SyncScope
import com.thebrowser.core.util.BookmarksIO
import com.thebrowser.core.util.BrowserImport
import com.thebrowser.core.util.BrowserImportResult
import com.thebrowser.core.util.CssColor
import com.thebrowser.core.util.Suggestions
import com.thebrowser.core.util.UrlResolver
import com.thebrowser.core.util.KnownSites
import com.thebrowser.core.features.FeatureSettings
import com.thebrowser.core.features.PrivacyRules
import com.thebrowser.core.features.SiteSearch
import com.thebrowser.core.features.TabSwitcher
import com.thebrowser.core.features.PlaybackSpeed
import com.thebrowser.core.features.SiteAppearanceCss
import com.thebrowser.core.recap.RecapEngine
import com.thebrowser.core.recap.Achievements
import com.thebrowser.core.recap.BadgeDef
import com.thebrowser.core.recap.RecapData
import com.thebrowser.core.recap.RecapRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.resume

/** Settings sections, in the order they are listed, grouped by what they are about. */
enum class ManageSection(val label: String, val group: String) {
    Appearance("Appearance", "Look & feel"), Layout("Toolbar & Home", "Look & feel"), AppIcon("App Icon", "Look & feel"), HomeMenu("Customise Home Menu", "Look & feel"), SiteLook("Website appearance", "Look & feel"),

    Browsing("Browsing", "Browsing"), TabsDevices("Tabs & input", "Browsing"), Spaces("Spaces", "Browsing"), Profiles("Profiles", "Browsing"), Routing("Air Traffic", "Browsing"),
    Extensions("Extensions", "Browsing"), DefaultApps("Default apps", "Browsing"),

    Security("Security", "Privacy & security"), Privacy("Privacy", "Privacy & security"), Permissions("Permissions", "Privacy & security"), Passwords("Passwords", "Privacy & security"),

    Bookmarks("Bookmarks", "Your content"), Favourites("Favourites", "Your content"), History("History", "Your content"), Downloads("Downloads", "Your content"),
    Notes("Notes", "Your content"), Reading("Reading list", "Your content"), Archive("Archive", "Your content"), Collections("Collections", "Your content"), Library("Library", "Your content"),
    Import("Import from another browser", "Your content"), Recap("Hydrogen Recap", "Your content"),

    Ai("AI", "AI & agents"), Agents("Agents", "AI & agents"), AgentCentre("Agent Centre", "AI & agents"),

    Sync("Sync", "Devices & app"), DailyHydrogen("Daily Hydrogen", "Devices & app"), About("About", "Devices & app"),
}

data class RoutePrompt(val url: String, val target: Space, val current: Space, val reuseTabId: String?)
data class PendingSend(val prompt: String, val items: List<Attachment>)
/** decide(mode): once | day | always | block | block_always */
class PermissionPrompt(val origin: String, val kinds: Set<String>, val isPrivate: Boolean, val decide: (mode: String) -> Unit)
class SavePrompt(val origin: String, val username: String, val password: String)
class DownloadWarning(val fileName: String, val url: String, val findings: List<String>, val proceed: () -> Unit)

class BrowserViewModel(private val app: Application) : AndroidViewModel(app) {
    private val c = (app as TheBrowserApp).container
    val engine get() = c.engine
    val secrets get() = c.secrets
    val gemini = GeminiController(viewModelScope, c.gemini, c.stateStore) { builtInModel() }
    val geminiClient get() = c.gemini
    val downloads = DownloadCenter(app, viewModelScope, c.stateStore, { pid, u -> c.engine.cookiesFor(pid, u) }, { state.value.settings.downloadTreeUri },
        onDone = { item -> if (!item.isPrivate && !state.value.settings.features.disableHistory) recapChange { RecapRecorder.download(it, now()) } })

    private val _state = MutableStateFlow(prune(c.stateStore.loadState()))
    val state: StateFlow<BrowserState> = _state

    // ---- ephemeral UI state ----
    var commandBarOpen by mutableStateOf(false)
    var geminiOpen by mutableStateOf(false)
    var geminiPrefill by mutableStateOf<String?>(null)
    var organize by mutableStateOf<OrganizeState?>(null)   // the "Organize tabs by topic" dialog
    var toolbarEditing by mutableStateOf(false)   // customizing the five toolbar buttons
    var toolbarHeld by mutableStateOf<String?>(null) // a command picked up from the menu, waiting for a slot
    var floating by mutableStateOf<String?>(null)      // page shown in the small floating window
    var docsTyping by mutableStateOf(false)            // Google Docs focus mode: toolbars are away while typing
    var sessionEpoch by androidx.compose.runtime.mutableIntStateOf(0)           // bumped to make every tab build a fresh web view
    var chromeHidden by mutableStateOf(false)          // full-screen-while-scrolling: toolbar/tabs/status bar are away
    var chromeToggledAt = 0L
    var imageMenu by mutableStateOf<String?>(null)     // a long-pressed picture, waiting for a choice
    var groupShare by mutableStateOf<String?>(null)    // id of a tab group being shared
    var groupImport by mutableStateOf<String?>(null)   // shared-group text waiting to be added
    var writing by mutableStateOf<WritingState?>(null) // writing help for a website text box
    var linkMenu by mutableStateOf<String?>(null)      // a long-pressed link, waiting for a choice
    var linkPreview by mutableStateOf<String?>(null)   // a link shown in the preview overlay
    var findOpen by mutableStateOf(false)
    var tabSwitcherOpen by mutableStateOf(false)
    var manage by mutableStateOf<ManageSection?>(null)
    var reader by mutableStateOf<ReaderArticle?>(null)
    var boostHost by mutableStateOf<String?>(null)
    var skillsOpen by mutableStateOf(false)
    var routePrompt by mutableStateOf<RoutePrompt?>(null)

    // ───────── Hide Distracting Items ─────────
    var hideMode by mutableStateOf(false)
    var hideSelected by mutableStateOf(false)
    var hideCount by mutableStateOf(0)
    private var hideTabId: String? = null
    private var hideJob: kotlinx.coroutines.Job? = null

    internal fun applyHidden(tabId: String, url: String) {
        val host = AirTrafficControl.hostOf(url) ?: return
        val list = state.value.hiddenElements[host]?.takeIf { it.isNotEmpty() } ?: return
        sessions[tabId]?.evaluate(DistractionJs.apply(list)) { }
    }

    fun startHideMode() {
        val tab = state.value.activeTab ?: return
        if (tab.url.isBlank()) { message = "Open a web page first."; return }
        val s = sessions[tab.id] ?: return
        findOpen = false
        s.evaluate(DistractionJs.START) { raw ->
            if (raw == null) { message = "Hide Distracting Items needs page scripts, which this engine can't run (Gecko mode)." }
            else {
                hideMode = true; hideTabId = tab.id; hideSelected = false; hideCount = 0
                hideJob?.cancel()
                hideJob = viewModelScope.launch {
                    while (hideMode) {
                        val id = hideTabId
                        if (id == null || state.value.activeTabId != id) { endHideMode(true); break }
                        sessions[id]?.evaluate(DistractionJs.STATE) { r -> DistractionJs.parseState(r)?.let { hideSelected = it.selected; hideCount = it.hiddenCount } }
                        delay(350)
                    }
                }
            }
        }
    }

    private fun hideSession() = hideTabId?.let { sessions[it] }
    private fun hideHost(): String? = hideTabId?.let { id -> tabOf(id)?.url?.let { AirTrafficControl.hostOf(it) } }

    fun hideLarger() { hideSession()?.evaluate(DistractionJs.LARGER) { } }

    fun hideSelectedItem() {
        val id = hideTabId ?: return
        val host = hideHost()
        hideSession()?.evaluate(DistractionJs.HIDE) { raw ->
            val sel = JsValue.string(raw)
            if (!sel.isNullOrBlank() && host != null) {
                // Private tabs hide the item for this visit only: remembering it would record that the site was visited.
                if (tabOf(id)?.isPrivate != true) update { st -> st.copy(hiddenElements = st.hiddenElements + (host to DistractionJs.safe((st.hiddenElements[host] ?: emptyList()) + sel).takeLast(200))) }
            }
        }
    }

    fun hideUndo() {
        val host = hideHost()
        hideSession()?.evaluate(DistractionJs.UNDO) { raw ->
            val sel = JsValue.string(raw)
            if (!sel.isNullOrBlank() && host != null) update { st -> st.copy(hiddenElements = st.hiddenElements + (host to ((st.hiddenElements[host] ?: emptyList()) - sel))) }
        }
    }

    fun endHideMode(stopPage: Boolean) {
        if (stopPage) hideSession()?.evaluate(DistractionJs.STOP) { }
        hideMode = false; hideSelected = false; hideCount = 0; hideTabId = null; hideJob?.cancel()
    }

    /** Brings back everything hidden on a site (Settings, or the page menu). */
    fun showHiddenItems(host: String) {
        update { st -> st.copy(hiddenElements = st.hiddenElements - host) }
        val tab = state.value.activeTab
        if (tab != null && AirTrafficControl.hostOf(tab.url) == host) sessions[tab.id]?.evaluate(DistractionJs.apply(emptyList())) { }
    }

    fun hiddenCountForActiveSite(): Int = state.value.activeTab?.url?.let { AirTrafficControl.hostOf(it) }?.let { state.value.hiddenElements[it]?.size } ?: 0

    // ───────── Tab hover preview + memory ─────────
    val hoverMemory = mutableStateMapOf<String, TabMemory>()
    val hoverLoaded = mutableStateMapOf<String, Boolean>()

    /** Refreshes the preview picture and the memory figure for a tab the pointer is resting on. */
    fun refreshHover(tabId: String) {
        val s = sessions[tabId]
        hoverLoaded[tabId] = s != null
        if (s == null) { hoverMemory.remove(tabId); return }
        s.snapshot(THUMB_W)?.let { thumbs[tabId] = it }
        s.evaluate(TabMemoryJs.SCRIPT) { raw -> TabMemoryJs.parse(raw)?.let { hoverMemory[tabId] = it } ?: hoverMemory.remove(tabId) }
    }

    fun setTabLayout(layout: String) {
        updateSettings { it.copy(tabLayout = layout) }
        if (layout == "horizontal") sidebarVisible = false
    }

    var pendingSend by mutableStateOf<PendingSend?>(null)
    var permissionPrompt by mutableStateOf<PermissionPrompt?>(null)
    var extensionToApprove by mutableStateOf<InstalledExtension?>(null)
    var message by mutableStateOf<String?>(null)
    var sidebarVisible by mutableStateOf(true)
    var standalone by mutableStateOf(false) // launched from a pinned "web app" shortcut
    var inPip by mutableStateOf(false)
    var siteInfoOpen by mutableStateOf(false)
    var pdfFile by mutableStateOf<java.io.File?>(null)
    private var pdfIsTemp = false
    /** The visible Activity, when there is one (set by MainActivity). Agents create web views with it so dialogs work. */
    var uiContext: Context? = null
    val agents by lazy { AgentController(this) }
    val hub by lazy { AgentHub(this) }
    val netSpeed by lazy { NetSpeedMonitor(this) }
    var savePrompt by mutableStateOf<SavePrompt?>(null)
    var downloadWarning by mutableStateOf<DownloadWarning?>(null)
    var fillChoices by mutableStateOf<List<Credential>>(emptyList())
    var privateLocked by mutableStateOf(false)
    var breachResult by mutableStateOf<String?>(null)
    var vaultError by mutableStateOf<String?>(null)
    var credentials by mutableStateOf<List<Credential>?>(null) // decrypted only while unlocked
    var stats by mutableStateOf(c.stateStore.loadStats())

    // ---- recaps: Hydrogen Weekly / Annual (real counters from real events; private tabs never reach this) ----
    var recap by mutableStateOf(c.stateStore.loadRecap())
        private set
    /** Badges unlocked since the last time the person saw them; the achievements screen clears it. */
    var recapFresh by mutableStateOf<List<BadgeDef>>(emptyList())
    private var recapSaveJob: Job? = null
    private var lastBadgeCheck = 0L

    private fun recapChange(f: (RecapData) -> RecapData) {
        var next = f(recap)
        if (next === recap) return
        val t = now()
        if (t - lastBadgeCheck > 30_000) {       // badge conditions scan all days; once every 30 s is plenty
            lastBadgeCheck = t
            val (withBadges, fresh) = Achievements.unlockNew(next, t, java.time.LocalDate.now())
            next = withBadges
            if (fresh.isNotEmpty()) {
                recapFresh = recapFresh + fresh; message = "Achievement unlocked: ${fresh.first().name}"
                if (state.value.settings.features.recapNotifyAchievements && RecapNotifier.allowed(app.applicationContext)) RecapNotifier.post(app.applicationContext, 9003, "A new chapter unlocked: ${fresh.first().name}.", "achievements")
            }
        }
        recap = next
        recapSaveJob?.cancel()
        recapSaveJob = viewModelScope.launch { delay(3000); val snap = recap; withContext(Dispatchers.IO) { c.stateStore.saveRecap(snap) } }
    }
    fun recapSetEnabled(on: Boolean) = recapChange { it.copy(enabled = on) }
    fun recapClear() { recap = RecapRecorder.clearAll(recap); recapFresh = emptyList(); viewModelScope.launch(Dispatchers.IO) { c.stateStore.saveRecap(recap) } }
    fun recapCloseIdle() = recapChange { RecapRecorder.closeIdle(it, now()) }
    fun recapMarkWeeklyOpened(weekKey: String, year: Int) = recapChange { RecapRecorder.markWeeklyOpened(it, weekKey, year) }
    fun recapMarkAnnualOpened(year: Int) { lastBadgeCheck = 0; recapChange { RecapRecorder.markAnnualOpened(it, year) } }
    fun recapHideAnnualCard(year: Int) = recapChange { it.copy(annualHidden = year) }
    fun recapMarkAnnounced(weekKey: String) = recapChange { it.copy(weeklyAnnounced = weekKey) }

    private fun recapVisit(tabId: String, url: String) {
        val s = state.value
        val tab = s.tabs.firstOrNull { it.id == tabId } ?: return
        if (!url.startsWith("http")) return
        val host = AirTrafficControl.hostOf(url) ?: return
        if (!PrivacyRules.mayRecordHistory(s.settings.features, tab.isPrivate, host, url)) return
        val open = s.tabs.count { !it.isPrivate }
        recapChange { RecapRecorder.visit(it, host, open, now()) }
    }
    private fun isSearchInput(input: String): Boolean {
        val t = input.trim(); val l = t.lowercase()
        if (t.isEmpty() || l.startsWith("http://") || l.startsWith("https://") || l.startsWith("about:") || l.startsWith("data:")) return false
        return t.contains(' ') || !(t.contains('.') || l.startsWith("localhost"))
    }
    var shortcutsOpen by mutableStateOf(false)

    // ---- Mini Player: controls for the media on the current page (polls only while the page has media and the setting is on) ----
    var media by mutableStateOf<com.thebrowser.core.features.MediaInfo?>(null)
        private set
    private var mediaJob: Job? = null
    private var mediaDismissed: String? = null   // tab + address whose player the person closed
    private var mediaDismissedPlaying = false
    private fun mediaKey() = state.value.let { "${it.activeTabId} ${it.activeTab?.url}" }
    /** Closes the player without touching the sound. It returns on another page, or when paused media starts again. */
    fun dismissMedia() {
        mediaDismissed = mediaKey()
        mediaDismissedPlaying = media?.playing == true
        media = null
    }
    fun startMediaWatch() {
        if (mediaJob?.isActive == true) return
        mediaJob = viewModelScope.launch {
            while (true) {
                delay(1500)
                val s = state.value
                val sess = s.activeTabId?.let { sessions[it] }
                if (!s.settings.features.miniPlayer || sess == null || s.activeTab?.url.isNullOrBlank() || manage != null) { media = null; continue }
                sess.evaluate(com.thebrowser.core.features.MiniPlayer.POLL_JS) { raw ->
                    val found = com.thebrowser.core.features.MiniPlayer.parse(raw)
                    if (mediaDismissed == mediaKey()) {
                        if (found?.playing != true) mediaDismissedPlaying = false
                        else if (!mediaDismissedPlaying) mediaDismissed = null // started again: bring the player back
                    }
                    media = if (mediaDismissed == mediaKey()) null else found
                }
            }
        }
    }
    /** Switches the player off for every website; Settings has the switch to bring it back. */
    fun turnOffMiniPlayer() {
        updateFeatures { it.copy(miniPlayer = false) }
        media = null
        message = "Player off. Turn it back on in Settings: search \"Mini Player\"."
    }
    fun mediaToggle() { activeSession()?.evaluate(com.thebrowser.core.features.MiniPlayer.TOGGLE_JS) { }; media = media?.copy(playing = !media!!.playing) }
    fun mediaSeek(seconds: Int) { activeSession()?.evaluate(com.thebrowser.core.features.MiniPlayer.seekJs(seconds)) { } }
    /** "weekly" | "annual" | "achievements": asks Settings → Recaps to open that screen as soon as it is shown. */
    var recapJump by mutableStateOf<String?>(null)

    // ---- website appearance (fonts, colours, dark pages) and playback speed, applied after every page load ----
    private val appearanceApplied = HashSet<String>()
    internal fun applySiteAppearance(tabId: String, url: String) {
        val host = AirTrafficControl.hostOf(url) ?: return
        val f = state.value.settings.features
        val css = SiteAppearanceCss.css(SiteAppearanceCss.forHost(f, host))
        if (css.isNotEmpty() || tabId in appearanceApplied) {
            sessions[tabId]?.evaluate(SiteAppearanceCss.installJs(css)) { }
            if (css.isEmpty()) appearanceApplied.remove(tabId) else appearanceApplied.add(tabId)
        }
        if (f.playbackSpeed != 1f) sessions[tabId]?.evaluate(PlaybackSpeed.js(f.playbackSpeed)) { }
    }
    /** Call after changing appearance settings: every open tab picks the change up without reloading. */
    fun reapplySiteAppearance() = state.value.tabs.forEach { applySiteAppearance(it.id, it.url) }
    fun cyclePlaybackSpeed() {
        val next = PlaybackSpeed.next(state.value.settings.features.playbackSpeed)
        updateFeatures { it.copy(playbackSpeed = next) }
        activeSession()?.evaluate(PlaybackSpeed.js(next)) { }
        message = "Playback speed ${PlaybackSpeed.label(next)}"
    }

    // ---- recap notifications (all opt-in; shown when Hydrogen is next opened, see RecapNotifier) ----
    /** Same check the daily alarm runs; also done when the app opens so nothing waits for 9 AM. */
    fun recapNotifyCheck() { viewModelScope.launch(Dispatchers.IO) { runCatching { RecapNotifier.checkNow(app.applicationContext); RecapNotifier.schedule(app.applicationContext) } } }

    fun updateFeatures(f: (FeatureSettings) -> FeatureSettings) = updateSettings { it.copy(features = f(it.features)) }

    // ---- reload without blocking (long-press Reload): the site's protection is off for this one load, then restored ----
    private val unblockedReloads = HashMap<String, String>() // tabId → host
    fun reloadWithoutBlocking() {
        val tab = state.value.activeTab ?: return
        val host = AirTrafficControl.hostOf(tab.url)?.lowercase() ?: run { reload(); return }
        if (!siteShieldOn(host)) { reload(); return }
        updateShield { sh -> sh.copy(siteOff = sh.siteOff + host) }
        unblockedReloads[tab.id] = host
        message = "Reloading $host without blocking, once."
        activeSession()?.reload()
        viewModelScope.launch { delay(60_000); finishUnblockedReload(tab.id) }   // safety net if the page never finishes
    }
    private fun finishUnblockedReload(tabId: String) {
        val host = unblockedReloads.remove(tabId) ?: return
        updateShield { sh -> sh.copy(siteOff = sh.siteOff - host) }
    }

    // ---- tab switcher helpers ----
    fun duplicateTab(id: String): String? {
        val t = tabOf(id) ?: return null
        if (t.isPrivate && !engine.supportsIsolatedProfiles) return null
        val copy = TabSwitcher.duplicate(t, newId(), now())
        update { s ->
            val i = s.tabs.indexOfFirst { it.id == id }
            s.copy(tabs = s.tabs.toMutableList().also { it.add(i + 1, copy) }, activeTabId = copy.id, activeSpaceId = copy.spaceId)
        }
        return copy.id
    }
    fun closeTabs(ids: Set<String>) = ids.forEach { closeTab(it) }
    fun pinTabs(ids: Set<String>, pinned: Boolean) = update { s -> s.copy(tabs = s.tabs.map { if (it.id in ids) it.copy(pinned = pinned) else it }) }
    val pageShield = mutableStateMapOf<String, PageShield>()
    val securityBlocks = mutableStateMapOf<String, SecurityBlock>()
    /** Hook set by MainActivity: shows the system biometric / device-credential prompt. */
    var authenticate: ((title: String, subtitle: String, result: (Boolean) -> Unit) -> Unit)? = null
    var customView by mutableStateOf<View?>(null)
    private var customViewHidden: (() -> Unit)? = null
    var suggestions by mutableStateOf<List<String>>(emptyList())
    val progress = mutableStateMapOf<String, Int>()
    /** The colour each open page reports (theme-color or its background). Used only when the search bar is set to take the page's colour. */
    val pageColors = mutableStateMapOf<String, Int>()
    /** True while the full-screen loading cover is on screen (the circle loading style draws there instead of the top bar). */
    var loadingCoverVisible by mutableStateOf(false)
    val canBack = mutableStateMapOf<String, Boolean>()
    val canForward = mutableStateMapOf<String, Boolean>()
    val thumbs = mutableStateMapOf<String, Bitmap>()
    private var sessionConsent = false

    // Activity-owned hooks (result launchers live in MainActivity)
    var fileChooserLauncher: ((Intent, (Int, Intent?) -> Unit) -> Unit)? = null
    var runtimePermissionLauncher: ((Array<String>, (Boolean) -> Unit) -> Unit)? = null

    // ---- private browsing: throw-away engine Profile, deleted when the last private tab closes ----
    private fun newPrivateId() = "private_" + UUID.randomUUID().toString().replace("-", "_")
    private var privateProfileId = newPrivateId()

    // ---- shields (filters, per-page counters, stats) ----
    val filterEngine = FilterEngine()
    val filterManager = FilterListManager(c.stateStore, filterEngine)
    private val shieldSeed = UUID.randomUUID().toString() // per app run: fingerprint noise differs between runs
    private val privatePerms = mutableMapOf<String, String>() // "origin|kind" → allow|block, private tabs only, never saved
    val vault get() = c.vault
    private var vaultTimer: Job? = null
    private var statsJob: Job? = null

    internal val sessions = LinkedHashMap<String, EngineSession>(16, 0.75f, true)

    init {
        startMediaWatch()
        engine.purgePrivateProfiles() // leftovers from a crash
        publishShortcuts()
        maintainPermissions()
        agents.applySettings()
        netSpeed.apply()
        viewModelScope.launch(Dispatchers.IO) { filterManager.rebuild(_state.value.settings.shield.lists) }
        autoUpdateLists()
        archiveStaleTabs()
        ShoppingStore.load(app); PriceWatcher.schedule(app); checkPrices(force = false)
        if (!state.value.settings.features.shoppingMenuAdded) updateFeatures { f ->
            f.copy(shoppingMenuAdded = true, homeMenuIncluded = f.homeMenuIncluded?.let { HomeMenu.add(HomeMenu.add(it, "watch_price_stock"), "track_your_order") })
        }
        if (!state.value.settings.features.recapMenuAdded) updateFeatures { f ->
            f.copy(recapMenuAdded = true, homeMenuIncluded = f.homeMenuIncluded?.let { HomeMenu.add(it, "hydrogen_recap") })
        }
        if (!state.value.settings.googleDefaultApplied) updateSettings { it.copy(searchEngine = "google", googleDefaultApplied = true) }
        viewModelScope.launch { while (true) { if (state.value.feeds.isNotEmpty()) refreshAllFeedsNow(); delay(30 * 60_000L) } }
    }

    // ---- Customizable toolbar (five slots) ----
    fun startToolbarEdit(held: String?) { toolbarEditing = true; toolbarHeld = held; if (held != null) message = "Now tap the toolbar button it should replace." }
    fun endToolbarEdit() { toolbarEditing = false; toolbarHeld = null }
    fun resetToolbar() = updateSettings { it.copy(toolbarSlots = listOf("sidebar", "home", "tabs", "bookmark", "more")) }

    fun onSlotTapped(index: Int) {
        val id = toolbarHeld ?: return
        val cur = state.value.settings.toolbarSlots.fixedSlots()
        val target = cur[index]
        if (id == target) { toolbarHeld = null; return }
        if (target == "more" && id != "more") { message = "The menu button has to stay in the toolbar. Replace another button, or move the menu button."; return }
        val next = cur.toMutableList()
        val existing = next.indexOf(id)
        if (existing >= 0) next[existing] = target // already in the toolbar: swap places
        next[index] = id
        updateSettings { it.copy(toolbarSlots = next) }
        toolbarHeld = null
    }

    fun moveSlot(from: Int, to: Int) {
        val cur = state.value.settings.toolbarSlots.fixedSlots().toMutableList()
        if (from !in 0..4 || to !in 0..4) return
        val x = cur[from]; cur[from] = cur[to]; cur[to] = x
        updateSettings { it.copy(toolbarSlots = cur) }
    }

    // ---- Organize tabs by topic (like Dia / Safari): propose groups, you review, then apply ----
    data class TopicProposal(val name: String, val tabIds: List<String>)
    data class OrganizeState(val candidates: List<Tab>, val proposals: List<TopicProposal>? = null, val busy: Boolean = false, val error: String? = null)

    fun organizeTabs() {
        val s = state.value
        val c = s.tabs.filter { it.spaceId == s.activeSpaceId && !it.isPrivate && !it.hidden && it.groupId == null && it.url.startsWith("http") }
        if (c.size < 3) { message = "Open at least 3 tabs that aren't in a group to organize them."; return }
        organize = OrganizeState(c)
    }

    fun organizeOnDevice() {
        val o = organize ?: return
        organize = o.copy(proposals = TabTopics.byRules(o.candidates).map { TopicProposal(it.first, it.second) }, error = null)
    }

    fun organizeWithAi() {
        val o = organize ?: return
        organize = o.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                val list = o.candidates.take(60)
                val body = list.mapIndexed { i, t -> "${i + 1} | ${t.displayTitle.take(80)} | ${AirTrafficControl.hostOf(t.url).orEmpty()}" }.joinToString("\n")
                val sys = "You group browser tabs by topic, like Safari or Dia. Reply with ONLY JSON: {\"groups\":[{\"name\":\"Travel\",\"tabs\":[1,4]}]}. Use short topic names (1-2 words). Only make a group when at least 2 tabs belong together. A tab can be in one group only. Leave tabs that fit nowhere out."
                val r = gateway.complete(null, sys, listOf(com.thebrowser.core.ai.Turn.User("Tabs (number | title | site):\n$body")), emptyList())
                val json = r.text.substringAfter("{", "").let { "{" + it }.substringBeforeLast("}") + "}"
                val arr = org.json.JSONObject(json).getJSONArray("groups")
                val proposals = (0 until arr.length()).mapNotNull { i ->
                    val g = arr.getJSONObject(i); val nums = g.getJSONArray("tabs")
                    val ids = (0 until nums.length()).mapNotNull { j -> list.getOrNull(nums.getInt(j) - 1)?.id }.distinct()
                    if (ids.size >= 2) TopicProposal(g.getString("name").trim().take(24), ids) else null
                }
                organize = organize?.copy(proposals = proposals, busy = false)
            } catch (e: Exception) {
                organize = organize?.copy(busy = false, error = "The AI couldn't organize them (${e.message ?: "unknown error"}). You can organize on this phone instead.")
            }
        }
    }

    fun applyTopics(proposals: List<TopicProposal>) {
        val colors = listOf(0xFF4285F4, 0xFF34A853, 0xFFFBBC05, 0xFFEA4335, 0xFF9C27B0, 0xFF00ACC1, 0xFFFF7043, 0xFF7CB342)
        val space = state.value.activeSpaceId
        val made = proposals.filter { it.tabIds.size >= 2 }.mapIndexed { i, p -> TabGroup(newId(), space, p.name, colors[i % colors.size]) to p }
        if (made.isEmpty()) { organize = null; return }
        update { s ->
            val ids = made.flatMap { (g, p) -> p.tabIds.map { it to g.id } }.toMap()
            s.copy(groups = s.groups + made.map { it.first }, tabs = s.tabs.map { t -> ids[t.id]?.let { t.copy(groupId = it) } ?: t })
        }
        message = "Made ${made.size} group(s)."
        organize = null
    }

    // ---- Google Docs focus mode ----
    private fun applyDocsFocus(tabId: String, url: String) {
        docsTyping = false
        if (!state.value.settings.docsFocusMode) return
        val u = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return
        if (u.host != "docs.google.com" || u.path?.startsWith("/document") != true) return
        sessions[tabId]?.evaluate(DOCS_FOCUS_JS) { }
    }

    // ---- Spelling help in website text boxes ----
    private fun applySpell(tabId: String) {
        val st = state.value.settings
        if (st.spellMode == "default") return
        val on = st.spellMode == "on"
        val lang = org.json.JSONObject.quote(st.spellLang.trim())
        sessions[tabId]?.evaluate("(function(on,lang){var first=!window.__tbSpell;window.__tbSpell=[on,lang];function ap(e){try{if(e&&(e.tagName==='TEXTAREA'||e.tagName==='INPUT'||e.isContentEditable)){e.spellcheck=window.__tbSpell[0];if(window.__tbSpell[1])e.lang=window.__tbSpell[1];}}catch(_){}}document.querySelectorAll('textarea,input,[contenteditable]').forEach(ap);if(first)document.addEventListener('focusin',function(ev){ap(ev.target)},true);})($on,$lang)") { }
    }

    // ---- Send this page to another device (through Android's share sheet: Nearby Share, Messages, your other apps) ----
    fun sendPageToDevice() {
        val t = state.value.activeTab ?: return
        if (t.url.isBlank()) { message = "Open a page first."; return }
        app.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url).putExtra(Intent.EXTRA_SUBJECT, t.displayTitle), "Send to another device").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---- Sync now: one tap against a file in a folder you already sync (Drive, Dropbox, Syncthing...) ----
    fun syncNow(scope: SyncScope, pass: String): String {
        val u = state.value.settings.syncFileUri?.let { android.net.Uri.parse(it) } ?: return "Choose a sync file first."
        return runCatching {
            val cr = app.contentResolver
            val existing = cr.openInputStream(u)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val status = if (existing.isNotBlank()) importSync(existing, pass) else "New file."
            if (status.startsWith("This file is locked") || status.startsWith("Couldn't read")) return status
            cr.openOutputStream(u, "wt")?.use { it.write(exportSync(scope, pass).toByteArray()) } ?: return "Couldn't write to the sync file."
            "Synced. $status"
        }.getOrElse { "Sync failed: ${it.message}" }
    }

    // ---- shared sync format (Android side of the Android / iOS / macOS document; no server involved) ----
    fun sharedSyncNow(): String {
        val f = state.value.settings.features
        val u = f.sharedSyncUri?.let { android.net.Uri.parse(it) } ?: return "Choose a shared sync file first."
        return runCatching {
            val cr = app.contentResolver
            val existing = cr.openInputStream(u)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val (mine, ledger) = com.thebrowser.core.features.SharedSync.export(state.value, f, c.stateStore.loadSyncLedger(), c.stateStore.deviceId(), now())
            var note = "No other device has written to this file yet."
            var out = mine
            if (existing.isNotBlank()) {
                val remote = com.thebrowser.core.features.SharedSync.parse(existing)
                val r = com.thebrowser.core.features.SharedSync.merge(mine, remote)
                out = r.doc
                update { com.thebrowser.core.features.SharedSync.apply(it, r.doc, f) }
                note = "${r.conflicts.size} conflict${if (r.conflicts.size == 1) "" else "s"} resolved (newest change wins), ${r.duplicatesRemoved} duplicate${if (r.duplicatesRemoved == 1) "" else "s"} prevented."
            }
            cr.openOutputStream(u, "wt")?.use { it.write(com.thebrowser.core.features.SharedSync.toJson(out).toByteArray()) } ?: return "Couldn't write to the sync file."
            c.stateStore.saveSyncLedger(ledger)
            "Synced. $note"
        }.getOrElse { if (it is com.thebrowser.core.features.SharedSync.Incompatible) it.message ?: "Incompatible sync file." else "Sync failed: ${it.message}" }
    }

    // ---- storage cleanup: never touches saved passwords, passkeys or logins ----
    fun cleanupStorage(items: Collection<com.thebrowser.core.features.ImportTools.Storage>): String {
        val safe = com.thebrowser.core.features.ImportTools.sanitise(items)
        safe.forEach {
            when (it) {
                com.thebrowser.core.features.ImportTools.Storage.WebCache -> runCatching { android.webkit.WebView(app).apply { clearCache(true); destroy() } }
                com.thebrowser.core.features.ImportTools.Storage.Thumbnails -> thumbs.clear()
                com.thebrowser.core.features.ImportTools.Storage.DownloadsList -> { downloads.items.removeAll { d -> d.status in listOf("done", "failed", "cancelled") }; c.stateStore.saveDownloads(downloads.items.toList()) }
                com.thebrowser.core.features.ImportTools.Storage.RecapData -> recapClear()
                com.thebrowser.core.features.ImportTools.Storage.Cookies -> state.value.profiles.forEach { p -> runCatching { c.engine.clearCookies(p.id) } }
                else -> Unit
            }
        }
        return "Cleaned ${safe.size} item${if (safe.size == 1) "" else "s"}. Saved passwords and logins were not touched."
    }

    // ---- Shared tab groups: a copy you send; whoever opens it gets their own copy ----
    fun shareGroup(groupId: String, canEdit: Boolean, pass: String) {
        val s = state.value; val g = s.groups.firstOrNull { it.id == groupId } ?: return
        val tabs = s.tabs.filter { it.groupId == groupId && !it.isPrivate && it.url.startsWith("http") }
        val arr = org.json.JSONArray().also { a -> tabs.forEach { a.put(org.json.JSONObject().put("t", it.displayTitle).put("u", it.url)) } }
        val json = org.json.JSONObject().put("hydrogenGroup", 1).put("name", g.name).put("canEdit", canEdit).put("tabs", arr).toString()
        val body = if (pass.isNotBlank()) Sync.encrypt(json, pass) else json
        app.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Tab group: ${g.name}").putExtra(Intent.EXTRA_TEXT, "HYDROGEN-GROUP:" + body), "Share tab group").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun importGroup(text: String, pass: String): String = runCatching {
        var b = text.trim().removePrefix("HYDROGEN-GROUP:")
        if (Sync.isEncrypted(b)) { if (pass.isBlank()) return "This group is locked. Enter its password."; b = Sync.decrypt(b, pass) }
        val o = org.json.JSONObject(b)
        if (o.optInt("hydrogenGroup") != 1) return "That isn't a shared tab group."
        val arr = o.getJSONArray("tabs"); val space = state.value.activeSpaceId; val gid = newId()
        val name = o.optString("name", "Shared group") + if (o.optBoolean("canEdit", true)) "" else " (view only)"
        val tabs = (0 until arr.length()).map { i -> val t = arr.getJSONObject(i); Tab(newId(), space, t.getString("u"), t.optString("t"), groupId = gid, lastActive = now()) }.filter { it.url.startsWith("http") }
        update { it.copy(groups = it.groups + TabGroup(gid, space, name, 0xFF4285F4), tabs = it.tabs + tabs) }
        "Added \"$name\" with ${tabs.size} tab(s)."
    }.getOrElse { "Couldn't read that shared group." }

    // ---- Collections that refresh themselves from RSS / Atom feeds ----
    fun addFeed(name: String, url: String) {
        val u = url.trim()
        if (!u.startsWith("http")) { message = "Enter the feed address, starting with https://"; return }
        val f = FeedCollection(newId(), name.trim().ifBlank { AirTrafficControl.hostOf(u) ?: u }, u)
        update { it.copy(feeds = it.feeds + f) }
        viewModelScope.launch { refreshFeed(f.id) }
    }
    fun removeFeed(id: String) = update { it.copy(feeds = it.feeds.filter { f -> f.id != id }) }
    fun markFeedRead(id: String) = update { s -> s.copy(feeds = s.feeds.map { f -> if (f.id == id) f.copy(items = f.items.map { it.copy(isNew = false) }) else f }) }
    fun refreshAllFeeds() { viewModelScope.launch { refreshAllFeedsNow() } }
    private suspend fun refreshAllFeedsNow() { state.value.feeds.forEach { refreshFeed(it.id) } }
    suspend fun refreshFeed(id: String) {
        val f = state.value.feeds.firstOrNull { it.id == id } ?: return
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val c = java.net.URL(f.url).openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 15_000; c.readTimeout = 15_000; c.setRequestProperty("User-Agent", "Hydrogen feed reader")
                c.inputStream.use { com.thebrowser.core.feeds.FeedParser.parse(it) }
            }
        }
        update { s -> s.copy(feeds = s.feeds.map { cur ->
            if (cur.id != id) cur else result.fold(
                { fresh ->
                    val old = cur.items.associateBy { it.id }
                    val merged = (fresh.map { old[it.id] ?: it.copy(isNew = cur.lastChecked > 0) } + cur.items.filter { o -> fresh.none { it.id == o.id } }).take(100)
                    cur.copy(items = merged, lastChecked = now(), error = if (fresh.isEmpty()) "No items found. Is this an RSS or Atom feed?" else null)
                },
                { e -> cur.copy(lastChecked = now(), error = "Couldn't update: ${e.message}") },
            )
        }) }
    }

    // ---- Writing help for website text boxes: you review the result before anything is inserted; nothing is ever submitted ----
    data class WritingState(val original: String, val result: String = "", val busy: Boolean = false, val error: String? = null, val tabId: String = "")

    fun openWriting() {
        val t = state.value.activeTab ?: return
        if (t.isPrivate) { message = "Writing help isn't available in private tabs."; return }
        viewModelScope.launch { writing = WritingState(evalString(t.id, WRITE_FIELD_JS).orEmpty(), tabId = t.id) }
    }
    fun generateWriting(instruction: String, original: String) {
        val w = writing ?: return
        writing = w.copy(original = original, busy = true, error = null)
        viewModelScope.launch {
            try {
                val sys = "You help the user write text for a website text box. Reply with ONLY the text to put in the box: no quotes, no explanations, no preamble."
                val prompt = (if (original.isBlank()) "Write this: " else "Text:\n$original\n\nTask: ") + instruction
                val r = gateway.complete(null, sys, listOf(com.thebrowser.core.ai.Turn.User(prompt)), emptyList())
                writing = writing?.copy(result = r.text.trim(), busy = false)
            } catch (e: Exception) { writing = writing?.copy(busy = false, error = e.message ?: "The AI could not answer.") }
        }
    }
    fun insertWriting(text: String) {
        val w = writing ?: return
        writing = null
        sessions[w.tabId]?.evaluate("(function(t){var e=document.activeElement;if(!e||e.type==='password')return 'no';if(e.value!==undefined){var s=e.selectionStart,n=e.selectionEnd;if(s!=null&&n!=null&&s!==n){e.setRangeText(t,s,n,'end');}else{e.value=t;}e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));return 'ok';}else if(e.isContentEditable){document.execCommand('insertText',false,t);return 'ok';}return 'no';})(${org.json.JSONObject.quote(text)})") { r ->
            message = if (Reader.pageText(r) == "ok") "Inserted. Read it through before you send." else "Couldn't find the text box. Tap inside it first, then try again."
        }
    }

    /** Moves tabs that have not been used for the chosen number of days into the Archive (never pinned, favourite, private or the open tab). */
    fun archiveStaleTabs() {
        val days = state.value.settings.autoArchiveDays
        if (days <= 0) return
        val cutoff = now() - days * 86_400_000L
        val stale = state.value.tabs.filter { t -> !t.isPrivate && !t.pinned && !t.favourite && t.url.isNotBlank() && t.id != state.value.activeTabId && t.lastActive in 1 until cutoff }
        if (stale.isEmpty()) return
        stale.forEach { dropSession(it.id) }
        val ids = stale.map { it.id }.toSet()
        update { s -> s.copy(tabs = s.tabs.filter { it.id !in ids }, archived = (stale.map { ClosedTab(it, now()) } + s.archived).take(500)) }
        message = "${stale.size} unused tab(s) moved to the Archive."
    }

    fun restoreArchived(tabId: String) {
        val c = state.value.archived.firstOrNull { it.tab.id == tabId } ?: return
        val spaceOk = state.value.spaces.any { it.id == c.tab.spaceId }
        val tab = c.tab.copy(spaceId = if (spaceOk) c.tab.spaceId else state.value.activeSpaceId, lastActive = now())
        update { it.copy(archived = it.archived.filter { a -> a.tab.id != tabId }, tabs = it.tabs + tab, activeTabId = tab.id, activeSpaceId = tab.spaceId) }
    }

    fun deleteArchived(tabId: String) = update { it.copy(archived = it.archived.filter { a -> a.tab.id != tabId }) }

    private fun profileOf(tab: Tab) = if (tab.isPrivate) privateProfileId else state.value.profileIdOfSpace(tab.spaceId)

    // ---- persistence ----
    private var saveJob: Job? = null
    internal fun update(block: (BrowserState) -> BrowserState) {
        _state.update(block)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            val snapshot = _state.value
            withContext(Dispatchers.IO) { c.stateStore.saveState(snapshot) }
            publishShortcuts()
        }
    }

    private fun publishShortcuts() = (app as TheBrowserApp).publishSpaceShortcuts(_state.value.spaces)

    private fun now() = System.currentTimeMillis()
    private fun newId() = UUID.randomUUID().toString()

    private fun prune(s: BrowserState): BrowserState {
        val cutoff = System.currentTimeMillis() - s.settings.temporaryTabHours * 3_600_000L
        val stale = s.tabs.filter { it.temporary && !it.pinned && it.lastActive < cutoff && it.id != s.activeTabId }
        if (stale.isEmpty()) return s
        return s.copy(tabs = s.tabs - stale.toSet(), closed = (stale.map { ClosedTab(it, System.currentTimeMillis()) } + s.closed).take(25))
    }

    // ---- engine sessions (live WebViews, LRU-capped for memory) ----
    private fun isActive(p: SitePermission) = p.expiresAt == 0L || p.expiresAt > System.currentTimeMillis()

    fun shieldConfigFor(tab: Tab?): ShieldConfig {
        val st = state.value; val sh = st.settings.shield
        val priv = tab?.isPrivate == true
        var t = sh.effective()
        // Private tabs always get at least the core protections.
        if (priv) t = t.copy(trackers = true, ads = true, social = true, thirdPartyCookies = true, fpCanvas = true, fpWebgl = true, fpAudio = true, stripParams = true, bounce = true, cname = true)
        val pid = tab?.let(::profileOf) ?: DEFAULT_PROFILE_ID
        val rules = if (priv) emptyList() else st.permissions.filter { it.profileId == pid && isActive(it) }
        fun hosts(kind: String, mode: String) = rules.filter { it.kind == kind && it.mode == mode }.mapNotNull { AirTrafficControl.hostOf(it.origin) }.toSet()
        // Per-site blocking overrides (Settings → Website appearance & site settings) are folded into this tab's config, for the page it is on now.
        val f = st.settings.features
        val host = tab?.url?.let { AirTrafficControl.hostOf(it) }?.lowercase()
        if (f.blockCookieBanners) t = t.copy(consent = true)
        var jsBlocked = hosts("javascript", "block"); var popupAllowed = hosts("popups", "allow")
        if (host != null && !priv) {
            val c = com.thebrowser.core.features.SiteBlocking.controlsFor(f, host)
            if (c != null) {
                val e = com.thebrowser.core.features.SiteBlocking.effective(
                    com.thebrowser.core.features.EffectiveBlocking(t.trackers, t.ads, t.consent, popups = true, scripts = false, thirdPartyCookies = t.thirdPartyCookies, off = false), c)
                t = t.copy(trackers = e.trackers, ads = e.ads, consent = e.cookieBanners, thirdPartyCookies = e.thirdPartyCookies)
                if (e.scripts) jsBlocked = jsBlocked + host
                if (!e.popups) popupAllowed = popupAllowed + host
            }
        }
        return ShieldConfig(
            enabled = sh.enabled, toggles = t, httpsMode = sh.httpsMode, webRtc = sh.webRtc, gpc = sh.gpc, dnt = sh.dnt,
            siteOff = sh.siteOff.map { it.lowercase() }.toSet(), filters = filterEngine, seed = shieldSeed + if (priv) privateProfileId else "",
            isPrivate = priv, jsBlockedHosts = jsBlocked, thirdPartyCookiesAllowedHosts = hosts("third_party_cookies", "allow"),
            popupAllowedHosts = popupAllowed, captureCredentials = st.settings.passwordManager && !priv,
        )
    }

    /** Pushes current settings to live pages. Request blocking changes at once; page-start scripts apply on the next load. */
    fun refreshShield() {
        sessions.forEach { (id, sess) -> sess.updateShield(shieldConfigFor(state.value.tabs.firstOrNull { it.id == id })) }
    }

    fun sessionFor(context: Context, tab: Tab): EngineSession {
        sessions[tab.id]?.let { return it }
        val s = state.value
        val scripts = if (tab.isPrivate) emptyList() else c.extensions.scripts(s.extensions) // extensions never run in private tabs
        val session = engine.createSession(context, profileOf(tab), EngineSettings(shieldConfigFor(tab), s.settings.blockPopups, scripts, s.settings.passkeys, s.settings.forceDarkWeb, s.settings.defaultZoom), listenerFor(tab.id))
        sessions[tab.id] = session
        if (tab.url.isNotBlank()) session.load(tab.url)
        evict()
        return session
    }

    private fun evict() {
        val keep = setOfNotNull(state.value.activeTabId, state.value.splitTabId)
        for (id in sessions.keys.toList()) {
            if (sessions.size <= MAX_LIVE) break
            if (id in keep) continue
            sessions.remove(id)?.let { it.snapshot(THUMB_W)?.let { b -> thumbs[id] = b }; it.destroy() }
        }
    }

    private fun dropSession(id: String) {
        securityBlocks.remove(id)?.let { runCatching { it.back() } } // always resolve pending SSL / Safe Browsing handlers
        pageShield.remove(id)
        sessions.remove(id)?.destroy()
        progress.remove(id); pageColors.remove(id); canBack.remove(id); canForward.remove(id); thumbs.remove(id)
    }

    fun activeSession(): EngineSession? = state.value.activeTabId?.let { sessions[it] }

    fun captureThumbs() {
        sessions.forEach { (id, s) -> s.snapshot(THUMB_W)?.let { thumbs[id] = it } }
    }

    internal fun tabOf(id: String) = state.value.tabs.firstOrNull { it.id == id }

    private fun listenerFor(tabId: String) = object : EngineListener {
        override fun onUrlChanged(url: String) = updateTab(tabId) { it.copy(url = url) }
        override fun onTitleChanged(title: String) = updateTab(tabId) { it.copy(title = title) }
        override fun onProgress(percent: Int) { if (progress[tabId] != percent) progress[tabId] = percent }
        override fun onNavState(canGoBack: Boolean, canGoForward: Boolean) { canBack[tabId] = canGoBack; canForward[tabId] = canGoForward }
        override fun onPageFinished(url: String, title: String) {
            addHistory(tabId, url, title)
            recapVisit(tabId, url)
            maybeAutoReader(tabId, url)
            maybeDetectOrder(tabId, url)
            loadStarted.remove(tabId)?.let { if (tabOf(tabId)?.isPrivate == false) TelemetryStore.record(app, "performance", Telemetry.loadBucket(SystemClock.elapsedRealtime() - it)) }
            applySiteAppearance(tabId, url)
            state.value.tabs.firstOrNull { it.id == tabId }?.let { sessions[tabId]?.updateShield(shieldConfigFor(it)) } // per-site blocking follows the page
            finishUnblockedReload(tabId)
            applyHidden(tabId, url)
            applyBoost(tabId, url)
            applySpell(tabId)
            applyDocsFocus(tabId, url)
            applyPageColor(tabId)
            // Capture thumbnails on demand (tab switcher / hover), not during page-finish.
            // Drawing a complex WebView synchronously here can stall the UI just as scrolling begins.
        }
        override fun onOpenInNewTab(url: String) = openLink(url)
        override fun onAppLink(url: String): Boolean {
            if (tabOf(tabId)?.isPrivate != false) return false // private browsing never hands a link to another app by itself
            val f = state.value.settings.features
            return when (AppLinks.effective(f.appLinks, f.appLinkOverrides, AirTrafficControl.hostOf(url).orEmpty())) {
                AppLinks.Decision.StayInBrowser -> false
                AppLinks.Decision.OpenInApp -> AppLinkOpener.open(app, url)
                AppLinks.Decision.Ask -> AppLinkOpener.appFor(app, url)?.let { appLinkPrompt = AppLinkPrompt(tabId, url, it); true } ?: false
            }
        }

        override fun onOpenExternal(url: String) {
            val scheme = Uri.parse(url).scheme?.lowercase()
            val category = when (scheme) { "geo", "google.navigation" -> "navigation"; else -> null }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            category?.let { state.value.settings.defaultApps[it] }?.let { intent.setPackage(it) }
            runCatching { app.startActivity(intent) }.onFailure { message = "No compatible app is available for this link. Check Settings → Default apps." }
        }
        override fun onPageCommitted(url: String) { loadStarted[tabId] = SystemClock.elapsedRealtime(); if (state.value.settings.blockAiOverviews) googleWithoutAiOverview(url)?.let { sessions[tabId]?.load(it) }; pageShield[tabId] = PageShield(); securityBlocks.remove(tabId); applyHidden(tabId, url); if (hideTabId == tabId) endHideMode(false) }

        override fun onShieldEvent(kind: ShieldEventKind, host: String) = onShieldEvents(listOf(kind to host))

        override fun onLinkLongPress(url: String) { linkMenu = url }
        override fun onDocsTyping(typing: Boolean) { if (tabId == state.value.activeTabId) docsTyping = typing }
        override fun onImageLongPress(url: String) { imageMenu = url }

        override fun onShieldEvents(events: List<Pair<ShieldEventKind, String>>) {
            if (events.isEmpty()) return
            recordStats(events.groupingBy { it.first }.eachCount().mapValues { it.value.toLong() })
            val priv = tabOf(tabId)?.isPrivate == true
            var ps = (pageShield[tabId] ?: PageShield()).withAll(if (priv) events.map { it.first to "" } else events)
            if (events.any { it.first == ShieldEventKind.HttpsUpgrade }) ps = ps.copy(upgradedToHttps = true)
            pageShield[tabId] = ps // one state write per batch
        }

        override fun onSecurityBlock(block: SecurityBlock) { securityBlocks[tabId] = block }

        override fun onCredentialSubmitted(origin: String, username: String, password: String) {
            val st = state.value.settings
            val host = AirTrafficControl.hostOf(origin) ?: return
            if (!st.passwordManager || password.isBlank() || host in st.neverSavePasswords || vault.hasCredentialFor(origin)) return
            savePrompt = SavePrompt(origin, username, password)
        }

        override fun onDownload(url: String, userAgent: String, contentDisposition: String?, mimeType: String?) {
            val tab = tabOf(tabId)
            if (state.value.settings.openPdfInViewer && url.startsWith("https://") && (mimeType?.contains("pdf") == true || url.substringBefore('?').endsWith(".pdf", true))) { openPdfFromUrl(url, userAgent, tab?.let(::profileOf) ?: DEFAULT_PROFILE_ID); return }
            val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val findings = UrlSafety.riskyDownload(name, url)
            val start = {
                val ok = downloads.start(url, userAgent, contentDisposition, mimeType, tab?.let(::profileOf) ?: DEFAULT_PROFILE_ID, tab?.isPrivate == true)
                message = if (ok) "Download started — see Settings → Downloads." else "This kind of download isn't supported (only http/https)."
            }
            if (findings.isEmpty()) start() else { recordStat(ShieldEventKind.DangerousDownload); downloadWarning = DownloadWarning(name, url, findings, start) }
        }

        override fun onPermissionRequest(origin: String, kinds: Set<String>, decide: (Boolean) -> Unit) = handlePermission(tabId, origin, kinds, decide)
        override fun onFileChooser(intent: Intent, complete: (Int, Intent?) -> Unit) {
            val l = fileChooserLauncher
            if (l == null) complete(Activity.RESULT_CANCELED, null) else l(intent, complete)
        }
        override fun onCustomView(view: View?, onHidden: (() -> Unit)?) {
            if (view == null) { customViewHidden = null; customView = null } else { customViewHidden = onHidden; customView = view }
        }
    }

    // ---- real, event-based protection statistics ----
    private fun recordStat(kind: ShieldEventKind) = recordStats(mapOf(kind to 1L))
    private fun recordStats(counts: Map<ShieldEventKind, Long>) {
        stats = stats.recordAll(counts)
        statsJob?.cancel()
        statsJob = viewModelScope.launch { delay(2000); val snap = stats; withContext(Dispatchers.IO) { c.stateStore.saveStats(snap) } }
    }
    fun resetStats() { stats = ProtectionStats(); viewModelScope.launch(Dispatchers.IO) { c.stateStore.saveStats(stats) } }

    // ---- security interstitials ----
    fun blockProceed(tabId: String) { securityBlocks.remove(tabId)?.proceed?.invoke() }
    fun blockBack(tabId: String) {
        val b = securityBlocks.remove(tabId) ?: return
        b.back()
        val s = sessions[tabId]
        if (s?.canGoBack == true) s.goBack() else updateTab(tabId) { it.copy(url = "", title = "") }
    }

    fun exitFullscreenVideo() { customViewHidden?.invoke(); customViewHidden = null; customView = null }

    private fun updateTab(id: String, f: (Tab) -> Tab) =
        update { s -> s.copy(tabs = s.tabs.map { if (it.id == id) f(it) else it }) }

    // ---- website permission centre ----
    private fun logPerm(profileId: String, origin: String, kind: String, decision: String, source: String) = update { s ->
        s.copy(permissionLog = (listOf(PermissionLogEntry(now(), profileId, origin, kind, decision, source)) + s.permissionLog).take(500))
    }

    private fun putPermission(pid: String, origin: String, kinds: Set<String>, mode: String, expiresAt: Long, priv: Boolean) {
        if (priv) { kinds.forEach { privatePerms["$origin|$it"] = mode }; return } // private rules live in memory only
        update { s ->
            s.copy(permissions = s.permissions.filterNot { it.profileId == pid && it.origin == origin && it.kind in kinds } +
                kinds.map { SitePermission(pid, origin, it, mode, expiresAt, if (mode == "allow") now() else 0L) })
        }
    }

    private fun handlePermission(tabId: String, origin: String, kinds: Set<String>, decide: (Boolean) -> Unit) {
        val tab = tabOf(tabId)
        val priv = tab?.isPrivate == true
        val pid = tab?.let(::profileOf) ?: DEFAULT_PROFILE_ID
        val st = state.value
        fun saved(k: String): String? =
            if (priv) privatePerms["$origin|$k"]
            else st.permissions.firstOrNull { it.profileId == pid && it.origin == origin && it.kind == k && isActive(it) }?.mode
        val modes = kinds.associateWith { saved(it) ?: PermissionKinds.defaultMode(it, st.settings.permissionDefaults) }

        fun grant() {
            if (!priv) kinds.forEach { k ->
                logPerm(pid, origin, k, "allowed", if (saved(k) != null) "saved rule" else "prompt")
                st.permissions.firstOrNull { it.profileId == pid && it.origin == origin && it.kind == k }?.let { p -> update { s -> s.copy(permissions = s.permissions.map { if (it == p) it.copy(lastUsed = now()) else it }) } }
            }
            val perms = kinds.flatMap {
                when (it) {
                    "camera" -> listOf(Manifest.permission.CAMERA)
                    "microphone" -> listOf(Manifest.permission.RECORD_AUDIO)
                    "location" -> listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    else -> emptyList()
                }
            }.toTypedArray()
            val launcher = runtimePermissionLauncher
            if (perms.isEmpty()) decide(true) else if (launcher == null) decide(false) else launcher(perms) { ok -> decide(ok) }
        }

        if (modes.values.any { it == "block" }) {
            if (!priv) kinds.forEach { logPerm(pid, origin, it, "blocked", if (saved(it) != null) "saved rule" else "default") }
            decide(false); return
        }
        if (modes.values.all { it == "allow" }) { grant(); return } // never reached by default: sensitive kinds default to "ask"

        permissionPrompt = PermissionPrompt(origin, kinds, priv) { mode ->
            permissionPrompt = null
            when (mode) {
                "block" -> { if (!priv) kinds.forEach { logPerm(pid, origin, it, "blocked", "prompt") }; decide(false) }
                "block_always" -> { putPermission(pid, origin, kinds, "block", 0L, priv); if (!priv) kinds.forEach { logPerm(pid, origin, it, "blocked", "prompt") }; decide(false) }
                "once" -> grant()
                "day" -> { putPermission(pid, origin, kinds, "allow", now() + st.settings.permissionExpiryHours * 3_600_000L, priv); grant() }
                else -> { putPermission(pid, origin, kinds, "allow", 0L, priv); grant() }
            }
        }
    }

    /** Permission Centre edit. mode: allow | ask | block (ask removes the saved rule). */
    fun setSitePermission(profileId: String, origin: String, kind: String, mode: String) {
        update { s ->
            val rest = s.permissions.filterNot { it.profileId == profileId && it.origin == origin && it.kind == kind }
            s.copy(permissions = if (mode == "ask") rest else rest + SitePermission(profileId, origin, kind, mode, 0L, if (mode == "allow") now() else 0L))
        }
        logPerm(profileId, origin, kind, if (mode == "ask") "reset" else if (mode == "allow") "allowed" else "blocked", "saved rule")
        refreshShield()
    }
    fun resetSitePermissions(profileId: String, origin: String) { update { s -> s.copy(permissions = s.permissions.filterNot { it.profileId == profileId && it.origin == origin }) }; logPerm(profileId, origin, "all", "reset", "saved rule"); refreshShield() }
    fun resetAllPermissions() { update { it.copy(permissions = emptyList()) }; privatePerms.clear(); refreshShield(); message = "All site permissions reset." }
    fun clearPermissionLog() = update { it.copy(permissionLog = emptyList()) }

    /** Run at startup: drops expired temporary grants and revokes unused sensitive grants after the inactivity period. */
    private fun maintainPermissions() {
        val st = _state.value; val n = System.currentTimeMillis()
        val cutoff = n - st.settings.inactivityRevokeDays * 86_400_000L
        val expired = st.permissions.filter { it.expiresAt in 1..n }
        val inactive = st.permissions.filter { it.mode == "allow" && it.expiresAt == 0L && it.kind in setOf("camera", "microphone", "location", "midi") && it.lastUsed in 1 until cutoff }
        if (expired.isEmpty() && inactive.isEmpty()) return
        update { s ->
            s.copy(
                permissions = s.permissions - expired.toSet() - inactive.toSet(),
                permissionLog = (expired.map { PermissionLogEntry(n, it.profileId, it.origin, it.kind, "expired", "maintenance") } +
                    inactive.map { PermissionLogEntry(n, it.profileId, it.origin, it.kind, "revoked-inactive", "maintenance") } + s.permissionLog).take(500),
            )
        }
    }

    // ---- tabs ----
    fun newTab(url: String = "", spaceId: String = state.value.activeSpaceId, openCommandBar: Boolean = true, private: Boolean = false): String? {
        val private = PrivacyRules.newTabIsPrivate(state.value.settings.features, private, spaceId) // Always Private Mode and Private Spaces
        if (private && !engine.supportsIsolatedProfiles) {
            message = "Private tabs need a newer \"Android System WebView\". Please update it in the Play Store."
            return null
        }
        val t = Tab(newId(), spaceId, url, lastActive = now(), isPrivate = private)
        update { s -> s.copy(tabs = s.tabs + t, activeTabId = t.id, activeSpaceId = spaceId) }
        if (!private) recapChange { RecapRecorder.tabOpened(it, state.value.tabs.count { x -> !x.isPrivate }, now()) }
        if (url.isBlank() && openCommandBar) commandBarOpen = true
        return t.id
    }

    fun selectTab(id: String) {
        val prev = state.value.activeTabId
        if (prev != null && prev != id) sessions[prev]?.snapshot(THUMB_W)?.let { thumbs[prev] = it }
        update { s ->
            val t = s.tabs.firstOrNull { it.id == id } ?: return@update s
            s.copy(activeTabId = id, activeSpaceId = t.spaceId, tabs = s.tabs.map { if (it.id == id) it.copy(lastActive = now()) else it })
        }
        if (prev != null && prev != id && prev != state.value.splitTabId) sessions[prev]?.pause()
        sessions[id]?.resume()
        findOpen = false
    }

    fun closeTab(id: String) {
        val s = state.value
        val t = s.tabs.firstOrNull { it.id == id } ?: return
        dropSession(id)
        val remaining = s.tabs.filter { it.id != id }
        val next = if (s.activeTabId == id) remaining.filter { it.spaceId == t.spaceId }.maxByOrNull { it.lastActive }?.id else s.activeTabId
        update {
            it.copy(
                tabs = remaining, activeTabId = next,
                splitTabId = if (it.splitTabId == id) null else it.splitTabId,
                closed = if (t.isPrivate) it.closed else (listOf(ClosedTab(t, now())) + it.closed).take(25),
            )
        }
        if (t.isPrivate && remaining.none { it.isPrivate }) {
            engine.deleteProfileData(privateProfileId) // all private WebViews are destroyed: wipes cookies/storage
            privateProfileId = newPrivateId()
        }
    }

    fun reopenClosed() {
        val c = state.value.closed.firstOrNull() ?: run { message = "No recently closed tabs."; return }
        val spaceOk = state.value.spaces.any { it.id == c.tab.spaceId }
        val tab = c.tab.copy(spaceId = if (spaceOk) c.tab.spaceId else state.value.activeSpaceId, lastActive = now())
        update { it.copy(closed = it.closed.drop(1), tabs = it.tabs + tab, activeTabId = tab.id, activeSpaceId = tab.spaceId) }
    }

    fun togglePin(id: String) = updateTab(id) { it.copy(pinned = !it.pinned, temporary = false, groupId = if (!it.pinned) null else it.groupId) }
    fun toggleFavourite(id: String) = updateTab(id) { it.copy(favourite = !it.favourite, temporary = false) }
fun toggleTabHidden(id: String) {
    if (state.value.settings.tabLayout != "vertical") { message = "Hide and restore tabs is available only with vertical tabs."; return }
    val tab = state.value.tabs.firstOrNull { it.id == id } ?: return
    if (!tab.hidden && state.value.activeTabId == id) state.value.tabs.firstOrNull { it.spaceId == tab.spaceId && it.id != id && !it.hidden }?.let { selectTab(it.id) }
    updateTab(id) { it.copy(hidden = !it.hidden) }
}
fun restoreHiddenTab(id: String) { updateTab(id) { it.copy(hidden = false) }; selectTab(id) }
fun goHome() {
    val tab = state.value.activeTab
    if (tab == null) { newTab(openCommandBar = false); return }
    // A blank tab is represented by an empty URL in browser state. Do not
    // navigate the WebView to about:blank: that creates a real, misleading page.
    sessions[tab.id]?.stop()
    updateTab(tab.id) { it.copy(url = "", title = "", hidden = false) }
    commandBarOpen = false
}
fun isPageFavourite(tab: Tab?): Boolean {
    tab ?: return false
    val pid = state.value.profileIdOfSpace(tab.spaceId)
    return state.value.bookmarks.any { it.profileId == pid && it.url == tab.url && it.favourite }
}
fun togglePageFavourite() {
    val tab = state.value.activeTab ?: return
    if (tab.url.isBlank()) return
    val pid = state.value.profileIdOfSpace(tab.spaceId)
    update { current ->
        val found = current.bookmarks.firstOrNull { it.profileId == pid && it.url == tab.url }
        if (found == null) current.copy(bookmarks = current.bookmarks + Bookmark(newId(), pid, tab.url, tab.displayTitle, favourite = true))
        else current.copy(bookmarks = current.bookmarks.map { if (it.id == found.id) it.copy(favourite = !it.favourite) else it })
    }
}
fun toggleBookmarkFavourite(id: String) = update { s -> s.copy(bookmarks = s.bookmarks.map { if (it.id == id) it.copy(favourite = !it.favourite) else it }) }
    fun toggleTemporary(id: String) = updateTab(id) { it.copy(temporary = !it.temporary, pinned = false, favourite = false) }
    fun setSplit(id: String?) = update { it.copy(splitTabId = id) }

    /** Moves [id] to sit just before [beforeId] (used by drag-and-drop reordering). Same Space only. */
    fun moveTabBefore(id: String, beforeId: String) = update { s ->
        val me = s.tabs.firstOrNull { it.id == id } ?: return@update s
        val target = s.tabs.firstOrNull { it.id == beforeId } ?: return@update s
        if (me.spaceId != target.spaceId || id == beforeId) return@update s
        val list = s.tabs.filter { it.id != id }.toMutableList()
        val idx = list.indexOfFirst { it.id == beforeId }
        list.add(idx, me.copy(pinned = target.pinned, groupId = target.groupId))
        s.copy(tabs = list)
    }

    fun moveTab(id: String, delta: Int) = update { s ->
        val i = s.tabs.indexOfFirst { it.id == id }
        if (i < 0) return@update s
        val me = s.tabs[i]
        var j = i + delta
        while (j in s.tabs.indices) {
            val o = s.tabs[j]
            if (o.spaceId == me.spaceId && o.pinned == me.pinned && o.groupId == me.groupId) break
            j += delta
        }
        if (j !in s.tabs.indices) return@update s
        val list = s.tabs.toMutableList()
        list[i] = list[j]; list[j] = me
        s.copy(tabs = list)
    }

    fun profilesDiffer(spaceA: String, spaceB: String) = state.value.profileIdOfSpace(spaceA) != state.value.profileIdOfSpace(spaceB)

    /** Callers must have obtained consent first when [profilesDiffer] is true. */
    fun moveTabToSpace(id: String, spaceId: String) {
        dropSession(id)
        update { s ->
            val follow = s.activeTabId == id
            s.copy(
                tabs = s.tabs.map { if (it.id == id) it.copy(spaceId = spaceId, groupId = null) else it },
                activeSpaceId = if (follow) spaceId else s.activeSpaceId,
            )
        }
    }

    fun assignGroup(tabId: String, groupId: String?) = updateTab(tabId) { it.copy(groupId = groupId, pinned = if (groupId != null) false else it.pinned) }

    // ---- groups ----
    fun createGroup(name: String, colorArgb: Long, tabId: String? = null) {
        val spaceId = tabId?.let { id -> state.value.tabs.firstOrNull { it.id == id }?.spaceId } ?: state.value.activeSpaceId
        val g = TabGroup(newId(), spaceId, name.ifBlank { "Group" }, colorArgb)
        update { s -> s.copy(groups = s.groups + g, tabs = s.tabs.map { if (it.id == tabId) it.copy(groupId = g.id, pinned = false) else it }) }
    }
    fun renameGroup(id: String, name: String) = update { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(name = name) else it }) }
    fun recolorGroup(id: String, color: Long) = update { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(colorArgb = color) else it }) }
    fun toggleGroup(id: String) = update { s -> s.copy(groups = s.groups.map { if (it.id == id) it.copy(collapsed = !it.collapsed) else it }) }
    fun deleteGroup(id: String) = update { s -> s.copy(groups = s.groups.filter { it.id != id }, tabs = s.tabs.map { if (it.groupId == id) it.copy(groupId = null) else it }) }
    fun moveGroupToSpace(groupId: String, spaceId: String) {
        state.value.tabs.filter { it.groupId == groupId }.forEach { dropSession(it.id) }
        update { s ->
            s.copy(
                groups = s.groups.map { if (it.id == groupId) it.copy(spaceId = spaceId) else it },
                tabs = s.tabs.map { if (it.groupId == groupId) it.copy(spaceId = spaceId) else it },
            )
        }
    }

    // ---- spaces ----
    fun createSpace(name: String, colorArgb: Long, emoji: String, profileId: String): String {
        val sp = Space(newId(), name.ifBlank { "Space" }, colorArgb, emoji, profileId)
        update { it.copy(spaces = it.spaces + sp, activeSpaceId = sp.id, activeTabId = null) }
        return sp.id
    }

    fun switchSpace(id: String) {
        val recent = state.value.tabs.filter { it.spaceId == id && !it.isPrivate }.maxByOrNull { it.lastActive }
        update { it.copy(activeSpaceId = id, activeTabId = recent?.id) }
    }

    fun updateSpace(id: String, f: (Space) -> Space) {
        val old = state.value.spaces.firstOrNull { it.id == id } ?: return
        val new = f(old)
        if (new.profileId != old.profileId) state.value.tabs.filter { it.spaceId == id }.forEach { dropSession(it.id) }
        update { s -> s.copy(spaces = s.spaces.map { if (it.id == id) new else it }) }
    }

    fun deleteSpace(id: String) {
        val s = state.value
        if (s.spaces.size <= 1) { message = "You need at least one Space."; return }
        s.tabs.filter { it.spaceId == id }.forEach { dropSession(it.id) }
        val remainingSpaces = s.spaces.filter { it.id != id }
        update {
            it.copy(
                spaces = remainingSpaces,
                tabs = it.tabs.filter { t -> t.spaceId != id },
                groups = it.groups.filter { g -> g.spaceId != id },
                rules = it.rules.filter { r -> r.spaceId != id },
                activeSpaceId = if (it.activeSpaceId == id) remainingSpaces.first().id else it.activeSpaceId,
                activeTabId = if (it.activeTab?.spaceId == id) null else it.activeTabId,
                splitTabId = if (it.tabs.firstOrNull { t -> t.id == it.splitTabId }?.spaceId == id) null else it.splitTabId,
            )
        }
    }

    fun exportSpace(id: String): String? {
        val s = state.value
        val sp = s.spaces.firstOrNull { it.id == id } ?: return null
        return AppJson.encodeToString(SpaceSnapshot.serializer(), SpaceSnapshot(sp, s.groups.filter { it.spaceId == id }, s.tabs.filter { it.spaceId == id && !it.isPrivate }))
    }

    fun importSpace(json: String): Boolean = runCatching {
        val snap = AppJson.decodeFromString(SpaceSnapshot.serializer(), json)
        val s = state.value
        val profile = if (s.profiles.any { it.id == snap.space.profileId }) snap.space.profileId else DEFAULT_PROFILE_ID
        val spaceId = newId()
        val groupIds = snap.groups.associate { it.id to newId() }
        update {
            it.copy(
                spaces = it.spaces + snap.space.copy(id = spaceId, profileId = profile),
                groups = it.groups + snap.groups.map { g -> g.copy(id = groupIds.getValue(g.id), spaceId = spaceId) },
                tabs = it.tabs + snap.tabs.map { t -> t.copy(id = newId(), spaceId = spaceId, groupId = t.groupId?.let(groupIds::get), isPrivate = false) },
            )
        }
        true
    }.getOrDefault(false)

    private fun <T> shifted(list: List<T>, index: Int, by: Int): List<T> =
        if (index < 0 || index + by !in list.indices) list else list.toMutableList().apply { add(index + by, removeAt(index)) }

    fun moveSpace(id: String, by: Int) = update { s -> s.copy(spaces = shifted(s.spaces, s.spaces.indexOfFirst { it.id == id }, by)) }
    fun moveRule(id: String, by: Int) = update { s -> s.copy(rules = shifted(s.rules, s.rules.indexOfFirst { it.id == id }, by)) }
    fun editRule(id: String, pattern: String, spaceId: String) = update { s -> s.copy(rules = s.rules.map { if (it.id == id && pattern.isNotBlank()) it.copy(pattern = pattern.trim(), spaceId = spaceId) else it }) }

    fun duplicateSpace(id: String) {
        val json = exportSpace(id) ?: return
        if (importSpace(json)) update { s -> s.copy(spaces = s.spaces.dropLast(1) + s.spaces.last().let { it.copy(name = "${it.name} copy") }) }
    }

    fun closeSpaceTabs(id: String) {
        val gone = state.value.tabs.filter { it.spaceId == id }.map { it.id }.toSet()
        gone.forEach { dropSession(it) }
        update { s -> s.copy(tabs = s.tabs.filter { it.id !in gone }, activeTabId = s.activeTabId?.takeIf { it !in gone }, splitTabId = s.splitTabId?.takeIf { it !in gone }) }
    }

    fun setProfileLook(id: String, emoji: String, colorArgb: Long) = update { s -> s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(emoji = emoji, colorArgb = colorArgb) else it }) }
    fun clearProfileHistory(id: String) { update { s -> s.copy(history = s.history.filter { it.profileId != id }) }; message = "History cleared." }

    // ---- boosts, skills, tidy ----
    private fun applyBoost(tabId: String, url: String) {
        val css = state.value.settings.boosts[AirTrafficControl.hostOf(url) ?: return] ?: ""
        val quoted = org.json.JSONObject.quote(css)
        sessions[tabId]?.evaluate("(function(c){var e=document.getElementById('h-boost');if(!e){if(!c)return;e=document.createElement('style');e.id='h-boost';document.documentElement.appendChild(e);}e.textContent=c;})($quoted)") { }
    }
    fun saveBoost(host: String, css: String) {
        updateSettings { it.copy(boosts = if (css.isBlank()) it.boosts - host else it.boosts + (host to css)) }
        state.value.activeTab?.let { applyBoost(it.id, it.url) }
    }
    fun runSkill(prompt: String) {
        val t = state.value.activeTab
        if (t == null || t.url.isBlank() || t.isPrivate) { message = "Open a normal page first."; return }
        geminiOpen = true
        requestSend(prompt, true, false, emptyList())
    }
    fun tidyBySite() {
        val loose = state.value.tabs.filter { it.spaceId == state.value.activeSpaceId && !it.isPrivate && !it.pinned && it.groupId == null }
        val bySite = loose.groupBy { AirTrafficControl.hostOf(it.url)?.removePrefix("www.").orEmpty() }.filter { it.key.isNotEmpty() && it.value.size > 1 }
        update { s ->
            val groups = bySite.map { (host, tabs) -> TabGroup(newId(), s.activeSpaceId, host, s.activeSpace.colorArgb) to tabs.map { it.id }.toSet() }
            s.copy(groups = s.groups + groups.map { it.first }, tabs = s.tabs.map { t -> groups.firstOrNull { t.id in it.second }?.let { t.copy(groupId = it.first.id) } ?: t })
        }
        message = if (bySite.isEmpty()) "Nothing to tidy." else "Grouped ${bySite.size} sites."
    }
    fun copyLinks(all: Boolean) {
        val s = state.value
        val tabs = if (all) s.tabs.filter { it.spaceId == s.activeSpaceId && !it.isPrivate && it.url.isNotBlank() } else listOfNotNull(s.activeTab?.takeIf { it.url.isNotBlank() })
        if (tabs.isEmpty()) { message = "Nothing to copy."; return }
        val text = tabs.joinToString("\n") { (if (all) "- " else "") + "[${it.displayTitle}](${it.url})" }
        (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("links", text))
        message = "Copied ${tabs.size} link(s)."
    }

    // ---- profiles ----
    fun createProfile(name: String): String? {
        if (!engine.supportsIsolatedProfiles) { message = "This phone's browser engine can't keep Profiles separate. Please update \"Android System WebView\" in the Play Store."; return null }
        val p = Profile(newId(), name.ifBlank { "Profile" })
        update { it.copy(profiles = it.profiles + p) }
        return p.id
    }

    fun deleteProfile(id: String) {
        val s = state.value
        if (id == DEFAULT_PROFILE_ID) { message = "The default Profile can't be deleted."; return }
        if (s.spaces.any { it.profileId == id }) { message = "Move or delete the Spaces that use this Profile first."; return }
        engine.deleteProfileData(id)
        update { it.copy(profiles = it.profiles.filter { p -> p.id != id }, bookmarks = it.bookmarks.filter { b -> b.profileId != id }, history = it.history.filter { h -> h.profileId != id }, notes = it.notes.filter { n -> n.profileId != id }) }
    }

    fun renameProfile(id: String, name: String) = update { s -> s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(name = name) else it }) }
    fun clearCookies(profileId: String) { engine.clearCookies(profileId); message = "Cookies cleared." }

    // ---- Air Traffic Control ----
    fun addRule(pattern: String, spaceId: String, exception: Boolean, openInNewTab: Boolean = false) {
        if (pattern.isBlank()) return
        update { it.copy(rules = it.rules + AtcRule(newId(), pattern.trim(), spaceId, true, exception, openInNewTab)) }
    }
    fun toggleRule(id: String) = update { s -> s.copy(rules = s.rules.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }) }
    fun deleteRule(id: String) = update { s -> s.copy(rules = s.rules.filter { it.id != id }) }
    fun toggleRuleNewTab(id: String) = update { s -> s.copy(rules = s.rules.map { if (it.id == id) it.copy(openInNewTab = !it.openInNewTab) else it }) }

    // ---- opening links / navigation ----
    fun navigate(input: String, inNewTab: Boolean = false) {
        val s = state.value
        val f = s.settings.features
        val shortcut = SiteSearch.resolve(input, f.siteSearchShortcuts)
        val resolved = shortcut ?: (if (s.settings.searchToPage) com.thebrowser.core.util.KnownSites.destination(input) else null) ?: UrlResolver.resolve(input, s.activeSpace.searchEngine.ifBlank { s.settings.searchEngine })
        val url = if (s.settings.blockAiOverviews) googleWithoutAiOverview(resolved) ?: resolved else resolved
        if (url.isBlank()) return
        val activeIsPrivate = s.activeTab?.isPrivate == true
        if (!activeIsPrivate && !f.disableHistory && !(f.excludeAdultFromHistory && PrivacyRules.isAdultSearch(input))) {
            if (shortcut != null) recapChange { RecapRecorder.search(it, f.siteSearchShortcuts.firstOrNull { sc -> input.trim().lowercase().startsWith(sc.keyword + " ") }?.name ?: "site search", now()) }
            else if (isSearchInput(input) && KnownSites.destination(input) == null) recapChange { RecapRecorder.search(it, s.settings.searchEngine, now()) }
        }
        val active = s.activeTab
        if (inNewTab || active == null || active.url.isBlank()) openLink(url, reuseTabId = active?.takeIf { it.url.isBlank() }?.id, private = active?.isPrivate == true && active.url.isBlank())
        else loadInTab(active.id, url)
    }

    internal fun loadInTab(id: String, url: String) {
        updateTab(id) { it.copy(url = url, title = "") }
        sessions[id]?.load(url)
    }

    /** External intents, pop-ups and "new tab" navigations pass through Air Traffic Control. */
    fun openLink(url: String, reuseTabId: String? = null, bypassAtc: Boolean = false, private: Boolean = false) {
        val s = state.value
        if (s.settings.atcEnabled && !bypassAtc && !private) {
            when (val d = AirTrafficControl.decide(url, s.rules, s.spaces, s.activeSpaceId)) {
                is AtcDecision.Route -> if (d.space.id != s.activeSpaceId || d.rule.openInNewTab) {
                    if (d.needsProfileConsent) { routePrompt = RoutePrompt(url, d.space, s.activeSpace, reuseTabId); return }
                    place(url, d.space.id, if (d.rule.openInNewTab) null else reuseTabId, false); return
                }
                AtcDecision.None -> Unit
            }
        }
        place(url, s.activeSpaceId, reuseTabId, private || s.activeTab?.isPrivate == true)
    }

    private fun place(url: String, spaceId: String, reuseTabId: String?, private: Boolean) {
        val reuse = reuseTabId?.takeIf { id -> state.value.tabs.any { it.id == id && it.spaceId == spaceId } }
        if (reuse != null) { loadInTab(reuse, url); selectTab(reuse) } else newTab(url, spaceId, openCommandBar = false, private = private)
    }

    fun resolveRoute(choice: String) {
        val p = routePrompt ?: return
        routePrompt = null
        when (choice) {
            "target" -> place(p.url, p.target.id, null, false)
            "here" -> place(p.url, p.current.id, p.reuseTabId, false)
        }
    }

    // ---- intents from other apps / shortcuts ----
    fun handleExternalIntent(url: String?) {
        if (url.isNullOrBlank()) return
        if (state.value.settings.littleWindowForExternal) openFloating(url) else openLink(url)
    }

    fun handleSharedText(text: String) {
        val t = text.trim()
        if (t.startsWith("HYDROGEN-GROUP:")) { groupImport = t; return }
        if (t.startsWith(SharedFolder.HEADER)) { offerSharedFolder(t); return }
        if (t.isNotEmpty()) navigate(t, inNewTab = true)
    }

    /** Gesture: summarise the open page with the AI assistant (same as the "Summarise page" button). */
    fun summarisePageNow() {
        val t = state.value.activeTab ?: return
        if (t.url.isBlank() || t.isPrivate) { message = "Open a normal page first."; return }
        geminiOpen = true
        requestSend(com.thebrowser.core.ai.GeminiClient.SUMMARISE_PROMPT, true, false, emptyList())
    }

    /** Natural-language history search: asks the AI to pick matching pages. The usual "what will be sent" confirmation is shown first. */
    fun findInHistoryWithAi(description: String, entries: List<com.thebrowser.core.model.HistoryEntry>) {
        val fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val zone = java.time.ZoneId.systemDefault()
        val lines = entries.take(250).joinToString("\n") { "- ${it.title.ifBlank { "(no title)" }.take(90)} | ${it.url.take(140)} | ${java.time.Instant.ofEpochMilli(it.time).atZone(zone).format(fmt)}" }
        manage = null; geminiOpen = true
        requestSend("From my browsing history below, find the pages that best match this description: \"$description\". List the best matches (up to 8) with title, address and date, most likely first. Use only pages from the list; if nothing fits, say so.\n\nHistory:\n$lines", false, false, emptyList())
    }

    fun askGeminiAbout(text: String) { geminiOpen = true; geminiPrefill = text }

    /** Opens a totally separate Private window (its own task) instead of adding a private tab to this window. */
    fun openPrivateWindow() {
        if (!engine.supportsIsolatedProfiles) { message = "Private windows need a newer \"Android System WebView\". Please update it in the Play Store."; return }
        app.startActivity(
            Intent(app, PrivateWindowActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
        )
    }

    /**
     * Google adds AI Overviews to its normal results. Its "Web" view (udm=14) leaves them out, so when this is on,
     * Google searches that have no view chosen are sent to the Web view. Images, News and the other tabs set their own
     * view and are left alone. Returns the new address, or null when nothing needs to change.
     */
    private fun googleWithoutAiOverview(url: String): String? {
        val u = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
        val host = u.host?.lowercase() ?: return null
        if (!Regex("^(www\\.)?google\\.[a-z.]{2,}$").matches(host) || u.path != "/search") return null
        if (u.getQueryParameter("udm") != null || u.getQueryParameter("tbm") != null || u.getQueryParameter("q").isNullOrBlank()) return null
        return u.buildUpon().appendQueryParameter("udm", "14").build().toString()
    }

    /** A small window that floats over the page: drag it by its title, resize it from the corner. */
    fun openFloating(url: String) { floating = url }

    /** Used when "Dark mode for websites" changes: every tab builds a new web view and reloads its page. */
    fun rebuildSessions() {
        sessions.keys.toList().forEach { id -> sessions.remove(id)?.destroy() }
        sessionEpoch++
    }

    fun openInLittleWindow(url: String) {
        app.startActivity(
            Intent(app, LittleActivity::class.java).putExtra(LittleActivity.EXTRA_URL, url)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK),
        )
    }

    /** Offers a home-screen shortcut that opens this page in chrome-less "web app" mode. */
    fun pinWebApp() {
        val tab = state.value.activeTab ?: return
        if (tab.url.isBlank() || !ShortcutManagerCompat.isRequestPinShortcutSupported(app)) { message = "Pinned shortcuts aren't supported by this launcher."; return }
        val intent = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(tab.url)).putExtra(MainActivity.EXTRA_STANDALONE, true)
        val info = ShortcutInfoCompat.Builder(app, "webapp-${tab.id}").setShortLabel(tab.displayTitle.take(20))
            .setIcon(IconCompat.createWithResource(app, R.mipmap.ic_launcher)).setIntent(intent).build()
        ShortcutManagerCompat.requestPinShortcut(app, info, null)
    }

    // ---- toolbar actions ----
    fun back() { activeSession()?.goBack() }
    fun forward() { activeSession()?.goForward() }
    fun reload() { activeSession()?.reload() }
    fun stopLoading() { activeSession()?.stop() }
    fun print() { activeSession()?.print(state.value.activeTab?.displayTitle ?: "Page") }

    fun isBookmarked(tab: Tab?): Boolean {
        tab ?: return false
        val pid = state.value.profileIdOfSpace(tab.spaceId)
        return state.value.bookmarks.any { it.profileId == pid && it.url == tab.url }
    }

    fun copyPageLink() {
        val url = state.value.activeTab?.url?.takeIf { it.isNotBlank() } ?: return
        app.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("Link", url))
        message = "Link copied."
    }

    fun toggleBookmark() {
        val s = state.value
        val tab = s.activeTab ?: return
        if (tab.url.isBlank()) return
        val pid = s.profileIdOfSpace(tab.spaceId)
        if (isBookmarked(tab)) update { it.copy(bookmarks = it.bookmarks.filterNot { b -> b.profileId == pid && b.url == tab.url }) }
        else if (!PrivacyRules.mayAddBookmark(s.settings.features, tab.isPrivate)) message = (if (tab.isPrivate) "Private tabs can't be bookmarked." else "Bookmarks are turned off in Settings.")
        else { update { it.copy(bookmarks = it.bookmarks + Bookmark(newId(), pid, tab.url, tab.displayTitle)) }; recapChange { RecapRecorder.bookmark(it, now()) } }
    }
    /** Save or unsave a Daily Hydrogen story without opening it. */
    fun toggleStoryBookmark(url: String, title: String) {
        val s = state.value
        val pid = s.activeSpace.profileId
        if (s.bookmarks.any { it.profileId == pid && it.url == url }) update { it.copy(bookmarks = it.bookmarks.filterNot { b -> b.profileId == pid && b.url == url }) }
        else if (!PrivacyRules.mayAddBookmark(s.settings.features, s.activeTab?.isPrivate == true)) message = "Bookmarks are turned off here."
        else { update { it.copy(bookmarks = it.bookmarks + Bookmark(newId(), pid, url, title)) }; recapChange { RecapRecorder.bookmark(it, now()) } }
    }
    fun removeBookmark(id: String) = update { s -> s.copy(bookmarks = s.bookmarks.filter { it.id != id }) }
    fun moveBookmarkToFolder(id: String, folder: String) = update { s -> s.copy(bookmarks = s.bookmarks.map { if (it.id == id) it.copy(folder = folder) else it }) }

    fun exportBookmarksHtml(): String = BookmarksIO.export(state.value.bookmarks.filter { it.profileId == state.value.activeSpace.profileId })
    fun importBookmarksHtml(html: String): Int {
        val pid = state.value.activeSpace.profileId
        val incoming = BookmarksIO.import(html, pid).filter { n -> state.value.bookmarks.none { it.profileId == pid && it.url == n.url } }
        update { it.copy(bookmarks = it.bookmarks + incoming) }
        return incoming.size
    }

    // ---- page colour for the search bar ----
    private fun applyPageColor(tabId: String) {
        if (state.value.settings.searchBarStyle != "compact_color") return
        // What the person actually sees at the edge the bar sits against: sample the painted pixels (works for gradients, images
        // and pages with no theme-color). Pages paint late, so look again shortly after. The page's own colour is the fallback.
        viewModelScope.launch {
            for (wait in longArrayOf(0, 400, 1400)) {
                if (wait > 0) delay(wait)
                val argb = sampleEdgeColor(tabId)
                if (argb != null) pageColors[tabId] = argb
            }
            if (pageColors[tabId] == null) sessions[tabId]?.evaluate(PAGE_COLOR_JS) { raw ->
                CssColor.parse(raw?.trim()?.removeSurrounding("\"").orEmpty())?.let { pageColors[tabId] = it }
            }
        }
    }

    /** Average colour of the thin band of the page next to the search bar (bottom edge for a bottom bar, top edge otherwise). Never leaves the device. */
    private fun sampleEdgeColor(tabId: String): Int? {
        val bmp = sessions[tabId]?.snapshot(48) ?: return null
        val h = bmp.height; val w = bmp.width
        if (h < 2 || w < 1) return null
        val band = (h * 0.04f).toInt().coerceIn(2, h)
        val y0 = if (state.value.settings.searchBarPosition == "bottom") h - band else 0
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (y in y0 until y0 + band) for (x in 0 until w) {
            val p = bmp.getPixel(x, y)
            r += android.graphics.Color.red(p); g += android.graphics.Color.green(p); b += android.graphics.Color.blue(p); n++
        }
        if (n == 0) return null
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }
    /** Re-reads the colour of the page on screen (after the setting changes or a tab is switched to). */
    fun refreshPageColor() { state.value.activeTabId?.let(::applyPageColor) }

    // ---- import from another browser ----
    /** Everything is kept on the device. Nothing is sent anywhere. Duplicates already in this Profile are skipped. */
    fun importFromBrowser(r: BrowserImportResult, bookmarks: Boolean, history: Boolean, passwords: Boolean) {
        val s = state.value
        val pid = s.activeSpace.profileId
        // same address + folder counts as the same bookmark (http/https, www and a trailing slash are ignored), matching the preview
        fun bmKey(b: Bookmark) = com.thebrowser.core.features.SharedSync.normalUrl(b.url) + "|" + b.folder.lowercase()
        val haveBm = s.bookmarks.filter { it.profileId == pid }.map(::bmKey).toHashSet()
        val newBm = if (bookmarks && PrivacyRules.mayAddBookmark(s.settings.features, false)) r.bookmarks.filter { haveBm.add(bmKey(it)) } else emptyList()
        val haveHist = s.history.filter { it.profileId == pid }.map { it.url to it.time / 60_000 }.toHashSet()
        val newHist = if (history) r.history.filter { haveHist.add(it.url to it.time / 60_000) } else emptyList()
        if (newBm.isNotEmpty() || newHist.isNotEmpty()) update { st ->
            st.copy(bookmarks = st.bookmarks + newBm, history = (st.history + newHist).sortedByDescending { it.time }.take(HISTORY_CAP))
        }
        val pw = if (passwords) r.passwords else emptyList()
        message = "Imported ${newBm.size} bookmarks and ${newHist.size} history entries." + if (pw.isNotEmpty()) " Saving ${pw.size} passwords…" else ""
        if (pw.isNotEmpty()) importCredentials(pw, newBm.size, newHist.size)
    }

    private fun importCredentials(incoming: List<Credential>, bookmarkCount: Int, historyCount: Int) {
        var added = 0
        vaultOp({
            val list = vault.load().toMutableList()
            added = 0
            incoming.forEach { n -> if (list.none { it.origin == n.origin && it.username == n.username }) { list.add(n.copy(id = newId(), created = now(), updated = now())); added++ } }
            vault.save(list); list.toList()
        }) { credentials = it; touchVault(); message = "Imported $bookmarkCount bookmarks, $historyCount history entries and $added passwords." }
    }

    // ---- history (never recorded for private tabs) ----
    private fun addHistory(tabId: String, url: String, title: String) {
        val s = state.value
        val tab = s.tabs.firstOrNull { it.id == tabId } ?: return
        if (!PrivacyRules.mayRecordHistory(s.settings.features, tab.isPrivate, AirTrafficControl.hostOf(url) ?: "", url)) return
        val pid = s.profileIdOfSpace(tab.spaceId)
        val last = s.history.firstOrNull { it.profileId == pid }
        if (last != null && last.url == url && now() - last.time < 30_000) return
        update { it.copy(history = (listOf(HistoryEntry(newId(), pid, url, title, now())) + it.history).take(HISTORY_CAP)) }
    }
    fun deleteHistory(id: String) = update { s -> s.copy(history = s.history.filter { it.id != id }) }
    fun clearHistory(profileId: String, sinceMillis: Long?) = update { s -> s.copy(history = s.history.filterNot { it.profileId == profileId && (sinceMillis == null || it.time >= sinceMillis) }) }

    fun updateSettings(f: (Settings) -> Settings) {
        val before = _state.value.settings.netSpeed; val zoomBefore = _state.value.settings.defaultZoom
        update { it.copy(settings = f(it.settings)) }
        if (_state.value.settings.netSpeed != before) netSpeed.apply()
        val zoom = _state.value.settings.defaultZoom
        if (zoom != zoomBefore) sessions.values.forEach { it.setTextZoom(zoom) }   // every open page, at once
    }
    fun setPermissionDefault(kind: String, mode: String) = updateSettings { it.copy(permissionDefaults = it.permissionDefaults + (kind to mode)) }

    // ---- search suggestions (opt-in) ----
    private var suggestJob: Job? = null
    fun suggest(query: String) {
        suggestJob?.cancel()
        if (!state.value.settings.searchSuggestions || query.length < 2) { suggestions = emptyList(); return }
        suggestJob = viewModelScope.launch { delay(180); suggestions = Suggestions.fetch(state.value.settings.searchEngine, query) }
    }

    // ---- reader view + offline reading ----
    fun openReader() {
        val session = activeSession() ?: run { message = "Open a page first."; return }
        session.evaluate(Reader.EXTRACT_JS) { raw ->
            val a = Reader.parse(raw)
            if (a == null) message = "No article found on this page." else reader = a
        }
    }

    private val loadStarted = mutableMapOf<String, Long>()
    private val autoReaderShown = mutableMapOf<String, String>() // tab → last address opened by itself, so closing it stays closed

    private fun maybeAutoReader(tabId: String, url: String) {
        if (!state.value.settings.features.autoReader || tabId != state.value.activeTabId) return
        if (!url.startsWith("http") || autoReaderShown[tabId] == url) return
        viewModelScope.launch {
            delay(700) // give the page a moment to fill in its text
            if (tabId != state.value.activeTabId || reader != null || manage != null) return@launch
            sessions[tabId]?.evaluate(Reader.EXTRACT_JS) { raw ->
                val a = Reader.parse(raw) ?: return@evaluate
                if (a.baseUrl.substringBefore('#') != url.substringBefore('#') || !Reader.worthAutoOpening(url, a)) return@evaluate
                if (tabId != state.value.activeTabId || reader != null || manage != null) return@evaluate
                autoReaderShown[tabId] = url
                reader = a
            }
        }
    }

    // ---- links another app can open ----
    data class AppLinkPrompt(val tabId: String, val url: String, val appName: String)
    var appLinkPrompt by mutableStateOf<AppLinkPrompt?>(null)

    fun answerAppLink(openApp: Boolean) {
        val p = appLinkPrompt ?: return
        appLinkPrompt = null
        if (!openApp || !AppLinkOpener.open(app, p.url)) sessions[p.tabId]?.load(p.url)
    }

    // ---- shared bookmark folders ----
    var folderImport by mutableStateOf<Pair<String, List<Pair<String, String>>>?>(null)

    fun shareFolder(name: String) {
        val pid = state.value.activeSpace.profileId
        val items = state.value.bookmarks.filter { it.profileId == pid && it.folder == name }.map { it.title to it.url }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, SharedFolder.encode(name, items))
        app.startActivity(Intent.createChooser(send, "Share folder").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun offerSharedFolder(text: String) {
        folderImport = SharedFolder.parse(text)
        if (folderImport == null) message = "That isn't a Hydrogen shared folder."
    }

    fun addSharedFolder() {
        val (name, items) = folderImport ?: return
        folderImport = null
        val pid = state.value.activeSpace.profileId
        val have = state.value.bookmarks.filter { it.profileId == pid }.map { it.url }.toSet()
        val fresh = items.filter { it.second !in have }.map { (title, url) -> Bookmark(newId(), pid, url, title, folder = name) }
        update { it.copy(bookmarks = it.bookmarks + fresh) }
        message = "Added ${fresh.size} links to \"$name\"." + if (fresh.size < items.size) " The rest were already bookmarked." else ""
    }

    // ---- order tracking and price watches ----
    var ordersOpen by mutableStateOf(false)
    var orderPrompt by mutableStateOf<Order?>(null)

    fun setOrderTracking(on: Boolean) = ShoppingStore.change(app) { it.copy(trackOrders = on) }
    fun removeOrder(id: String) = ShoppingStore.change(app) { d -> d.copy(orders = d.orders.filter { it.id != id }) }
    fun removeWatch(id: String) { ShoppingStore.change(app) { d -> d.copy(watches = d.watches.filter { it.id != id }) }; PriceWatcher.schedule(app) }

    private fun pageReply(raw: String?): JSONObject? = runCatching { JSONObject(Reader.pageText(raw, 1_000_000)) }.getOrNull()

    private fun maybeDetectOrder(tabId: String, url: String) {
        val data = ShoppingStore.load(app)
        if (!data.trackOrders || tabId != state.value.activeTabId || tabOf(tabId)?.isPrivate != false) return
        if (!Shopping.mightBeOrderPage(url) || url in data.asked) return
        viewModelScope.launch {
            delay(1500) // confirmation pages often fill in after loading
            sessions[tabId]?.evaluate("JSON.stringify({t:document.title,x:(document.body&&document.body.innerText||'').slice(0,5000)})") { raw ->
                val page = pageReply(raw) ?: return@evaluate
                if (!Shopping.isOrderConfirmation(url, page.optString("t"), page.optString("x")) || url in ShoppingStore.data.value.asked) return@evaluate
                ShoppingStore.change(app) { it.copy(asked = (it.asked + url).takeLast(200)) }
                orderPrompt = Order(newId(), page.optString("t").ifBlank { "Order" }, AirTrafficControl.hostOf(url).orEmpty(), url, Shopping.orderNumber(page.optString("x")), now())
            }
        }
    }

    fun trackOrder() {
        val o = orderPrompt ?: return
        orderPrompt = null
        ShoppingStore.change(app) { it.copy(orders = listOf(o) + it.orders) }
        message = "Order saved under Track Your Order."
    }

    fun addOrderFromPage() {
        val tab = state.value.activeTab?.takeIf { it.url.startsWith("http") && !it.isPrivate } ?: run { message = "Open the order page in a normal tab first."; return }
        orderPrompt = Order(newId(), tab.title.ifBlank { "Order" }, AirTrafficControl.hostOf(tab.url).orEmpty(), tab.url, "", now())
    }

    fun watchCurrentPage() {
        val tab = state.value.activeTab?.takeIf { it.url.startsWith("http") && !it.isPrivate } ?: run { message = "Open a product page in a normal tab first."; return }
        if (ShoppingStore.load(app).watches.any { it.url == tab.url }) { message = "You're already watching this page."; return }
        val session = activeSession() ?: return
        if (Build.VERSION.SDK_INT >= 33) runtimePermissionLauncher?.invoke(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) {}
        val js = "JSON.stringify({h:Array.from(document.querySelectorAll('script[type=\"application/ld+json\"],meta')).map(function(e){return e.outerHTML}).join(''),x:(document.body&&document.body.innerText||'').slice(0,12000)})"
        session.evaluate(js) { raw ->
            val page = pageReply(raw) ?: run { message = "Couldn't read this page."; return@evaluate }
            viewModelScope.launch {
                message = "Reading the price…"
                val title = tab.title.ifBlank { tab.url }
                val offer = withContext(Dispatchers.IO) {
                    Shopping.offerFromHtml(page.optString("h")).takeIf { !it.isEmpty } ?: PriceWatcher.askAi(app, title, page.optString("x"))
                }
                val watch = Shopping.updated(Watch(newId(), title, tab.url), offer, now())
                ShoppingStore.change(app) { it.copy(watches = listOf(watch) + it.watches) }
                PriceWatcher.schedule(app)
                message = if (offer.isEmpty) "Watching, but no price or stock could be read yet." else "Watching. You'll be told if it gets cheaper or comes back in stock."
            }
        }
    }

    private fun checkPrices(force: Boolean) { viewModelScope.launch(Dispatchers.IO) { PriceWatcher.check(app, force) } }
    fun checkPricesNow() { message = "Checking prices…"; checkPrices(force = true) }

    /** Saves the readable article so it opens without a connection (images still need the network). */
    fun saveOffline() {
        val session = activeSession() ?: run { message = "Open a page first."; return }
        val tab = state.value.activeTab ?: return
        session.evaluate(Reader.EXTRACT_JS) { raw ->
            val a = Reader.parse(raw)
            if (a == null) { message = "No article found on this page."; return@evaluate }
            val id = newId()
            viewModelScope.launch(Dispatchers.IO) { c.stateStore.saveArticleBody(id, Reader.toJson(a)) }
            update { it.copy(articles = listOf(SavedArticle(id, state.value.profileIdOfSpace(tab.spaceId), a.title, tab.url, now(), a.wordCount)) + it.articles) }
            message = "Saved for offline reading."
        }
    }

    fun openSaved(id: String) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { c.stateStore.loadArticleBody(id) }
            val a = json?.let(Reader::fromJson)
            if (a == null) message = "Saved article not found." else reader = a
        }
    }

    fun deleteSaved(id: String) {
        viewModelScope.launch(Dispatchers.IO) { c.stateStore.deleteArticleBody(id) }
        update { it.copy(articles = it.articles.filter { a -> a.id != id }) }
    }

    // ---- notes & research boards ----
    fun addNote(title: String): String {
        val n = Note(newId(), state.value.activeSpace.profileId, title.ifBlank { "Untitled" }, updated = now())
        update { it.copy(notes = listOf(n) + it.notes) }
        return n.id
    }
    fun updateNote(id: String, f: (Note) -> Note) = update { s -> s.copy(notes = s.notes.map { if (it.id == id) f(it).copy(updated = now()) else it }) }
    fun deleteNote(id: String) = update { s -> s.copy(notes = s.notes.filter { it.id != id }) }

    /** Adds the current page (and any selected text) to a note as a clip: a lightweight research board. */
    fun clipToNote(noteId: String?) {
        val tab = state.value.activeTab ?: run { message = "Open a page first."; return }
        val session = activeSession() ?: return
        session.evaluate(SELECTION_JS) { raw ->
            val sel = Reader.pageText(raw, 2000)
            val id = noteId ?: addNote("Research board")
            updateNote(id) { it.copy(clips = it.clips + Clip(tab.url, tab.displayTitle, sel, now())) }
            message = "Clipped to note."
        }
    }

    // ---- extensions (content scripts only: see core/ext/Extensions.kt) ----
    fun installExtension(uri: Uri) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { c.extensions.install(uri) } }
                .onSuccess { ext ->
                    val prev = state.value.extensions.firstOrNull { it.name == ext.name }
                    if (prev == null) {
                        update { it.copy(extensions = it.extensions + ext) }; extensionToApprove = ext
                    } else {
                        // Update: keep the sites the user already approved; ask again if anything new is requested.
                        val newAccess = ext.hostPatterns.any { it !in prev.hostPatterns } || ext.permissions.any { it !in prev.permissions }
                        c.extensions.uninstall(prev.id)
                        val merged = ext.copy(allowedPatterns = prev.allowedPatterns.filter { it in ext.hostPatterns }, granted = prev.granted && !newAccess, enabled = prev.enabled && !newAccess)
                        update { s -> s.copy(extensions = s.extensions.filter { it.id != prev.id } + merged) }
                        if (newAccess) { extensionToApprove = merged; message = "${ext.name} was updated and asks for new access. Review it before it runs." }
                        else message = "${ext.name} updated to ${ext.version}. Your site approvals were kept."
                    }
                }
                .onFailure { message = "Couldn't install: ${it.message}" }
        }
    }

    /** [patterns] are the match patterns the user switched on. Broad (all-sites) patterns are only included if they chose them. */
    fun approveExtension(id: String, patterns: List<String>) {
        update { s -> s.copy(extensions = s.extensions.map { if (it.id == id) it.copy(granted = true, enabled = patterns.isNotEmpty(), allowedPatterns = patterns) else it }) }
        extensionToApprove = null
        message = if (patterns.isEmpty()) "Nothing approved, so the extension stays off." else "Enabled for the sites you chose. It applies to tabs you open from now on."
    }
    fun setExtensionPatterns(id: String, patterns: List<String>) = update { s -> s.copy(extensions = s.extensions.map { if (it.id == id) it.copy(allowedPatterns = patterns, enabled = it.enabled && patterns.isNotEmpty()) else it }) }
    fun declineExtension() { extensionToApprove?.let { e -> if (!e.granted) removeExtension(e.id) }; extensionToApprove = null }
    fun toggleExtension(id: String) = update { s -> s.copy(extensions = s.extensions.map { if (it.id == id && it.granted) it.copy(enabled = !it.enabled) else it }) }
    fun removeExtension(id: String) { c.extensions.uninstall(id); update { s -> s.copy(extensions = s.extensions.filter { it.id != id }) } }

    // ---- sync (file based, optional) ----
    fun exportSync(scope: SyncScope, passphrase: String): String {
        val json = Sync.toJson(Sync.export(state.value, scope))
        return if (passphrase.isBlank()) json else Sync.encrypt(json, passphrase)
    }

    fun importSync(text: String, passphrase: String): String = runCatching {
        val json = if (Sync.isEncrypted(text)) { if (passphrase.isBlank()) return "This file is locked. Enter its password." else Sync.decrypt(text, passphrase) } else text
        val payload = Sync.fromJson(json)
        update { Sync.merge(it, payload) }
        "Merged: ${payload.bookmarks.size} bookmarks, ${payload.spaces.size} Spaces, ${payload.rules.size} rules."
    }.getOrElse { "Couldn't read that file (wrong passphrase or not a Hydrogen sync file)." }

    // ---- Gemini: nothing leaves the device until the user confirms ----
    private suspend fun evalString(tabId: String, js: String): String? = suspendCancellableCoroutine { cont ->
        val sess = sessions[tabId]
        if (sess == null) cont.resume(null) else sess.evaluate(js) { cont.resume(Reader.pageText(it)) }
    }

    fun requestSend(prompt: String, page: Boolean, selection: Boolean, tabIds: List<String> = emptyList()) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            val s = state.value
            val items = mutableListOf<Attachment>()
            var skipped = 0
            if (page) {
                val t = s.activeTab
                val text = t?.let { evalString(it.id, PAGE_JS) }.orEmpty()
                if (t != null && text.isNotBlank()) items += Attachment("Page: ${t.displayTitle}", "Title: ${t.displayTitle}\nURL: ${t.url}\n\n$text")
            }
            if (selection) {
                val text = s.activeTab?.let { evalString(it.id, SELECTION_JS) }.orEmpty()
                if (text.isNotBlank()) items += Attachment("Selected text", text)
            }
            for (id in tabIds) {
                val t = s.tabs.firstOrNull { it.id == id } ?: continue
                val text = evalString(id, PAGE_JS).orEmpty()
                if (text.isBlank()) skipped++ else items += Attachment("Tab: ${t.displayTitle}", "Title: ${t.displayTitle}\nURL: ${t.url}\n\n$text")
            }
            if (skipped > 0) message = "Skipped $skipped tab(s) that aren't loaded yet."
            val wantedContext = page || selection || tabIds.isNotEmpty()
            when {
                wantedContext && items.isEmpty() -> gemini.error = if (selection && !page) "Select some text on the page first." else "No readable text found. Wait for the page to load."
                items.isEmpty() -> gemini.send(prompt, emptyList())
                sessionConsent -> gemini.send(prompt, items)
                else -> pendingSend = PendingSend(prompt, items)
            }
        }
    }

    fun confirmSend(rememberForSession: Boolean) {
        val p = pendingSend ?: return
        pendingSend = null
        if (rememberForSession) sessionConsent = true
        gemini.send(p.prompt, p.items)
    }
    fun cancelSend() { pendingSend = null }

    // ---- AI platform: providers, keys, fallback, usage ----
    private fun builtInModel(): String = DEFAULT_GEMINI_MODEL

    private fun providerKey(id: String): String? = if (id == "gemini") BuildConfig.GEMINI_API_KEY.ifBlank { null } else secrets.get("provider_key_$id")

    /** One gateway for every AI feature: default provider, ordered fallbacks, retries, real token accounting. */
    val gateway = ModelGateway(
        // Locked: only the built-in Gemini provider, on the developer-chosen model. Users cannot add providers, keys or models.
        configs = { state.value.providers.filter { it.id == "gemini" }.map { it.copy(model = builtInModel(), enabled = true) }.ifEmpty { listOf(ProviderConfig("gemini", "gemini", "Hydrogen", "", builtInModel())) } },
        keyOf = { providerKey(it) },
        defaultId = { "gemini" },
        fallbackIds = { emptyList() },
        onUsage = { pid, model, u -> update { s -> s.copy(usage = UsageTracker.add(s.usage, ProtectionStats.today(), pid, model, u)) } },
    )

    fun hasProviderKey(id: String) = providerKey(id) != null
    // Users can no longer add their own keys: Gemini's key is built in, so these are intentionally no-ops.
    @Suppress("UNUSED_PARAMETER") fun setProviderKey(id: String, key: String) {}
    fun removeProviderKey(id: String) { if (id != "gemini") secrets.remove("provider_key_$id") }

    fun addProvider(kind: String, label: String, baseUrl: String, model: String): String {
        val p = ProviderConfig(newId(), kind, label.ifBlank { kind }, baseUrl.trim(), model.trim())
        update { it.copy(providers = it.providers + p) }
        return p.id
    }

    fun updateProvider(id: String, f: (ProviderConfig) -> ProviderConfig) = update { s -> s.copy(providers = s.providers.map { if (it.id == id) f(it) else it }) }

    fun deleteProvider(id: String) {
        if (id == "gemini") { message = "Gemini is built in. Turn it off instead."; return }
        removeProviderKey(id)
        update { s ->
            val rest = s.providers.filter { it.id != id }
            val ai = s.settings.ai
            s.copy(providers = rest, settings = s.settings.copy(ai = ai.copy(
                defaultProviderId = if (ai.defaultProviderId == id) rest.firstOrNull()?.id ?: "gemini" else ai.defaultProviderId,
                fallbackProviderIds = ai.fallbackProviderIds - id,
            )))
        }
    }

    fun setDefaultProvider(id: String) = updateSettings { it.copy(ai = it.ai.copy(defaultProviderId = id, fallbackProviderIds = it.ai.fallbackProviderIds - id)) }
    fun toggleFallbackProvider(id: String) = updateSettings { s ->
        val ai = s.ai
        s.copy(ai = ai.copy(fallbackProviderIds = if (id in ai.fallbackProviderIds) ai.fallbackProviderIds - id else if (id == ai.defaultProviderId) ai.fallbackProviderIds else ai.fallbackProviderIds + id))
    }

    suspend fun providerModels(id: String): List<String> = withContext(Dispatchers.IO) { gateway.provider(id)?.listModels() ?: emptyList() }

    /** Sends one tiny request to prove the key, URL and model work. Reports the real error otherwise. */
    fun testProvider(id: String) {
        val p = gateway.provider(id) ?: run { message = "Turn the provider on first."; return }
        message = "Testing ${p.config.label}…"
        viewModelScope.launch {
            message = runCatching { p.complete(p.config.model, "Reply with the single word OK.", listOf(Turn.User("ping")), emptyList()) }
                .fold({ "✓ ${p.config.label} works (${it.usage.inputTokens + it.usage.outputTokens} tokens used)." }, { "✗ ${p.config.label}: ${it.message}" })
        }
    }

    fun resetUsage() = update { it.copy(usage = emptyList()) }

    // ---- PDF viewer / editor ----
    fun closePdf(f: java.io.File) { if (pdfFile == f) { pdfFile = null; if (pdfIsTemp) f.delete() } }

    /** Opens a local PDF the user picked. The original is only read; edits go into a saved copy. */
    fun openPdfUri(uri: Uri) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { java.io.File(app.cacheDir, "pdf/${UUID.randomUUID()}.pdf").also { f -> f.parentFile?.mkdirs(); app.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { o -> i.copyTo(o) } } } } }
                .onSuccess { pdfIsTemp = true; pdfFile = it }.onFailure { message = "Couldn't open that PDF: ${it.message}" }
        }
    }

    /** PDFs a page would download open in the viewer instead (setting). Uses the tab's own cookies; the temp copy is deleted on close. */
    private fun openPdfFromUrl(url: String, ua: String, pid: String) {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) {
                val c = URL(url).openConnection() as HttpURLConnection; c.setRequestProperty("User-Agent", ua); engine.cookiesFor(pid, url)?.let { c.setRequestProperty("Cookie", it) }
                try { if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}"); java.io.File(app.cacheDir, "pdf/${UUID.randomUUID()}.pdf").also { f -> f.parentFile?.mkdirs(); c.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } } } } finally { c.disconnect() }
            } }.onSuccess { pdfIsTemp = true; pdfFile = it }.onFailure { message = "Couldn't open the PDF: ${it.message}" }
        }
    }

    // ---- shield settings ----
    fun updateShield(f: (ShieldSettings) -> ShieldSettings) { updateSettings { it.copy(shield = f(it.shield)) }; refreshShield() }
    fun siteShieldOn(host: String?) = host == null || host.lowercase() !in state.value.settings.shield.siteOff.map { it.lowercase() }
    fun toggleSiteShield(host: String) {
        val h = host.lowercase()
        updateShield { sh -> sh.copy(siteOff = if (h in sh.siteOff) sh.siteOff - h else sh.siteOff + h) }
        activeSession()?.reload()
    }

    // ---- filter lists (custom + auto-updating) ----
    private fun setLists(f: (List<FilterListRef>) -> List<FilterListRef>) {
        updateShield { it.copy(lists = f(it.lists)) }
        val lists = state.value.settings.shield.lists
        viewModelScope.launch(Dispatchers.IO) { filterManager.rebuild(lists) }
    }

    fun addFilterListUrl(name: String, url: String, category: String) {
        val ref = FilterListRef(newId(), name.ifBlank { url.substringAfter("://").substringBefore('/') }, url.trim(), category, true)
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { filterManager.fetch(ref) } }
                .onSuccess { r -> setLists { it + (r ?: ref) }; message = "Added “${ref.name}” (${(r ?: ref).hostCount} domains understood)." }
                .onFailure { message = "Couldn't fetch list: ${it.message}" }
        }
    }

    fun addFilterListText(name: String, text: String, category: String) {
        val ref = filterManager.addText(newId(), name.ifBlank { "Custom list" }, text, category)
        setLists { it + ref }
        message = "Added “${ref.name}”: ${ref.hostCount} domain rules understood (other rule types are ignored)."
    }

    fun updateFilterList(id: String) {
        val ref = state.value.settings.shield.lists.firstOrNull { it.id == id && it.url.isNotBlank() } ?: return
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { filterManager.fetch(ref) } }
                .onSuccess { r -> setLists { l -> l.map { if (it.id == id) (r ?: it) else it } } }
                .onFailure { message = "Couldn't update ${ref.name}: ${it.message}" }
        }
    }

    fun toggleFilterList(id: String) = setLists { l -> l.map { if (it.id == id) it.copy(enabled = !it.enabled) else it } }
    fun removeFilterList(id: String) { filterManager.delete(id); setLists { l -> l.filter { it.id != id } } }

    private fun autoUpdateLists() {
        val sh = _state.value.settings.shield
        if (!sh.autoUpdateLists) return
        val stale = sh.lists.filter { it.enabled && it.url.isNotBlank() && System.currentTimeMillis() - it.lastUpdated > 7 * 86_400_000L }
        if (stale.isEmpty()) return
        viewModelScope.launch {
            for (ref in stale) {
                runCatching { withContext(Dispatchers.IO) { filterManager.fetch(ref) } }.onSuccess { r -> if (r != null) setLists { l -> l.map { if (it.id == ref.id) r else it } } }
            }
        }
    }

    // ---- private browsing lock ----
    fun lockPrivate() {
        val priv = state.value.tabs.filter { it.isPrivate }
        if (priv.isEmpty()) return
        privateLocked = true
        priv.forEach { sessions[it.id]?.pause() }
    }

    fun unlockPrivate() {
        val a = authenticate
        if (a == null) { privateLocked = false; return }
        a("Unlock private tabs", "Confirm it's you to continue") { ok ->
            if (ok) { privateLocked = false; state.value.activeTabId?.let { sessions[it]?.resume() } } else message = "Private tabs stay locked."
        }
    }

    /** Closes every private tab, deletes the private Profile (cookies, storage, cache) and forgets private downloads. */
    fun clearAllPrivate() {
        state.value.tabs.filter { it.isPrivate }.map { it.id }.forEach(::closeTab)
        privatePerms.clear()
        downloads.clearPrivate()
        privateLocked = false
        message = "All private sessions cleared."
    }

    /** Called when the app leaves the foreground. */
    fun onAppBackgrounded() {
        if (state.value.settings.privateAutoLock) lockPrivate()
        lockVault()
        recapSaveJob?.cancel()
        val snap = recap
        viewModelScope.launch(Dispatchers.IO) { c.stateStore.saveRecap(snap) } // recap counters are flushed whenever the app leaves the screen
    }

    // ---- password manager ----
    fun lockVault() { credentials = null; vaultTimer?.cancel() }
    private fun touchVault() { vaultTimer?.cancel(); vaultTimer = viewModelScope.launch { delay(120_000); credentials = null } }

    /** Runs [op]; if the Keystore says the user must authenticate, prompts once and retries. */
    private fun <T> vaultOp(op: () -> T, done: (T) -> Unit) {
        vaultError = null
        try { done(op()) }
        catch (e: VaultLockedException) {
            val a = authenticate ?: run { vaultError = "Authentication isn't available on this device."; return }
            a("Unlock passwords", "Confirm it's you to use saved passwords") { ok ->
                if (!ok) vaultError = "Not unlocked."
                else try { done(op()) } catch (e2: VaultLockedException) { vaultError = "Still locked. Try again." } catch (e2: VaultUnavailableException) { vaultError = e2.message }
            }
        } catch (e: VaultUnavailableException) { vaultError = e.message }
    }

    fun unlockVault() = vaultOp({ vault.load() }) { credentials = it; touchVault() }

    fun saveCredential(cr: Credential) = vaultOp({
        val list = vault.load().toMutableList()
        val i = list.indexOfFirst { it.id == cr.id || (it.origin == cr.origin && it.username == cr.username) }
        val item = cr.copy(updated = now(), created = if (cr.created == 0L) now() else cr.created)
        if (i >= 0) list[i] = item.copy(id = list[i].id, created = list[i].created) else list.add(item)
        vault.save(list); list.toList()
    }) { credentials = it; touchVault(); message = "Saved." }

    fun deleteCredential(id: String) = vaultOp({ val l = vault.load().filter { it.id != id }; vault.save(l); l }) { credentials = it; touchVault() }

    fun wipeVault() { vault.wipe(); credentials = null; breachResult = null; message = "All saved passwords deleted." }

    fun acceptSavePrompt(neverForSite: Boolean) {
        val p = savePrompt ?: return
        savePrompt = null
        if (neverForSite) { AirTrafficControl.hostOf(p.origin)?.let { h -> updateSettings { it.copy(neverSavePasswords = it.neverSavePasswords + h) } }; return }
        saveCredential(Credential(newId(), p.origin, p.username, p.password))
    }
    fun dismissSavePrompt() { savePrompt = null }

    private fun originOf(url: String): String? = runCatching { java.net.URI(url).let { "${it.scheme}://${it.authority}" } }.getOrNull()?.takeIf { it.startsWith("http") }

    fun canFill(tab: Tab?): Boolean = tab != null && !tab.isPrivate && state.value.settings.passwordManager && !privateLocked &&
        originOf(tab.url)?.let { vault.hasCredentialFor(it) } == true

    /** Fills only on an HTTPS page whose origin exactly matches the saved login, after authentication. */
    fun fillCurrentPage() {
        val tab = state.value.activeTab ?: return
        val origin = originOf(tab.url) ?: return
        if (!tab.url.startsWith("https://")) { message = "Passwords are only filled on secure (HTTPS) pages."; return }
        vaultOp({ vault.load() }) { all ->
            credentials = all; touchVault()
            val m = all.filter { it.origin == origin }
            when { m.isEmpty() -> message = "No saved login for this site."; m.size == 1 -> fill(m[0]); else -> fillChoices = m }
        }
    }

    fun fill(cr: Credential) {
        fillChoices = emptyList()
        activeSession()?.fillCredential(cr.username, cr.password) { ok -> message = if (ok) "Filled." else "No login form found on this page." }
    }

    /** Breach check with k-anonymity: only the first 5 characters of each password's SHA-1 are sent (Have I Been Pwned range API). */
    fun checkBreaches() {
        val list = credentials ?: run { message = "Unlock the vault first."; return }
        viewModelScope.launch {
            breachResult = runCatching {
                withContext(Dispatchers.IO) {
                    val n = list.count { cr -> pwned(cr.password) }
                    "$n of ${list.size} saved passwords appear in known data breaches."
                }
            }.getOrElse { "Breach check failed: ${it.message}" }
        }
    }

    private fun pwned(pw: String): Boolean {
        val h = PasswordTools.sha1(pw)
        val conn = URL("https://api.pwnedpasswords.com/range/${h.take(5)}").openConnection() as HttpURLConnection
        conn.setRequestProperty("Add-Padding", "true"); conn.connectTimeout = 8000; conn.readTimeout = 8000
        try {
            return conn.inputStream.bufferedReader().useLines { lines -> lines.any { it.startsWith(h.drop(5), ignoreCase = true) && (it.substringAfter(':').trim().toIntOrNull() ?: 0) > 0 } }
        } finally { conn.disconnect() }
    }

    fun exportPasswords(passphrase: String): String? {
        val list = credentials ?: return null
        val csv = PasswordTools.toCsv(list)
        return if (passphrase.isBlank()) csv else Sync.encrypt(csv, passphrase)
    }

    fun importPasswords(text: String, passphrase: String): Boolean {
        val csv = runCatching { if (Sync.isEncrypted(text)) Sync.decrypt(text, passphrase) else text }.getOrNull() ?: run { message = "Wrong passphrase."; return false }
        val incoming = PasswordTools.fromCsv(csv)
        if (incoming.isEmpty()) { message = "No passwords found in that file."; return false }
        vaultOp({
            val list = vault.load().toMutableList()
            incoming.forEach { n -> if (list.none { it.origin == n.origin && it.username == n.username }) list.add(n) }
            vault.save(list); list.toList()
        }) { credentials = it; touchVault(); message = "Imported ${incoming.size} login(s)." }
        return true
    }

    // ---- security check ----
    fun securityCheck(): List<CheckItem> {
        val creds = credentials
        return SecurityCheck.run(app, engine, state.value, vault.exists(), creds?.count { PasswordTools.isWeak(it.password) }, creds?.let { PasswordTools.reused(it).size }, breachResult)
    }

    fun extensionsWithAccess(url: String): List<InstalledExtension> = state.value.extensions.filter { e ->
        e.enabled && e.granted && e.allowedPatterns.any { p -> MatchPattern.toRegex(p)?.let { Regex(it).matches(url) } == true }
    }

    // ---- hardware keyboard shortcuts (Ctrl + key) ----
    fun onShortcut(e: KeyEvent): Boolean {
        if (e.action != KeyEvent.ACTION_DOWN) return false
        if (e.isAltPressed && !e.isCtrlPressed) {
            return when (e.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { back(); true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { forward(); true }
                else -> false
            }
        }
        if (!e.isCtrlPressed) {
            if (e.keyCode == KeyEvent.KEYCODE_ESCAPE && (shortcutsOpen || commandBarOpen || findOpen || manage != null || reader != null || tabSwitcherOpen)) {
                shortcutsOpen = false; commandBarOpen = false; findOpen = false; manage = null; reader = null; tabSwitcherOpen = false; return true
            }
            return false
        }
        val shift = e.isShiftPressed
        if (state.value.settings.features.keyboardShortcuts) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_D -> if (e.isAltPressed) { state.value.activeTabId?.let { duplicateTab(it) }; return true }
                KeyEvent.KEYCODE_R -> if (shift) { reloadWithoutBlocking(); return true }
                KeyEvent.KEYCODE_E -> { captureThumbs(); tabSwitcherOpen = true; return true }
                KeyEvent.KEYCODE_H -> { manage = ManageSection.History; return true }
                KeyEvent.KEYCODE_SLASH -> { shortcutsOpen = !shortcutsOpen; return true }
                KeyEvent.KEYCODE_S -> if (shift) { summarisePageNow(); return true }
                KeyEvent.KEYCODE_Y -> if (shift) { recapJump = "weekly"; manage = ManageSection.Recap; return true }
                KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS -> { updateSettings { it.copy(defaultZoom = (it.defaultZoom + 10).coerceAtMost(300)) }; return true }
                KeyEvent.KEYCODE_MINUS -> { updateSettings { it.copy(defaultZoom = (it.defaultZoom - 10).coerceAtLeast(50)) }; return true }
                KeyEvent.KEYCODE_0 -> { updateSettings { it.copy(defaultZoom = 100) }; return true }
            }
        }
        return when (e.keyCode) {
            KeyEvent.KEYCODE_T -> { if (shift) reopenClosed() else newTab(); true }
            KeyEvent.KEYCODE_N -> { if (shift) openPrivateWindow(); shift }
            KeyEvent.KEYCODE_W -> { state.value.activeTabId?.let(::closeTab); true }
            KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_K -> { commandBarOpen = true; true }
            KeyEvent.KEYCODE_R -> { reload(); true }
            KeyEvent.KEYCODE_F -> { findOpen = true; true }
            KeyEvent.KEYCODE_G -> { if (shift) geminiOpen = !geminiOpen; shift }
            KeyEvent.KEYCODE_D -> { toggleBookmark(); true }
            KeyEvent.KEYCODE_B -> { if (shift) sidebarVisible = !sidebarVisible; shift }
            KeyEvent.KEYCODE_J -> { manage = ManageSection.AgentCentre; true }
            KeyEvent.KEYCODE_COMMA -> { manage = ManageSection.Spaces; true }
            KeyEvent.KEYCODE_TAB -> { captureThumbs(); tabSwitcherOpen = true; true }
            else -> false
        }
    }

    override fun onCleared() {
        sessions.values.forEach { it.destroy() }
        sessions.clear()
    }

    companion object {
        private const val MAX_LIVE = 6
        private const val THUMB_W = 360
        private const val HISTORY_CAP = 5000
        private const val PAGE_COLOR_JS = "(function(){try{var m=document.querySelector('meta[name=\"theme-color\"]');var c=m&&m.content;var t=function(x){return !x||x==='transparent'||x==='rgba(0, 0, 0, 0)'};if(t(c)){c=getComputedStyle(document.body||document.documentElement).backgroundColor}if(t(c)){c=getComputedStyle(document.documentElement).backgroundColor}return t(c)?'':c}catch(e){return ''}})()"
        private const val PAGE_JS = "(function(){return document.body?document.body.innerText:''})()"
        private const val SELECTION_JS = "(function(){return window.getSelection?window.getSelection().toString():''})()"
    }
}


private const val WRITE_FIELD_JS = "(function(){var e=document.activeElement;if(!e||e.type==='password')return '';var t='';if(e.value!==undefined){var s=e.selectionStart,n=e.selectionEnd;t=(s!=null&&n!=null&&s!==n)?e.value.substring(s,n):e.value;}else if(e.isContentEditable){var g=window.getSelection();t=(g&&g.toString())||e.innerText;}return t||'';})()"


/** Google Docs: once you start typing, the toolbars go away and only the page is left. A small button brings them back. */
private const val DOCS_FOCUS_JS = "(function(){if(window.__tbDocs)return;window.__tbDocs=true;var css=document.createElement('style');document.head.appendChild(css);var btn=document.createElement('div');btn.textContent='\\u2630';btn.style.cssText='position:fixed;top:6px;right:6px;z-index:2147483647;background:rgba(32,33,36,.72);color:#fff;font:600 18px sans-serif;padding:8px 12px;border-radius:18px;display:none';document.documentElement.appendChild(btn);var hidden=false;function post(m){try{__tbShield.postMessage('docs|'+m);}catch(e){}}function hide(h){if(h===hidden)return;hidden=h;css.textContent=h?'#docs-chrome,#docs-header,#docs-toolbar-wrapper,#docs-menubars,#docs-titlebar-container,.docs-ruler-container,#docs-branding-container{display:none!important}.kix-appview-editor{top:0!important}':'';btn.style.display=h?'block':'none';setTimeout(function(){window.dispatchEvent(new Event('resize'));},60);post(h?'typing':'idle');}btn.addEventListener('click',function(){hide(false);});function onKey(e){if(e.ctrlKey||e.metaKey||e.altKey)return;var k=e.key;if(k&&(k.length===1||k==='Enter'||k==='Backspace'||k==='Delete'||k==='Process'||k==='Unidentified'))hide(true);}function wire(){var f=document.querySelector('.docs-texteventtarget-iframe');if(f&&f.contentDocument&&!f.__tb){f.__tb=1;['keydown','beforeinput','input'].forEach(function(t){f.contentDocument.addEventListener(t,function(e){if(t==='keydown')onKey(e);else hide(true);},true);});}}setInterval(wire,1500);wire();document.addEventListener('keydown',onKey,true);})()"
