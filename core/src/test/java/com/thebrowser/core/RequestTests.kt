package com.thebrowser.core

import com.thebrowser.core.features.DailyRanking
import com.thebrowser.core.features.PrivacyRules
import com.thebrowser.core.features.SiteSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestTests {
    @Test fun adultSearchesCountButInnocentOnesDoNot() {
        assertTrue(PrivacyRules.isAdultUrl("https://www.google.com/search?q=free+porn&hl=en"))
        assertTrue(PrivacyRules.isAdultUrl("https://duckduckgo.com/?q=XXX%20videos"))
        assertFalse(PrivacyRules.isAdultUrl("https://www.google.com/search?q=essex+university"))
        assertFalse(PrivacyRules.isAdultUrl("https://example.com/page?id=5"))
    }

    @Test fun plainWebsiteShortcutOpensFromItsKeyword() {
        val s = SiteSearch.prepare("Daw", "", "Https://www.dawn.com")
        assertEquals("daw", s.keyword)
        assertEquals("dawn.com", s.name)
        assertTrue(SiteSearch.valid(s))
        assertEquals("https://www.dawn.com", SiteSearch.resolve("daw", listOf(s)))
        assertNull(SiteSearch.resolve("daw news", listOf(s)))
    }

    @Test fun dailyPaperFollowsReadingHabitsOnlyWhenAllowed() {
        val own = DailyRanking.defaultOrder
        assertEquals("Politics", DailyRanking.topicOf("TOP STORIES", "UKRAINE"))
        assertEquals("Economy", DailyRanking.topicOf("TOP STORIES", "ENERGY"))
        assertEquals(own, DailyRanking.effectiveOrder(own, mapOf("Science" to 2), true))
        assertEquals("Science", DailyRanking.effectiveOrder(own, mapOf("Science" to 3), true).first())
        assertEquals(own, DailyRanking.effectiveOrder(own, mapOf("Science" to 9), false))
    }
}

class RecapAndReaderTests {
    @Test fun recapTotalsRespectThePeriod() {
        val data = com.thebrowser.core.recap.RecapData(days = mapOf(
            "2026-12-26" to com.thebrowser.core.recap.DayAgg(pages = 2, ms = 1000, hosts = mapOf("a.com" to 2)),
            "2026-12-01" to com.thebrowser.core.recap.DayAgg(pages = 3, ms = 500, hosts = mapOf("a.com" to 1, "b.com" to 2)),
        ))
        val today = java.time.LocalDate.of(2026, 12, 26)
        val week = com.thebrowser.core.recap.RecapTotals.of(data, today, 7)
        org.junit.Assert.assertEquals(2, week.pages)
        val all = com.thebrowser.core.recap.RecapTotals.of(data, today, null)
        org.junit.Assert.assertEquals(5, all.pages)
        org.junit.Assert.assertEquals(listOf("a.com" to 3, "b.com" to 2), all.sites)
    }

    @Test fun autoReaderOnlyOpensRealArticles() {
        val text = "word ".repeat(300)
        val article = com.thebrowser.core.reader.ReaderArticle("t", "", text, "", isArticle = true)
        val r = com.thebrowser.core.reader.Reader
        org.junit.Assert.assertTrue(r.worthAutoOpening("https://news.com/story/1", article))
        org.junit.Assert.assertFalse(r.worthAutoOpening("https://news.com/", article))
        org.junit.Assert.assertFalse(r.worthAutoOpening("https://news.com/story/1", article.copy(isArticle = false)))
        org.junit.Assert.assertFalse(r.worthAutoOpening("https://news.com/story/1", article.copy(text = "short")))
    }
}
