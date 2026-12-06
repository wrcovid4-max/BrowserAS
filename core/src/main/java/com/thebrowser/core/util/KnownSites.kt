package com.thebrowser.core.util

/**
 * Search-to-page: a single well-known site name goes straight to that site instead of a search.
 * Only an exact, unambiguous name from this fixed list is used; anything else is searched as usual.
 */
object KnownSites {
    private val sites: Map<String, String> = mapOf(
        "youtube" to "https://www.youtube.com", "gmail" to "https://mail.google.com", "google maps" to "https://maps.google.com",
        "maps" to "https://maps.google.com", "facebook" to "https://www.facebook.com", "instagram" to "https://www.instagram.com",
        "twitter" to "https://x.com", "x" to "https://x.com", "whatsapp web" to "https://web.whatsapp.com", "linkedin" to "https://www.linkedin.com",
        "reddit" to "https://www.reddit.com", "amazon" to "https://www.amazon.com", "netflix" to "https://www.netflix.com",
        "github" to "https://github.com", "wikipedia" to "https://www.wikipedia.org", "stackoverflow" to "https://stackoverflow.com",
        "chatgpt" to "https://chatgpt.com", "claude" to "https://claude.ai", "gemini" to "https://gemini.google.com",
        "spotify" to "https://open.spotify.com", "twitch" to "https://www.twitch.tv", "pinterest" to "https://www.pinterest.com",
        "ebay" to "https://www.ebay.com", "daraz" to "https://www.daraz.pk", "dawn" to "https://www.dawn.com", "hbl" to "https://www.hbl.com",
        "apple" to "https://www.apple.com", "microsoft" to "https://www.microsoft.com", "bbc" to "https://www.bbc.com",
        "cnn" to "https://www.cnn.com", "yahoo" to "https://www.yahoo.com", "bing" to "https://www.bing.com", "tiktok" to "https://www.tiktok.com",
        "drive" to "https://drive.google.com", "google drive" to "https://drive.google.com", "google docs" to "https://docs.google.com",
        "translate" to "https://translate.google.com", "google translate" to "https://translate.google.com", "foodpanda" to "https://www.foodpanda.pk",
        "kfc" to "https://www.kfc.com.pk", "macrumors" to "https://www.macrumors.com", "9to5mac" to "https://9to5mac.com",
    )

    /** The site for an exact name such as "youtube", or null when the input should be searched. */
    fun destination(input: String): String? = sites[input.trim().lowercase().replace(Regex("\\s+"), " ")]
}
