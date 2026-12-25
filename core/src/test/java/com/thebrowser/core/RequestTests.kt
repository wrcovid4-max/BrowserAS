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
