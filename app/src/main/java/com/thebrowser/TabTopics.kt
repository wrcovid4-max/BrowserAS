package com.thebrowser

import com.thebrowser.core.atc.AirTrafficControl
import com.thebrowser.core.model.Tab

/** Rule-based topics that work offline and send nothing anywhere. Used when you choose "on this phone". */
object TabTopics {
    private val topics: List<Pair<String, List<String>>> = listOf(
        "Travel" to listOf("booking.", "airbnb", "expedia", "tripadvisor", "skyscanner", "kayak", "agoda", "flight", "hotel", "airline", "visa", "itinerary", "travel", "trip", "tourism", "resort", "hostel"),
        "Shopping" to listOf("amazon", "daraz", "ebay", "aliexpress", "olx", "shop", "cart", "checkout", "store", "deal", "price", "buy"),
        "Video & Music" to listOf("youtube", "netflix", "spotify", "twitch", "soundcloud", "vimeo", "video", "music", "podcast", "playlist"),
        "News" to listOf("news", "dawn.", "bbc", "cnn", "reuters", "tribune", "geo.tv", "aljazeera", "nytimes", "theguardian"),
        "Social" to listOf("facebook", "instagram", "twitter", "x.com", "reddit", "linkedin", "tiktok", "whatsapp", "snapchat", "discord", "telegram"),
        "Work" to listOf("docs.google", "drive.google", "notion", "slack", "github", "gitlab", "atlassian", "office.com", "sheets", "trello", "asana", "zoom"),
        "Study" to listOf("wikipedia", "khanacademy", "coursera", "udemy", "edx", "savemyexams", "cambridge", "tutorial", "course", "lesson", "revision", "past paper"),
        "Tech" to listOf("macrumors", "9to5mac", "appleinsider", "theverge", "techcrunch", "android", "iphone", "ios ", "gadget"),
        "Money" to listOf("hbl.", "bank", "paypal", "easypaisa", "jazzcash", "wise.com", "invest", "stock", "crypto"),
        "Food" to listOf("foodpanda", "kfc", "mcdonald", "recipe", "restaurant", "menu", "pizza", "burger"),
    )

    /** Groups tabs by the topic whose words they match most. Only topics with 2 or more tabs are returned. */
    fun byRules(tabs: List<Tab>): List<Pair<String, List<String>>> {
        val buckets = linkedMapOf<String, MutableList<String>>()
        tabs.forEach { t ->
            val text = (AirTrafficControl.hostOf(t.url).orEmpty() + " " + t.displayTitle + " " + t.url).lowercase()
            val best = topics.map { (name, words) -> name to words.count { it in text } }.filter { it.second > 0 }.maxByOrNull { it.second }
            if (best != null) buckets.getOrPut(best.first) { mutableListOf() }.add(t.id)
        }
        return buckets.filterValues { it.size >= 2 }.map { it.key to it.value.toList() }
    }
}
