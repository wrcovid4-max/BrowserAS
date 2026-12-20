package com.thebrowser.core.features

/** Rules deciding whether a page may enter history or bookmarks. Private browsing data never reaches either. */
object PrivacyRules {
    // Conservative: whole-label words and well-known domains only, to avoid hiding innocent sites ("essex.ac.uk", "scunthorpe").
    private val adultWords = setOf("porn", "porno", "xxx", "sex", "sexy", "xvideos", "xnxx", "xhamster", "redtube", "youporn", "pornhub", "onlyfans", "erotic", "hentai", "nsfw", "camgirl", "livejasmin", "chaturbate", "stripchat", "brazzers", "rule34")
    private val adultDomains = setOf("pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com", "youporn.com", "onlyfans.com", "chaturbate.com", "stripchat.com", "livejasmin.com", "brazzers.com", "rule34.xxx", "e-hentai.org", "nhentai.net")

    fun isAdultHost(rawHost: String): Boolean {
        val h = rawHost.lowercase().removePrefix("www.").trimEnd('.')
        if (h.isEmpty()) return false
        if (h.endsWith(".xxx") || h.endsWith(".porn") || h.endsWith(".sex") || h.endsWith(".adult")) return true
        if (adultDomains.any { h == it || h.endsWith(".$it") }) return true
        val labels = h.split('.', '-')
        return labels.any { it in adultWords }
    }

    /** History is recorded only when none of these block it. A private tab never records, whatever the settings say. */
    fun mayRecordHistory(f: FeatureSettings, tabIsPrivate: Boolean, host: String): Boolean =
        !tabIsPrivate && !f.disableHistory && !(f.excludeAdultFromHistory && isAdultHost(host))

    fun mayAddBookmark(f: FeatureSettings, tabIsPrivate: Boolean): Boolean = !tabIsPrivate && !f.disableBookmarks

    /** Always Private Mode: every new tab is private, plus tabs opened in a dedicated Private Space. */
    fun newTabIsPrivate(f: FeatureSettings, requestedPrivate: Boolean, spaceId: String): Boolean =
        requestedPrivate || f.alwaysPrivate || spaceId in f.privateSpaceIds

    /** Sync, recaps and exports must skip everything private: a Private Space's tabs, bookmarks and settings never leave the device. */
    fun spaceIsSyncable(f: FeatureSettings, spaceId: String): Boolean = spaceId !in f.privateSpaceIds

    /** "Reload without blocking": a one-shot flag for the current page; it never changes saved settings. */
    data class UnblockedLoad(val tabId: String, val url: String)
}
