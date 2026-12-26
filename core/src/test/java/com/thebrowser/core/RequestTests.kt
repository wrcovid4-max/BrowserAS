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

class SharingAndShoppingTests {
    @Test fun sharedFolderRoundTripKeepsOnlyWebLinks() {
        val f = com.thebrowser.core.features.SharedFolder
        val text = f.encode("Trips", listOf("Maps" to "https://maps.example/x", "Bad" to "javascript:alert(1)"))
        org.junit.Assert.assertEquals("Trips" to listOf("Maps" to "https://maps.example/x"), f.parse(text))
        org.junit.Assert.assertNull(f.parse("hello"))
    }

    @Test fun readsOffersAndAlertsOnDropsAndRestock() {
        val s = com.thebrowser.core.features.Shopping
        val html = """<script type="application/ld+json">{"@type":"Product","offers":{"@type":"Offer","price":"1,200.00","priceCurrency":"PKR","availability":"https://schema.org/OutOfStock"}}</script>"""
        val o = s.offerFromHtml(html)
        org.junit.Assert.assertEquals(1200.0, o.price!!, 0.001)
        org.junit.Assert.assertEquals(false, o.inStock)
        val w = com.thebrowser.core.features.Watch("1", "Kettle", "https://x", price = 1500.0, currency = "PKR", inStock = true)
        org.junit.Assert.assertTrue(s.alert(w, o.copy(inStock = true))!!.startsWith("Price dropped"))
        org.junit.Assert.assertTrue(s.alert(w.copy(inStock = false), o.copy(inStock = true))!!.startsWith("Back in stock"))
        org.junit.Assert.assertNull(s.alert(w, o))
        org.junit.Assert.assertEquals(9.5, s.offerFromAnswer("```json\n{\"price\": 9.5, \"in_stock\": null}\n```").price!!, 0.001)
    }

    @Test fun spotsOrderConfirmationsButNotArticles() {
        val s = com.thebrowser.core.features.Shopping
        org.junit.Assert.assertTrue(s.isOrderConfirmation("https://shop.pk/checkout/success", "Thank you", "Thank you for your order. Order number: PK-88231"))
        org.junit.Assert.assertFalse(s.isOrderConfirmation("https://blog.com/post", "Post", "thank you for your order"))
        org.junit.Assert.assertEquals("PK-88231", s.orderNumber("Order number: PK-88231"))
    }
}

class TelemetryTests {
    @Test fun recordsOnlyWhenOnAndDropsMessagesFromCrashes() {
        val t = com.thebrowser.core.features.Telemetry
        var d = com.thebrowser.core.features.TelemetryData()
        org.junit.Assert.assertEquals(d, t.record(d, "usage", "Reader view"))
        d = t.record(t.setEnabled(d, "usage", true), "usage", "Reader view")
        org.junit.Assert.assertEquals(1, d.counts["usage"]!!["Reader view"])
        org.junit.Assert.assertTrue(t.setEnabled(d, "usage", false).counts.isEmpty())
        val report = "Hydrogen crash report\n\njava.lang.IllegalStateException: secret https://x.com\n\tat com.thebrowser.ui.PageMenuKt.run(PageMenu.kt:1)"
        org.junit.Assert.assertEquals("IllegalStateException at ui.PageMenuKt.run", t.crashSignature(report))
    }
}

class SwipeNavTests {
    @Test fun oneSwipeNavigatesOnce() {
        val s = com.thebrowser.core.features.SwipeNav(4f)
        val go = com.thebrowser.core.features.SwipeNav.Go.Back
        org.junit.Assert.assertNull(s.add(-2f, 1000))
        org.junit.Assert.assertEquals(go, s.add(-3f, 1050))
        org.junit.Assert.assertNull(s.add(-9f, 1100))
        org.junit.Assert.assertEquals(com.thebrowser.core.features.SwipeNav.Go.Forward, s.add(5f, 2000))
    }
}
