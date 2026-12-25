package com.thebrowser.core

import com.thebrowser.core.features.*
import com.thebrowser.core.model.*
import com.thebrowser.core.util.BrowserImportResult
import org.junit.Assert.*
import org.junit.Test

class FeatureTests {
    private fun tab(id: String, url: String, title: String = "", active: Long = 0, hidden: Boolean = false) = Tab(id, "space-home", url, title, lastActive = active, hidden = hidden)

    // ---- tabs ----
    @Test fun tabSwitcherSearchSortAndHidden() {
        val tabs = listOf(tab("1", "https://www.dawn.com/x", "Dawn", 10), tab("2", "https://github.com/a", "Repo", 30), tab("3", "https://bbc.com", "BBC", 20), tab("4", "https://secret.com", "Hid", 99, hidden = true))
        assertEquals(listOf("2", "3", "1"), TabSwitcher.visible(tabs, "", "recent").map { it.id })
        assertEquals(listOf("BBC", "Dawn", "Repo"), TabSwitcher.visible(tabs, "", "title").map { it.displayTitle })
        assertEquals(listOf("bbc.com", "dawn.com", "github.com"), TabSwitcher.visible(tabs, "", "domain").map { TabSwitcher.domainOf(it) })
        assertEquals(listOf("1"), TabSwitcher.visible(tabs, "dawn", "recent").map { it.id })
        assertEquals(listOf("2"), TabSwitcher.visible(tabs, "github.com/a", "recent").map { it.id })
    }

    @Test fun duplicateGetsNewIdAndIsNotPinned() {
        val d = TabSwitcher.duplicate(Tab("1", "s", "https://a.com", "A", pinned = true, favourite = true), "2", 5)
        assertEquals("2", d.id); assertFalse(d.pinned); assertFalse(d.favourite); assertEquals("https://a.com", d.url); assertEquals(5L, d.lastActive)
    }

    @Test fun multiSelectAndKeyboardNavigation() {
        val sel = TabSwitcher.Selection().toggle("a").toggle("b").toggle("a")
        assertEquals(setOf("b"), sel.ids); assertTrue(sel.active)
        assertEquals(setOf("b"), sel.retain(listOf(tab("b", "x"), tab("c", "y"))).ids); assertTrue(sel.retain(emptyList()).ids.isEmpty())
        assertEquals(1, TabSwitcher.move(0, TabSwitcher.Key.Right, 5, 2)); assertEquals(2, TabSwitcher.move(0, TabSwitcher.Key.Down, 5, 2))
        assertEquals(4, TabSwitcher.move(4, TabSwitcher.Key.Down, 5, 2)); assertEquals(0, TabSwitcher.move(0, TabSwitcher.Key.Left, 5, 2))
        assertEquals(4, TabSwitcher.move(1, TabSwitcher.Key.End, 5, 2)); assertEquals(-1, TabSwitcher.move(0, TabSwitcher.Key.Right, 0, 2))
        assertEquals(2, TabSwitcher.columnsFor(360)); assertEquals(3, TabSwitcher.columnsFor(700)); assertEquals(5, TabSwitcher.columnsFor(1300))
    }

    // ---- layout ----
    @Test fun layoutUsesWindowSizeAndFoldNotDeviceModels() {
        assertEquals(LayoutMode.Phone, WindowLayout.mode(400, false, false, true))
        assertEquals(LayoutMode.Tablet, WindowLayout.mode(700, false, false, true))
        assertEquals(LayoutMode.Desktop, WindowLayout.mode(700, true, true, true))       // unfolded foldable → desktop-style
        assertEquals(LayoutMode.Tablet, WindowLayout.mode(700, true, true, false))       // user turned it off
        assertEquals(LayoutMode.Desktop, WindowLayout.mode(1100, false, false, false))
        assertEquals(Posture.TableTop, WindowLayout.posture(true, false, true)); assertEquals(Posture.Book, WindowLayout.posture(true, false, false)); assertEquals(Posture.Flat, WindowLayout.posture(false, false, false))
        assertTrue(WindowLayout.primaryControlsOnRight(false)); assertFalse(WindowLayout.primaryControlsOnRight(true))
    }

    // ---- search ----
    @Test fun siteSearchShortcutsResolveAndValidate() {
        val l = SiteSearch.defaults
        assertEquals("https://www.youtube.com/results?search_query=cats%20and%20dogs", SiteSearch.resolve("yt cats and dogs", l))
        assertNull(SiteSearch.resolve("yt", l)); assertNull(SiteSearch.resolve("zz cats", l))
        val added = SiteSearch.add(l, SiteSearchShortcut("DDG", "DuckDuckGo", "https://duckduckgo.com/?q=%s"))
        assertEquals("https://duckduckgo.com/?q=a%26b", SiteSearch.resolve("ddg a&b", added))
        assertEquals(l.size, SiteSearch.add(l, SiteSearchShortcut("bad word", "X", "https://x.com/%s")).size)
        assertEquals(l.size, SiteSearch.add(l, SiteSearchShortcut("x", "X", "javascript:alert(%s)")).size)
    }

    @Test fun doubleTapSpaceArmsOnlyAKnownKeyword() {
        val l = SiteSearch.defaults
        assertEquals("yt ", SiteSearch.armOnDoubleSpace("yt  ", l)!!.second); assertNull(SiteSearch.armOnDoubleSpace("yt ", l)); assertNull(SiteSearch.armOnDoubleSpace("hello  ", l)); assertNull(SiteSearch.armOnDoubleSpace("yt cats  ", l))
        assertTrue(SiteSearch.isDoubleTap(1000, 1300)); assertFalse(SiteSearch.isDoubleTap(1000, 2000)); assertFalse(SiteSearch.isDoubleTap(0, 100))
    }

    @Test fun shortcutTableHasNoDuplicatesAndMatches() {
        assertTrue(Shortcuts.duplicates().toString(), Shortcuts.duplicates().isEmpty())
        assertEquals("new_tab", Shortcuts.match("T", true, false, false)!!.id); assertEquals("reopen_tab", Shortcuts.match("t", true, true, false)!!.id)
        assertEquals("reload_unblocked", Shortcuts.match("r", true, true, false)!!.id); assertNull(Shortcuts.match("q", true, false, false))
        assertTrue(Shortcuts.grouped().keys.containsAll(listOf("Tabs", "Navigation", "Page", "Hydrogen")))
    }

    // ---- website appearance ----
    @Test fun appearanceCssIsEmptyWhenDefaultAndValidatesInput() {
        assertEquals("", SiteAppearanceCss.css(SiteAppearance()))
        val css = SiteAppearanceCss.css(SiteAppearance(fontFamily = "Georgia", fontScalePercent = 130, backgroundColor = "#101010", textColor = "#EEEEEE"))
        assertTrue(css.contains("font-family:Georgia")); assertTrue(css.contains("130%")); assertTrue(css.contains("#101010")); assertTrue(css.contains("#EEEEEE"))
        val hostile = SiteAppearanceCss.css(SiteAppearance(fontFamily = "x;} body{display:none", backgroundColor = "red;}", textColor = "url(javascript:1)"))
        assertFalse(hostile.contains("display:none")); assertFalse(hostile.contains("javascript")); assertEquals("", hostile)
    }

    @Test fun darkPagesKeepMediaColours() {
        val css = SiteAppearanceCss.css(SiteAppearance(darkPage = true))
        assertTrue(css.contains("invert(1)")); assertTrue(css.contains("img,picture,video"))     // media inverted back
        val custom = SiteAppearanceCss.css(SiteAppearance(darkPage = true, backgroundColor = "#000000", textColor = "#ffffff"))
        assertFalse(custom.contains("invert"))
    }

    @Test fun perSiteAppearanceOverridesGlobalAndResets() {
        var f = FeatureSettings(globalAppearance = SiteAppearance(fontFamily = "Georgia", fontScalePercent = 120, backgroundColor = "#111111"))
        f = SiteAppearanceCss.setForSite(f, "www.Dawn.com", SiteAppearance(fontFamily = "Verdana", minFontPx = 14))
        val eff = SiteAppearanceCss.forHost(f, "dawn.com")
        assertEquals("Verdana", eff.fontFamily); assertEquals(120, eff.fontScalePercent); assertEquals(14, eff.minFontPx); assertEquals("#111111", eff.backgroundColor)
        assertEquals("Georgia", SiteAppearanceCss.forHost(f, "bbc.com").fontFamily)
        assertTrue(SiteAppearanceCss.reset(f, "dawn.com").siteAppearance.isEmpty()); assertTrue(SiteAppearanceCss.reset(f, null).globalAppearance.isDefault)
        assertTrue(SiteAppearanceCss.removeJs().contains("remove()")); assertEquals(14, SiteAppearanceCss.engineMinFont(eff))
    }

    // ---- privacy ----
    @Test fun privateTabsNeverRecordHistoryOrBookmarks() {
        val f = FeatureSettings()
        assertFalse(PrivacyRules.mayRecordHistory(f, true, "dawn.com")); assertTrue(PrivacyRules.mayRecordHistory(f, false, "dawn.com"))
        assertFalse(PrivacyRules.mayAddBookmark(f, true))
        assertFalse(PrivacyRules.mayRecordHistory(f.copy(disableHistory = true), false, "dawn.com")); assertTrue(PrivacyRules.mayAddBookmark(f.copy(disableHistory = true), false))
        assertFalse(PrivacyRules.mayAddBookmark(f.copy(disableBookmarks = true), false)); assertTrue(PrivacyRules.mayRecordHistory(f.copy(disableBookmarks = true), false, "dawn.com"))
    }

    @Test fun adultSitesStayOutOfHistoryWithoutCatchingInnocentNames() {
        assertTrue(PrivacyRules.isAdultHost("www.pornhub.com")); assertTrue(PrivacyRules.isAdultHost("example.xxx")); assertTrue(PrivacyRules.isAdultHost("cheap-porn-site.net"))
        assertFalse(PrivacyRules.isAdultHost("essex.ac.uk")); assertFalse(PrivacyRules.isAdultHost("sussex.edu")); assertFalse(PrivacyRules.isAdultHost("scunthorpe.gov.uk")); assertFalse(PrivacyRules.isAdultHost("dawn.com"))
        assertFalse(PrivacyRules.mayRecordHistory(FeatureSettings(), false, "xvideos.com")); assertTrue(PrivacyRules.mayRecordHistory(FeatureSettings(excludeAdultFromHistory = false), false, "xvideos.com"))
    }

    @Test fun alwaysPrivateAndPrivateSpaces() {
        assertTrue(PrivacyRules.newTabIsPrivate(FeatureSettings(alwaysPrivate = true), false, "home"))
        assertTrue(PrivacyRules.newTabIsPrivate(FeatureSettings(privateSpaceIds = listOf("p")), false, "p")); assertFalse(PrivacyRules.newTabIsPrivate(FeatureSettings(privateSpaceIds = listOf("p")), false, "home"))
        assertFalse(PrivacyRules.spaceIsSyncable(FeatureSettings(privateSpaceIds = listOf("p")), "p"))
    }

    // ---- blocking ----
    @Test fun perSiteBlockingOverridesAndReloadWithoutBlocking() {
        val g = EffectiveBlocking(trackers = true, ads = true, cookieBanners = false, popups = true, scripts = false, thirdPartyCookies = false, off = false)
        assertEquals(g, SiteBlocking.effective(g, null))
        val e = SiteBlocking.effective(g, SiteControls(blockAds = false, blockCookieBanners = true))
        assertFalse(e.ads); assertTrue(e.cookieBanners); assertTrue(e.trackers)
        assertTrue(SiteBlocking.effective(g, SiteControls(protectionOff = true)).off)
        val once = SiteBlocking.withoutBlocking(g); assertFalse(once.trackers); assertFalse(once.ads); assertTrue(g.trackers)   // global untouched
        var f = SiteBlocking.update(FeatureSettings(), "www.a.com", { it.copy(blockAds = false) })
        assertEquals(false, f.siteControls["a.com"]!!.blockAds)
        f = SiteBlocking.update(f, "a.com", { it.copy(blockAds = null) }); assertTrue(f.siteControls.isEmpty())
        val c = SiteBlocking.setPermission(SiteControls(), "camera", "block"); assertEquals("block", c.permissionOverrides["camera"]); assertTrue(SiteBlocking.setPermission(c, "camera", "ask").permissionOverrides.isEmpty())
    }

    // ---- reader & media ----
    @Test fun playbackSpeedsAndReaderThemes() {
        assertEquals(1.25f, PlaybackSpeed.next(1f), 0.001f); assertEquals(0.5f, PlaybackSpeed.next(2f), 0.001f); assertEquals(1.5f, PlaybackSpeed.clamp(1.4f), 0.001f)
        assertEquals("1×", PlaybackSpeed.label(1f)); assertEquals("1.25×", PlaybackSpeed.label(1.25f)); assertTrue(PlaybackSpeed.js(2f).contains("playbackRate=2.0"))
        assertEquals("night", ReaderStyle.nextTheme("dark")); assertEquals("light", ReaderStyle.nextTheme("night")); assertEquals("#000000", ReaderStyle.colours("night").first)
        assertTrue(ReaderStyle.fontCss("mono").contains("monospace")); assertTrue(ReaderStyle.justifyCss(true).contains("justify")); assertEquals("", ReaderStyle.justifyCss(false))
    }

    @Test fun miniPlayerParsesPageReports() {
        val raw = "{\"p\":true,\"t\":\"Cats & dogs\",\"s\":1.5,\"c\":30,\"d\":120}"
        val m = MiniPlayer.parse(raw)!!
        assertTrue(m.playing); assertEquals("Cats & dogs", m.title); assertEquals(1.5f, m.speed, 0.001f); assertEquals(0.25f, m.fraction, 0.001f)
        val wrapped = MiniPlayer.parse("\"" + raw.replace("\"", "\\\"") + "\"")!!     // evaluateJavascript wraps the string in quotes
        assertEquals(120.0, wrapped.duration, 0.001)
        assertNull(MiniPlayer.parse("")); assertNull(MiniPlayer.parse("null")); assertNull(MiniPlayer.parse("\"\"")); assertNull(MiniPlayer.parse(null))
        assertTrue(MiniPlayer.seekJs(-10).contains("(-10)")); assertTrue(MiniPlayer.TOGGLE_JS.contains("pause"))
    }

    @Test fun appLinksAndSharing() {
        assertEquals(AppLinks.Decision.Ask, AppLinks.decision("ask")); assertEquals(AppLinks.Decision.OpenInApp, AppLinks.effective("stay_in_browser", mapOf("youtube.com" to "open_in_app"), "www.youtube.com"))
        assertEquals("https://a.com/x", AppLinks.firstLink("look (https://a.com/x), nice")); assertNull(AppLinks.firstLink("no link")); assertEquals("T\nhttps://a.com", AppLinks.shareText("T", "https://a.com"))
    }

    // ---- shared sync ----
    private fun doc(dev: String, vararg b: SharedSync.SBookmark, settings: Map<String, SharedSync.SSetting> = emptyMap(), spaces: List<SharedSync.SSpace> = emptyList()) = SharedSync.Doc(deviceId = dev, generatedAt = 100, bookmarks = b.toList(), spaces = spaces, settings = settings)
    private fun bm(id: String, url: String, t: Long, title: String = "T", folder: String = "", del: Boolean = false) = SharedSync.SBookmark(id, url, title, folder, false, t, del)

    @Test fun mergeNewestChangeWinsAndReportsConflicts() {
        val r = SharedSync.merge(doc("a", bm("1", "https://x.com", 10, "Old")), doc("b", bm("1", "https://x.com", 20, "New"), bm("2", "https://y.com", 5)))
        assertEquals(setOf("New", "T"), r.doc.bookmarks.map { it.title }.toSet()); assertEquals(1, r.conflicts.size); assertEquals("remote", r.conflicts[0].winner)
        val same = SharedSync.merge(doc("a", bm("1", "https://x.com", 10, "L")), doc("b", bm("1", "https://x.com", 10, "R")))
        assertEquals("R", same.doc.bookmarks.single().title); assertEquals(1, same.conflicts.size)
        val swap = SharedSync.merge(doc("b", bm("1", "https://x.com", 10, "R")), doc("a", bm("1", "https://x.com", 10, "L")))
        assertEquals("R", swap.doc.bookmarks.single().title)    // both devices converge on the same winner
    }

    @Test fun mergePreventsDuplicatesAndIsIdempotent() {
        val a = doc("a", bm("1", "https://www.x.com/", 10), bm("2", "http://x.com", 12))
        val r = SharedSync.merge(a, doc("b", bm("3", "https://x.com", 9)))
        assertEquals(1, r.doc.bookmarks.size); assertEquals(2, r.duplicatesRemoved); assertEquals("2", r.doc.bookmarks.single().id)
        assertEquals(r.doc.bookmarks, SharedSync.merge(r.doc, r.doc).doc.bookmarks)
        assertEquals(2, SharedSync.merge(doc("a", bm("1", "https://x.com", 1, folder = "A")), doc("b", bm("2", "https://x.com", 1, folder = "B"))).doc.bookmarks.size)
    }

    @Test fun settingsMergeAndApply() {
        val r = SharedSync.merge(doc("a", settings = mapOf("themeMode" to SharedSync.SSetting("dark", 5))), doc("b", settings = mapOf("themeMode" to SharedSync.SSetting("light", 9), "defaultZoom" to SharedSync.SSetting("120", 1), "madeUpByNewerMac" to SharedSync.SSetting("x", 1))))
        assertEquals("light", r.doc.settings["themeMode"]!!.value)
        val st = SharedSync.apply(BrowserState(), r.doc, FeatureSettings())
        assertEquals("light", st.settings.themeMode); assertEquals(120, st.settings.defaultZoom)
        assertEquals("system", SharedSync.apply(BrowserState(), r.doc, FeatureSettings(syncSettings = false)).settings.themeMode)
        assertEquals(100, SharedSync.apply(BrowserState(), doc("b", settings = mapOf("defaultZoom" to SharedSync.SSetting("9999", 1))), FeatureSettings()).settings.defaultZoom)
    }

    @Test fun exportSkipsPrivateSpacesAndRespectsToggles() {
        val s = BrowserState(spaces = listOf(Space("home", "Home", 1, "🏠"), Space("p", "Secret", 2, "🔒")), bookmarks = listOf(Bookmark("b1", DEFAULT_PROFILE_ID, "https://a.com", "A")))
        val f = FeatureSettings(privateSpaceIds = listOf("p"))
        val (doc, ledger) = SharedSync.export(s, f, SharedSync.Ledger(), "dev", 1000)
        assertEquals(listOf("home"), doc.spaces.map { it.id }); assertEquals(1, doc.bookmarks.size); assertTrue(doc.settings.keys.all { it in SharedSync.compatibleSettings })
        val (doc2, _) = SharedSync.export(s, f, ledger, "dev", 5000)
        assertEquals(1000L, doc2.bookmarks.single().updated)    // unchanged content keeps its timestamp
        val (doc3, _) = SharedSync.export(s.copy(bookmarks = listOf(Bookmark("b1", DEFAULT_PROFILE_ID, "https://a.com", "Renamed"))), f, ledger, "dev", 7000)
        assertEquals(7000L, doc3.bookmarks.single().updated)
        assertTrue(SharedSync.export(s, f.copy(syncBookmarks = false, syncSpaces = false, syncSettings = false), ledger, "dev", 1).first.let { it.bookmarks.isEmpty() && it.spaces.isEmpty() && it.settings.isEmpty() })
    }

    @Test fun applyAddsRemovesAndNeverDuplicates() {
        val s = BrowserState(bookmarks = listOf(Bookmark("local", DEFAULT_PROFILE_ID, "https://x.com", "X")))
        val out = SharedSync.apply(s, doc("b", bm("r1", "https://www.x.com/", 5), bm("r2", "https://new.com", 5), bm("local-gone", "https://gone.com", 9, del = true)), FeatureSettings())
        assertEquals(setOf("https://x.com", "https://new.com"), out.bookmarks.map { it.url }.toSet())
        val removed = SharedSync.apply(out, doc("b", bm("local", "https://x.com", 9, del = true)), FeatureSettings())
        assertEquals(listOf("https://new.com"), removed.bookmarks.map { it.url })
    }

    // ---- import ----
    @Test fun importPreviewFindsDuplicatesAndCleanupNeverTouchesPasswords() {
        val existing = listOf(Bookmark("1", DEFAULT_PROFILE_ID, "https://x.com", "X", "News"))
        val r = BrowserImportResult(bookmarks = listOf(Bookmark("a", DEFAULT_PROFILE_ID, "http://www.x.com/", "X", "News"), Bookmark("b", DEFAULT_PROFILE_ID, "https://y.com", "Y", "Tech"), Bookmark("c", DEFAULT_PROFILE_ID, "https://y.com", "Y again", "Tech")))
        val p = ImportTools.preview(r, existing, emptySet())
        assertEquals(1, p.newBookmarks.size); assertEquals(2, p.duplicateBookmarks.size); assertEquals(listOf("News", "Tech"), p.folders)
        assertEquals(1, ImportTools.newSpaces(listOf(Space("a", "Work", 1, "w"), Space("b", "home", 1, "h")), listOf(Space("x", "Home", 1, "🏠"))).size)
        assertFalse(ImportTools.cleanable().any { !it.safe }); assertFalse(ImportTools.cleanable().contains(ImportTools.Storage.SavedPasswords))
        assertEquals(listOf(ImportTools.Storage.WebCache), ImportTools.sanitise(listOf(ImportTools.Storage.WebCache, ImportTools.Storage.SavedPasswords, ImportTools.Storage.Passkeys)))
    }

    @Test fun homeMenuDefaultsAddRemoveAndReorder() {
        assertEquals(HomeMenu.existing, HomeMenu.included(null)); assertEquals(HomeMenu.added + HomeMenu.settingsPages, HomeMenu.available(HomeMenu.included(null)))
        var l = HomeMenu.included(null)
        l = HomeMenu.add(l, "notes"); assertEquals("notes", l.last()); assertEquals(l, HomeMenu.add(l, "notes"))
        assertEquals(l, HomeMenu.add(l, "not_an_option")); assertFalse("notes" in HomeMenu.available(l))
        l = HomeMenu.remove(l, "downloads"); assertTrue("downloads" in HomeMenu.available(l))
        val moved = HomeMenu.move(listOf("a", "b", "c"), 0, 2); assertEquals(listOf("b", "c", "a"), moved)
        assertEquals(listOf("a", "b", "c"), HomeMenu.move(listOf("a", "b", "c"), 1, 1)); assertEquals(listOf("c", "a", "b"), HomeMenu.move(listOf("a", "b", "c"), 2, -5))
        assertEquals(listOf("settings", "notes"), HomeMenu.included(listOf("settings", "gone_in_an_update", "notes", "settings")))   // unknown dropped, repeats dropped
        assertEquals(1, HomeMenu.rowsCrossed(70f, 56f)); assertEquals(-1, HomeMenu.rowsCrossed(-60f, 56f)); assertEquals(0, HomeMenu.rowsCrossed(30f, 56f))
        assertTrue(HomeMenu.catalogue.toSet().size == HomeMenu.catalogue.size)
    }

    @Test fun iconRenameAndColourTag() {
        var f = FeatureSettings()
        assertEquals("Teal Glitter", IconLabels.name(f, "IconTealGlitter", "Teal Glitter"))
        f = IconLabels.rename(f, "IconTealGlitter", "  Work  "); assertEquals("Work", IconLabels.name(f, "IconTealGlitter", "Teal Glitter"))
        f = IconLabels.recolour(f, "IconTealGlitter", "#1e9e55"); assertEquals("#1E9E55", f.iconColours["IconTealGlitter"])
        assertEquals(f, IconLabels.recolour(f, "IconTealGlitter", "red;}"))                // an invalid colour is ignored and the old one is kept
        f = IconLabels.rename(f, "IconTealGlitter", "   "); assertEquals("Teal Glitter", IconLabels.name(f, "IconTealGlitter", "Teal Glitter"))
        assertTrue(IconLabels.reset(f, "IconTealGlitter").iconColours.isEmpty())
    }

    @Test fun oldSavedStateStillLoadsDefaults() {
        val f = FeatureSettings(); assertEquals("grid", f.tabSwitcherView); assertFalse(f.alwaysPrivate); assertTrue(f.excludeAdultFromHistory); assertEquals(5, f.siteSearchShortcuts.size)
        assertEquals(FeatureSettings(), Settings().features)
    }
}
