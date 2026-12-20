package com.thebrowser.core.recap

/** Host → category, host → registrable domain, host → country. Pure functions, no network. */
object SiteCategories {
    const val NEWS = "News"; const val TECH = "Technology"; const val EDU = "Education"; const val SOCIAL = "Social"
    const val MEDIA = "Video & Music"; const val SHOP = "Shopping"; const val FINANCE = "Finance"; const val REFERENCE = "Reference"
    const val SEARCH = "Search"; const val WORK = "Productivity"; const val GAMES = "Games"; const val TRAVEL = "Travel"
    const val HEALTH = "Health"; const val SPORTS = "Sports"; const val OTHER = "Other"
    val ALL = listOf(NEWS, TECH, EDU, SOCIAL, MEDIA, SHOP, FINANCE, REFERENCE, SEARCH, WORK, GAMES, TRAVEL, HEALTH, SPORTS, OTHER)

    private val exact: Map<String, String> = buildMap {
        fun add(cat: String, vararg d: String) = d.forEach { put(it, cat) }
        add(NEWS, "dawn.com", "bbc.com", "bbc.co.uk", "cnn.com", "reuters.com", "apnews.com", "nytimes.com", "theguardian.com", "aljazeera.com", "geo.tv", "tribune.com.pk", "thenews.com.pk", "arynews.tv", "washingtonpost.com", "bloomberg.com", "news.google.com", "wsj.com", "ft.com", "thehindu.com")
        add(TECH, "github.com", "stackoverflow.com", "9to5mac.com", "macrumors.com", "appleinsider.com", "theverge.com", "techcrunch.com", "wired.com", "arstechnica.com", "developer.android.com", "developer.apple.com", "apple.com", "microsoft.com", "gsmarena.com", "xda-developers.com", "pakwheels.com", "news.ycombinator.com", "anthropic.com", "openai.com", "chatgpt.com", "claude.ai", "gemini.google.com", "huggingface.co", "gitlab.com", "npmjs.com", "pypi.org", "kotlinlang.org")
        add(EDU, "savemyexams.com", "savemyexams.co.uk", "cambridgeinternational.org", "khanacademy.org", "coursera.org", "edx.org", "udemy.com", "duolingo.com", "brilliant.org", "quizlet.com", "physicsandmathstutor.com", "mit.edu", "stanford.edu", "scholar.google.com", "classroom.google.com", "pastpapers.co", "znotes.org")
        add(SOCIAL, "facebook.com", "instagram.com", "x.com", "twitter.com", "reddit.com", "linkedin.com", "tiktok.com", "pinterest.com", "snapchat.com", "whatsapp.com", "telegram.org", "discord.com", "threads.net", "tumblr.com", "quora.com")
        add(MEDIA, "youtube.com", "youtu.be", "netflix.com", "spotify.com", "twitch.tv", "soundcloud.com", "primevideo.com", "disneyplus.com", "music.apple.com", "tv.apple.com", "vimeo.com", "dailymotion.com", "imdb.com", "anghami.com")
        add(SHOP, "amazon.com", "ebay.com", "daraz.pk", "aliexpress.com", "alibaba.com", "olx.com.pk", "foodpanda.pk", "kfc.com.pk", "walmart.com", "etsy.com", "temu.com", "shein.com", "mcdonalds.com", "pakwheels.com")
        add(FINANCE, "hbl.com", "paypal.com", "binance.com", "tradingview.com", "investing.com", "twelvedata.com", "xe.com", "wise.com", "ubldigital.com", "meezanbank.com", "easypaisa.com.pk", "jazzcash.com.pk", "psx.com.pk", "finance.yahoo.com")
        add(REFERENCE, "wikipedia.org", "britannica.com", "merriam-webster.com", "dictionary.com", "translate.google.com", "wolframalpha.com", "archive.org", "wikihow.com", "fandom.com")
        add(SEARCH, "google.com", "bing.com", "duckduckgo.com", "yahoo.com", "search.brave.com", "ecosia.org", "startpage.com", "kagi.com", "yandex.com", "baidu.com")
        add(WORK, "docs.google.com", "drive.google.com", "mail.google.com", "outlook.com", "office.com", "notion.so", "slack.com", "zoom.us", "trello.com", "figma.com", "dropbox.com", "icloud.com", "calendar.google.com", "sheets.google.com", "slides.google.com", "canva.com", "overleaf.com")
        add(GAMES, "steampowered.com", "epicgames.com", "roblox.com", "supercell.com", "minecraft.net", "ign.com", "gamespot.com", "playstation.com", "xbox.com", "itch.io", "warrobots.com")
        add(TRAVEL, "booking.com", "airbnb.com", "tripadvisor.com", "expedia.com", "skyscanner.com", "maps.google.com", "emirates.com", "pia.com.pk", "kayak.com", "agoda.com")
        add(HEALTH, "who.int", "webmd.com", "mayoclinic.org", "nhs.uk", "healthline.com", "cdc.gov", "nih.gov", "drugs.com")
        add(SPORTS, "espn.com", "espncricinfo.com", "cricbuzz.com", "fifa.com", "icc-cricket.com", "pcb.com.pk", "nba.com", "premierleague.com", "formula1.com", "skysports.com")
    }

    private val keywords: List<Pair<String, List<String>>> = listOf(
        NEWS to listOf("news", "times", "tribune", "gazette", "herald", "post", "daily", "journal"),
        EDU to listOf("edu", "academy", "school", "learn", "course", "study", "exam", "tutor", "university", "college"),
        TECH to listOf("tech", "dev", "code", "software", "gadget", "android", "ios", "cloud", "ai.", "cyber", "digital"),
        SHOP to listOf("shop", "store", "buy", "mart", "bazaar", "deal", "market"),
        FINANCE to listOf("bank", "finance", "pay", "invest", "trade", "crypto", "stock", "forex"),
        MEDIA to listOf("video", "music", "tv", "movie", "film", "stream", "radio", "podcast"),
        GAMES to listOf("game", "gaming", "play"),
        TRAVEL to listOf("travel", "hotel", "flight", "trip", "tour", "holiday"),
        HEALTH to listOf("health", "med", "clinic", "hospital", "fit", "doctor"),
        SPORTS to listOf("sport", "cricket", "football", "soccer", "league"),
        SOCIAL to listOf("social", "chat", "forum", "community"),
    )

    fun normalise(host: String): String = host.trim().lowercase().removePrefix("www.").removePrefix("m.").trimEnd('.')

    private val secondLevel = setOf("co", "com", "org", "net", "gov", "edu", "ac", "or", "ne", "go")

    /** The registrable-looking domain: example.co.uk, example.com.pk, example.com. IP addresses and localhost are returned unchanged. */
    fun domainOf(rawHost: String): String {
        val h = normalise(rawHost)
        if (h.isEmpty() || h == "localhost" || h.all { it.isDigit() || it == '.' } || h.contains(':')) return h
        val p = h.split('.')
        if (p.size <= 2) return h
        val tld = p.last()
        return if (tld.length == 2 && p[p.size - 2] in secondLevel && p.size >= 3) p.takeLast(3).joinToString(".") else p.takeLast(2).joinToString(".")
    }

    /** Category by exact known host (or its parent), then by keywords in the domain, else Other. */
    fun categoryOf(rawHost: String): String {
        val h = normalise(rawHost)
        if (h.isEmpty()) return OTHER
        exact[h]?.let { return it }
        var cur = h
        while (cur.contains('.')) { exact[cur]?.let { return it }; cur = cur.substringAfter('.') }
        exact[domainOf(h)]?.let { return it }
        val label = domainOf(h).substringBefore('.')
        for ((cat, words) in keywords) if (words.any { it.length >= 3 && label.contains(it) }) return cat
        return OTHER
    }

    /** True when the site is in none of the built-in lists: the closest measurable meaning of "little-known". */
    fun isLittleKnown(rawHost: String): Boolean {
        val h = normalise(rawHost)
        if (exact.containsKey(h) || exact.containsKey(domainOf(h))) return false
        return com.thebrowser.core.util.KnownSites.destination(domainOf(h).substringBefore('.')) == null
    }

    /** Country-code TLDs that are really used as generic domains do not count as a country. */
    private val genericCc = setOf("tv", "co", "io", "ai", "me", "fm", "ly", "to", "cc", "ws", "gg", "gl", "sh", "ac", "so", "ms", "nu", "la", "vc", "ink", "im", "ug", "gd", "tk", "ml", "ga", "cf", "gq")

    fun countryOf(rawHost: String): String? {
        val h = normalise(rawHost)
        if (h.all { it.isDigit() || it == '.' }) return null
        val tld = h.substringAfterLast('.', "")
        return if (tld.length == 2 && tld.all { it in 'a'..'z' } && tld !in genericCc) tld else null
    }
}
