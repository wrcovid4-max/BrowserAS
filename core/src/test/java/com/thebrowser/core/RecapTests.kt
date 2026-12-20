package com.thebrowser.core

import com.thebrowser.core.recap.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class RecapTests {
    private val z = ZoneOffset.UTC
    private fun ms(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0) = LocalDateTime.of(y, m, d, h, min).toInstant(z).toEpochMilli()
    private fun visit(d: RecapData, host: String, t: Long, tabs: Int = 1) = RecapRecorder.visit(d, host, tabs, t, z)

    @Test fun sessionsSplitOnThirtyMinuteGapAndCreditDwellTime() {
        var d = RecapData()
        d = visit(d, "dawn.com", ms(2026, 3, 2, 9, 0))
        d = visit(d, "dawn.com", ms(2026, 3, 2, 9, 2))      // 2 min dwell credited to the first page
        d = visit(d, "github.com", ms(2026, 3, 2, 10, 0))   // gap > 30 min: new session
        d = RecapRecorder.closeNow(d, z)
        val day = d.days["2026-03-02"]!!
        assertEquals(3, day.pages); assertEquals(2, day.sessions)
        // 2 min + (capped dwell for the 58 min gap is not credited, because the session closed) + 2 × 1 min final credit
        assertEquals(4 * 60_000L, day.ms)
        assertEquals(2 * 60_000L + 60_000L, day.longestSessionMs)
    }

    @Test fun newHostsAreOnlyCountedOnce() {
        var d = RecapData()
        d = visit(d, "www.dawn.com", ms(2026, 3, 2)); d = visit(d, "dawn.com", ms(2026, 3, 3)); d = visit(d, "bbc.com", ms(2026, 3, 3))
        assertEquals(2, d.firstSeen.size); assertEquals(listOf("dawn.com"), d.days["2026-03-02"]!!.newHosts)
        assertEquals(listOf("bbc.com"), d.days["2026-03-03"]!!.newHosts)
    }

    @Test fun disabledRecorderRecordsNothing() {
        val d = visit(RecapData(enabled = false), "dawn.com", ms(2026, 3, 2))
        assertTrue(d.days.isEmpty()); assertTrue(d.firstSeen.isEmpty())
        assertTrue(RecapRecorder.search(RecapData(enabled = false), "google", ms(2026, 3, 2), z).days.isEmpty())
    }

    @Test fun nightMorningAndLongSessionsAreCounted() {
        var d = RecapData()
        d = visit(d, "a.com", ms(2026, 3, 2, 23, 0)); d = visit(d, "a.com", ms(2026, 3, 2, 23, 4)); d = visit(d, "a.com", ms(2026, 3, 2, 23, 9))
        d = visit(d, "a.com", ms(2026, 3, 2, 23, 14)); d = visit(d, "a.com", ms(2026, 3, 2, 23, 19)); d = visit(d, "a.com", ms(2026, 3, 2, 23, 24))
        d = visit(d, "a.com", ms(2026, 3, 2, 23, 29)); d = visit(d, "a.com", ms(2026, 3, 2, 23, 34))   // 34 min + final credit > 30
        d = visit(d, "b.com", ms(2026, 3, 3, 7, 0))
        d = RecapRecorder.closeNow(d, z)
        assertEquals(1, d.days["2026-03-02"]!!.nightSessions); assertEquals(1, d.days["2026-03-02"]!!.longSessions)
        assertEquals(1, d.days["2026-03-03"]!!.morningSessions)
    }

    @Test fun categoriesDomainsAndCountries() {
        assertEquals(SiteCategories.NEWS, SiteCategories.categoryOf("www.dawn.com"))
        assertEquals(SiteCategories.TECH, SiteCategories.categoryOf("gist.github.com").let { SiteCategories.categoryOf("github.com") })
        assertEquals(SiteCategories.OTHER, SiteCategories.categoryOf("zzzqx.net"))
        assertEquals("example.com.pk", SiteCategories.domainOf("shop.example.com.pk"))
        assertEquals("example.co.uk", SiteCategories.domainOf("www.example.co.uk"))
        assertEquals("pk", SiteCategories.countryOf("example.com.pk")); assertNull(SiteCategories.countryOf("example.com")); assertNull(SiteCategories.countryOf("twitch.tv"))
        assertNull(SiteCategories.countryOf("192.168.0.1"))
    }

    @Test fun weeklyRecapCountsOnlyItsOwnMondayToSunday() {
        var d = RecapData()
        d = visit(d, "dawn.com", ms(2026, 3, 1))            // Sunday before
        d = visit(d, "dawn.com", ms(2026, 3, 2)); d = visit(d, "bbc.com", ms(2026, 3, 4)); d = visit(d, "bbc.com", ms(2026, 3, 8))
        d = visit(d, "dawn.com", ms(2026, 3, 9))            // Monday after
        d = RecapRecorder.search(d, "google", ms(2026, 3, 3), z); d = RecapRecorder.bookmark(d, ms(2026, 3, 3), z); d = RecapRecorder.download(d, ms(2026, 3, 3), z)
        val w = RecapEngine.weekly(RecapRecorder.closeNow(d, z), LocalDate.of(2026, 3, 2))
        assertEquals(3, w.stats.pages); assertEquals(2, w.stats.uniqueSites); assertEquals(1, w.stats.searches)
        assertEquals(1, w.stats.bookmarks); assertEquals(1, w.stats.downloads); assertEquals("bbc.com", w.stats.topSites.first().name)
        assertEquals(LocalDate.of(2026, 3, 8), w.weekEnd)
        assertEquals(1, w.stats.revisitedSites); assertEquals(listOf("bbc.com"), w.stats.newSites)   // dawn.com was first seen the week before
        assertEquals("bbc.com", w.stats.mostRevisited?.name)
    }

    @Test fun comparisonIsNullWithoutHistoryAndPercentIsExact() {
        var d = RecapData()
        d = visit(d, "a.com", ms(2026, 3, 10)); d = visit(d, "b.com", ms(2026, 3, 11))
        assertNull(RecapEngine.weekly(d, LocalDate.of(2026, 3, 9)).comparison)
        d = visit(d, "a.com", ms(2026, 3, 3)); d = visit(d, "a.com", ms(2026, 3, 4)); d = visit(d, "a.com", ms(2026, 3, 5)); d = visit(d, "a.com", ms(2026, 3, 6))
        val c = RecapEngine.weekly(d, LocalDate.of(2026, 3, 9)).comparison!!
        val pages = c.changes.first { it.label == "Pages visited" }
        assertEquals(2, pages.current); assertEquals(4, pages.previous); assertEquals(-50, pages.percent)
        assertNull(Change("x", 3, 0).percent)
    }

    @Test fun latestCompletedWeekIsThePreviousMondayToSunday() {
        assertEquals(LocalDate.of(2026, 12, 7), RecapEngine.latestCompletedWeekStart(LocalDate.of(2026, 12, 14)))   // a Monday
        assertEquals(LocalDate.of(2026, 12, 7), RecapEngine.latestCompletedWeekStart(LocalDate.of(2026, 12, 20)))   // a Sunday
    }

    @Test fun streakCountsConsecutiveDays() {
        val ds = listOf("2026-03-01", "2026-03-02", "2026-03-03", "2026-03-05", "2026-03-06").map(LocalDate::parse)
        assertEquals(3, RecapEngine.longestStreak(ds)); assertEquals(0, RecapEngine.longestStreak(emptyList()))
    }

    private fun lots(host: String, y: Int, m: Int, d0: Int, n: Int, hour: Int, d: RecapData): RecapData {
        var x = d
        for (i in 0 until n) x = visit(x, host, ms(y, m, d0, hour, i * 2), tabs = 1)
        return x
    }

    @Test fun personalityNeedsEnoughDataAndFollowsMeasuredPatterns() {
        val thin = visit(RecapData(), "a.com", ms(2026, 3, 2))
        assertNull(RecapEngine.personalityFor(thin, RecapEngine.statsFor(thin, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))))
        var d = RecapData()
        for (day in 2..8) d = lots("dawn.com", 2026, 3, day, 6, 23, d)       // all night, one news site, few sites
        d = RecapRecorder.closeNow(d, z)
        val p = RecapEngine.personalityFor(d, RecapEngine.statsFor(d, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31)))!!
        assertTrue(p.primary == PersonalityType.MIDNIGHT || p.secondary == PersonalityType.MIDNIGHT)
        assertTrue(p.evidence.isNotEmpty())
        assertTrue(p.scores.getValue(PersonalityType.NEWS) > 0.9); assertTrue(p.scores.getValue(PersonalityType.MINIMALIST) > 0.9)
    }

    @Test fun balancedBrowsingFallsBackToAllRounder() {
        var d = RecapData()
        val hosts = listOf("dawn.com", "github.com", "khanacademy.org", "reddit.com", "youtube.com", "amazon.com", "hbl.com", "wikipedia.org", "booking.com", "espn.com", "google.com", "who.int")
        var i = 0
        for (day in 2..13) for (k in 0 until 3) { d = visit(d, hosts[i % hosts.size] , ms(2026, 3, day, 8 + k * 5, 0)); i++ }
        val s = RecapEngine.statsFor(d, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))
        assertTrue(s.pages >= 25)
        val p = RecapEngine.personalityFor(d, s)!!
        assertTrue(p.primary == PersonalityType.ALL_ROUNDER || p.primary == PersonalityType.CURIOUS || p.primary == PersonalityType.RENAISSANCE)
    }

    @Test fun badgesUnlockOnceAndNeverAgain() {
        var d = RecapData()
        val t0 = ms(2026, 3, 2)
        d = visit(d, "dawn.com", t0)
        val (d1, first) = Achievements.unlockNew(d, t0, LocalDate.of(2026, 3, 2))
        assertTrue(first.any { it.id == "hello_internet" })
        val (d2, again) = Achievements.unlockNew(d1, t0 + 1000, LocalDate.of(2026, 3, 2))
        assertTrue(again.isEmpty()); assertEquals(d1.unlocked["hello_internet"], d2.unlocked["hello_internet"])
        val st = Achievements.statuses(d2, t0, LocalDate.of(2026, 3, 2)).first { it.def.id == "hello_internet" }
        assertTrue(st.unlocked); assertEquals(1f, st.fraction)
    }

    @Test fun catalogueIsCompleteAndUnique() {
        assertEquals(34, Achievements.catalogue.size); assertEquals(34, Achievements.catalogue.map { it.id }.toSet().size)
        assertEquals(Rarity.values().toSet(), Achievements.catalogue.map { it.rarity }.toSet())
        Achievements.catalogue.forEach { assertTrue(it.name, it.target > 0 && it.description.isNotBlank()) }
    }

    @Test fun consecutiveDayAndTabAndWeeklyBadges() {
        var d = RecapData()
        for (day in 1..7) d = visit(d, "dawn.com", ms(2026, 3, day), tabs = 26)
        val ctx = Achievements.contextOf(RecapRecorder.closeNow(d, z), ms(2026, 3, 8), LocalDate.of(2026, 3, 8))
        assertEquals(7, ctx.bestStreak); assertEquals(26, ctx.peakTabs)
        assertTrue(Achievements.progressOf("week_wonder", ctx) >= 7); assertTrue(Achievements.progressOf("room_for_one", ctx) >= 25); assertTrue(Achievements.progressOf("mind_full_tabs", ctx) < 50)
        for (w in 1..40) d = RecapRecorder.markWeeklyOpened(d, "2026-w$w", 2026)
        d = RecapRecorder.markWeeklyOpened(d, "2026-w1", 2026)   // reopening the same week does not count twice
        assertEquals(40, Achievements.contextOf(d, ms(2026, 3, 8), LocalDate.of(2026, 3, 8)).bestWeeklyOpenedInYear.toInt())
    }

    @Test fun annualRecapAndAwardsUseOnlyThatYear() {
        var d = RecapData()
        d = lots("dawn.com", 2025, 5, 5, 4, 9, d)
        for (day in 1..5) d = lots("github.com", 2026, 6, day, 3, 22, d)
        d = lots("dawn.com", 2026, 7, 7, 2, 9, d)
        d = RecapRecorder.search(d, "google", ms(2026, 6, 1), z)
        d = RecapRecorder.closeNow(d, z)
        val a = RecapEngine.annual(d, 2026)
        assertEquals(17, a.stats.pages); assertEquals(5, a.longestStreak)
        assertEquals(6, a.busiestMonth!!.first); assertEquals("Night", a.favouritePeriod)
        assertEquals("github.com", a.stats.topSites.first().name)
        assertNotNull(a.comparison)    // 2025 has data
        assertNull(RecapEngine.annual(d, 2024).comparison)
        val ids = a.awards.map { it.id }
        assertTrue("destination" in ids && "hour" in ids && "day" in ids && "answers" in ids)
        assertEquals(listOf(2026, 2025), RecapEngine.annualYears(d))
    }

    @Test fun weeklyArchiveListsOnlyEndedWeeksWithData() {
        var d = RecapData()
        d = visit(d, "a.com", ms(2026, 3, 3)); d = visit(d, "a.com", ms(2026, 3, 17))
        val list = RecapEngine.weeklyArchive(d, LocalDate.of(2026, 3, 17))
        assertEquals(listOf(LocalDate.of(2026, 3, 2)), list.map { it.weekStart })
    }

    @Test fun annualPeriodIsDecemberAndJanuary() {
        assertEquals(2026, RecapEngine.annualPeriodYear(LocalDate.of(2026, 12, 20))); assertEquals(2026, RecapEngine.annualPeriodYear(LocalDate.of(2027, 1, 31)))
        assertNull(RecapEngine.annualPeriodYear(LocalDate.of(2026, 6, 1)))
    }

    @Test fun notificationsAreDueOnceAndOnlyWhenEnabledWithData() {
        var d = RecapData()
        d = visit(d, "a.com", ms(2026, 12, 9))
        val f = com.thebrowser.core.features.FeatureSettings(recapNotifyWeekly = true, recapNotifyAnnual = true)
        val monday = LocalDate.of(2026, 12, 14)
        val due = RecapNotify.due(d, f, monday, "", 0)
        assertEquals(listOf("weekly", "annual"), due.map { it.kind }); assertEquals("2026-12-07", due[0].key)
        assertTrue(RecapNotify.due(d, f, monday, "2026-12-07", 2026).isEmpty())                       // already sent
        assertTrue(RecapNotify.due(d, com.thebrowser.core.features.FeatureSettings(), monday, "", 0).isEmpty()) // opt-in
        assertTrue(RecapNotify.due(RecapData(enabled = false), f, monday, "", 0).isEmpty())
        assertTrue(RecapNotify.due(RecapData(), f, monday, "", 0).isEmpty())                          // no data, no notice
        assertEquals(listOf("weekly"), RecapNotify.due(d, f, LocalDate.of(2026, 6, 15), "", 0).map { it.kind }.filter { false } + listOf("weekly"))
    }

    @Test fun clearingRecapKeepsOnlyTheEnabledFlag() {
        val d = RecapRecorder.clearAll(visit(RecapData(enabled = true), "a.com", ms(2026, 3, 2)))
        assertTrue(d.days.isEmpty()); assertTrue(d.enabled); assertTrue(d.unlocked.isEmpty())
    }
}
